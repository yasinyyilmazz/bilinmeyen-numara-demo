package com.bilinmeyennumara.engine.save

import com.bilinmeyennumara.engine.model.Attachment
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Oyuncu kaydı (D1): oyuncunun bütün hikâyelerdeki ilerlemesi. Telefonda saklanır, giriş yapıldıysa buluta yedeklenir (G4).
 *
 * Zamanlar UTC epoch milisaniyedir ve motora dışarıdan verilir; motor saate doğrudan erişmez.
 * Ekonomi (anahtar cüzdanı, Kulüp) bu kayda girmez; H1'de ayrı tutulur.
 */
@Serializable
data class PlayerSave(
    /** Kayıt biçiminin sürümü. Varsayılanı yok: JSON'a her zaman yazılmalı (bkz. SaveCodec). */
    val saveVersion: Int,
    /** Hikâye kimliği → o hikâyedeki ilerleme. */
    val stories: Map<String, StoryProgress> = emptyMap(),
) {
    fun progress(storyId: String): StoryProgress = stories[storyId] ?: StoryProgress()

    fun withProgress(storyId: String, progress: StoryProgress): PlayerSave = copy(stories = stories + (storyId to progress))

    /** Bozuk ya da elle değiştirilmiş değerleri geçerli aralığa çeker. */
    fun sanitized(): PlayerSave = copy(stories = stories.mapValues { it.value.sanitized() })

    companion object {
        const val CURRENT_VERSION = 1

        fun empty(): PlayerSave = PlayerSave(saveVersion = CURRENT_VERSION)
    }
}

/** Bir hikâyedeki ilerleme. Hikâyeye hiç başlanmadıysa [position] null'dır. */
@Serializable
data class StoryProgress(
    val position: Position? = null,
    val flags: Set<String> = emptySet(),
    val trust: Int = DEFAULT_TRUST,
    /** Şarj mekaniği olan hikâyelerde (Kayıp Sinyal) kalan şarj; diğerlerinde null. */
    val battery: Int? = null,
    /** Oyun içi Arşiv/galeri (Ayla 1998): öğe → şu anki durumu (`@galeri`). Hiç değişmemiş öğe burada yoktur. */
    val gallery: Map<String, String> = emptyMap(),
    /** Sahnenin o anki hâli (görsel, müzik, ortam sesi, telefon anı). */
    val stage: Stage = Stage(),
    /** Bekleyen gerçek zamanlı bekleme; yoksa null. */
    val pendingWait: PendingWait? = null,
    /** `@gecikme`'li seçim ilk gösterildiğinde hesaplanan son an; seçim yapılınca ya da süre dolunca silinir. */
    val choiceDeadlineEpochMillis: Long? = null,
    /** Geri kaydırma için gösterilmiş mesajlar ve yapılmış seçimler. */
    val history: List<HistoryEntry> = emptyList(),
    /** Seçim grubu kimliği ("<etiket>#<sıra>", bölümle birlikte) → seçilen seçeneğin sırası. */
    val choices: Map<String, Int> = emptyMap(),
    val completedEpisodes: Set<EpisodeRef> = emptySet(),
    val endings: List<EndingRecord> = emptyList(),
    /** Son başlanan bölümün başındaki durum (H5): bölüm bitince 1 anahtarla buradan yeniden oynanır. */
    val replayPoint: ReplayPoint? = null,
) {
    fun sanitized(): StoryProgress = copy(
        trust = trust.coerceIn(MIN_TRUST, MAX_TRUST),
        battery = battery?.coerceIn(MIN_BATTERY, MAX_BATTERY),
        position = position?.takeIf { it.season >= 1 && it.episode >= 1 && it.nodeIndex >= 0 },
    )

    /**
     * Yeniden oynanabilecek bölüm (H5): son başlanan bölüm bittiyse ve sonraki bölüme geçilmediyse o bölüm; yoksa null.
     * Daha eski bölümler yeniden oynanmaz: sonraki bölümün durumu onların üstüne kurulmuştur.
     */
    fun replayable(): EpisodeRef? {
        val point = replayPoint ?: return null
        val ref = EpisodeRef(point.season, point.episode)
        val here = position?.let { EpisodeRef(it.season, it.episode) }
        return ref.takeIf { it in completedEpisodes && it == here }
    }

    /** [season] sezonunda alınan son; final tekrar oynandıysa en son alınanı. Sezon bitmediyse null. */
    fun endingOf(season: Int): String? = endings.lastOrNull { it.season == season }?.endingId

    /**
     * Oynanacak bölüm (D5): hiç başlanmadıysa 1. sezonun 1. bölümü, bitmemiş bölüm varsa o bölüm.
     * Biten bölümden sonra aynı sezonun sıradaki bölümü; sezon bir sonla bittiyse yeni sezonun 1. bölümü.
     * Yeni sezonun hangi açılış sahnesiyle başlayacağını bölümün kendisi `onceki_son` ile seçer.
     * Bölümün yayında olup olmadığına uygulama içerik manifestine bakarak karar verir.
     */
    fun nextEpisode(): EpisodeRef {
        val current = position?.let { EpisodeRef(it.season, it.episode) } ?: return EpisodeRef(1, 1)
        return when {
            current !in completedEpisodes -> current
            endingOf(current.season) != null -> EpisodeRef(current.season + 1, 1)
            else -> EpisodeRef(current.season, current.episode + 1)
        }
    }

    companion object {
        /** Hikâyeye özel başlangıç değeri (sezon planı: Gece 03.12 5, Kayıp Sinyal 4, Ayla 3) D2'de hikâye bilgisiyle verilir. */
        const val DEFAULT_TRUST = 5
        const val MIN_TRUST = 0
        const val MAX_TRUST = 10
        const val MIN_BATTERY = 0
        const val MAX_BATTERY = 100

        /** [choices] anahtarı: seçim grubu kimlikleri ("giris#1") her bölümde tekrar ettiği için bölümle birlikte tutulur. */
        fun choiceKey(episode: EpisodeRef, choiceId: String): String = "s${episode.season}b${episode.episode}:$choiceId"
    }
}

/**
 * Sahnenin o anki hâli (E3): uygulama bölümün ortasında yeniden açılınca ekran aynı sahne, müzik ve telefon anıyla döner.
 * @param phoneRoomId telefon anındaysa odanın kimliği; sonraki `@sahne` ile null olur
 * @param lightOff `@efekt isik_soner` ile ışık söndü; `@efekt isik_yanar` ya da yeni bir `@sahne` yakar (E4)
 */
@Serializable
data class Stage(
    val sceneId: String? = null,
    val musicId: String? = null,
    val ambienceId: String? = null,
    val phoneRoomId: String? = null,
    val lightOff: Boolean = false,
)

/** Oyuncunun bir hikâyede kaldığı yer: hangi bölümün hangi düğümünde. */
@Serializable
data class Position(val season: Int, val episode: Int, val nodeIndex: Int)

@Serializable
data class EpisodeRef(val season: Int, val episode: Int)

/**
 * Bölüm başındaki durum (H5, yeniden oynama). Geçmiş ve alınan sonlar burada yok: yeniden oynanınca sohbet geçmişi
 * sürer, son koleksiyonu korunur (karar kaydı: final tekrar oynanırsa yeni son eklenir).
 */
@Serializable
data class ReplayPoint(
    val season: Int,
    val episode: Int,
    val flags: Set<String> = emptySet(),
    val trust: Int = StoryProgress.DEFAULT_TRUST,
    val battery: Int? = null,
    val gallery: Map<String, String> = emptyMap(),
    val stage: Stage = Stage(),
    val choices: Map<String, Int> = emptyMap(),
)

/** Bir sezon finalinde alınan son. 2. sezonun açılışı bunu okur (`onceki_son`). */
@Serializable
data class EndingRecord(val season: Int, val endingId: String, val atEpochMillis: Long)

/**
 * `@bekle` ile başlayan gerçek zamanlı bekleme (D4, WaitTimer).
 * @param untilEpochMillis beklemenin biteceği mutlak an. Sessiz saatler bunu değiştirmez; sadece bildirim kaydırılır.
 * @param skippedBy bekleme atlandıysa ya da kısaltıldıysa son kullanılan yol (analitik için), yoksa null
 * @param exactTime gerçek saat modunda saate bağlı bekleme (`@bekle 03:12`); bildirimi sessiz saate takılmaz
 * @param cause beklemenin sebebi; şarj beklemesinde [notification] boştur, metni uygulama verir
 */
@Serializable
data class PendingWait(
    val untilEpochMillis: Long,
    val notification: String,
    val startedAtEpochMillis: Long,
    val skippedBy: SkipMethod? = null,
    val exactTime: Boolean = false,
    val cause: WaitCause = WaitCause.SCRIPT,
) {
    /** Beklemenin toplam süresi. */
    val totalMillis: Long get() = untilEpochMillis - startedAtEpochMillis

    /** Kalan süre. Telefonun saati geri alındıysa toplam süreden fazla gösterilmez. */
    fun remainingMillis(nowMillis: Long): Long = (untilEpochMillis - nowMillis).coerceIn(0, totalMillis.coerceAtLeast(0))

    fun isOver(nowMillis: Long): Boolean = nowMillis >= untilEpochMillis
}

@Serializable
enum class WaitCause {
    /** Senaryodaki `@bekle`. */
    @SerialName("senaryo")
    SCRIPT,

    /** Şarj bitti (`@sarj`, D6): karakter sabaha kadar susar. */
    @SerialName("sarj")
    BATTERY,
}

@Serializable
enum class SkipMethod {
    @SerialName("ucretsiz")
    FREE,

    @SerialName("anahtar")
    KEY,

    @SerialName("reklam")
    AD,

    @SerialName("kulup")
    CLUB,
}

/** Sohbet geçmişindeki bir satır. */
@Serializable
sealed interface HistoryEntry {
    val episode: EpisodeRef
    val atEpochMillis: Long

    /** Karakterin (ya da hikâyenin oyuncu adına gönderdiği) mesaj. */
    @Serializable
    @SerialName("message")
    data class Message(
        override val episode: EpisodeRef,
        override val atEpochMillis: Long,
        val speaker: String,
        val text: String,
        val attachment: Attachment? = null,
    ) : HistoryEntry

    /** Oyuncunun seçtiği cevap. */
    @Serializable
    @SerialName("choice")
    data class Choice(
        override val episode: EpisodeRef,
        override val atEpochMillis: Long,
        val choiceId: String,
        val optionIndex: Int,
        val text: String,
    ) : HistoryEntry
}
