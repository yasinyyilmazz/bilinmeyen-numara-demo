package com.bilinmeyennumara.app.game

import com.bilinmeyennumara.app.ui.effects.EffectPulse
import com.bilinmeyennumara.engine.model.Region
import com.bilinmeyennumara.engine.play.VisibleOption
import com.bilinmeyennumara.engine.save.HistoryEntry
import com.bilinmeyennumara.engine.save.Stage
import com.bilinmeyennumara.engine.save.WaitCause

/** Oyun ekranının durumu (E3). Sohbet geçmişi kayıttan gelir; [typing] ve [prompt] o anki beklemeyi gösterir. */
data class GameUiState(
    val loading: Boolean = true,
    /** Bu hikâyede gösterilmiş bütün mesajlar ve seçimler (geri kaydırma için). */
    val history: List<HistoryEntry> = emptyList(),
    /** "Yazıyor…" gösterilen karakter; yoksa null. */
    val typing: String? = null,
    val stage: Stage = Stage(),
    /** Şarj mekaniği olan hikâyede şarj; diğerlerinde null. */
    val battery: Int? = null,
    /** Oyuncudan beklenen; akış sürerken null. */
    val prompt: GamePrompt? = null,
    /** O anki sorunun kimliği: eylemler bununla gönderilir, önceki sorulara gelen dokunuşlar yok sayılır. */
    val promptId: Int = 0,
    val failure: GameFailure? = null,
    /** Son `@efekt` (sallanma, bozulma, titreşim); ekran oynatır. Kayda girmez: uygulama açılınca yeniden oynamaz. */
    val effect: EffectPulse? = null,
    /** Son `@ses` efekti (F2); ekran çalar. Kayda girmez: uygulama açılınca yeniden çalmaz. */
    val sound: SoundPulse? = null,
    /** Son "X bunu hatırlayacak" etiketi (E8 §5.3); ekran kısa süre gösterir. Kayda girmez. */
    val memoryNote: MemoryNote? = null,
    /** Görsel betimlemeleri (E9 §6, hikâye dizininden): fotoğraf, `foto/bölge`, `öğe/durum` → betimleme. Ekran okuyucu için. */
    val descriptions: Map<String, String> = emptyMap(),
    /** Telefon anı odalarının görselindeki kapı aralığı (I2, hikâye dizininden); gölge buraya çizilir. */
    val doors: Map<String, Region> = emptyMap(),
    /** Ekran okuyucu açıkken kendiliğinden bulunan delilin notu (E9 §3.5); ekran kısa süre gösterir ve duyurur. */
    val evidenceNote: EvidenceNote? = null,
)

/** Senaryodaki bir `@ses`; [id] her yeni seste artar (aynı ses art arda gelse de yeniden çalar). */
data class SoundPulse(val soundId: String, val id: Int)

/** "Delil: <betimleme>" notu. Betimleme yoksa (taslak içerik) "Delil bulundu". [id] her notta artar. */
data class EvidenceNote(val description: String?, val id: Int)

/**
 * Güveni ya da bayrağı değiştiren bir seçimden sonra çıkan etiket: "[name] bunu hatırlayacak."
 * [id] her etikette artar; art arda iki etiket de ayrı ayrı gösterilir.
 */
data class MemoryNote(val name: String, val id: Int)

/** Akışın oyuncuyu beklediği an. */
sealed interface GamePrompt {
    /** Seçim kartları. [deadlineEpochMillis] `@gecikme` varsa: o ana kadar cevap gelmezse karakter tepki verir. */
    data class Choice(val options: List<VisibleOption>, val deadlineEpochMillis: Long?) : GamePrompt

    /** Gerçek zamanlı bekleme: bitince akış kendiliğinden devam eder. */
    data class Wait(val untilEpochMillis: Long, val totalMillis: Long, val notification: String, val cause: WaitCause) : GamePrompt

    /** Delil: oyuncu fotoğrafta bir şey arar. [region] yoksa (taslak içerik) "Bir şey buldum / Göremedim" ile cevaplar. */
    data class Evidence(val photoId: String, val regionId: String, val region: Region? = null) : GamePrompt

    /**
     * Bölüm (ya da [endingId] ile sezon) bitti. [hasNext] sıradaki bölüm yayındaysa true. [canReplay] bu bölüm 1 anahtarla
     * yeniden oynanabilir (H5).
     */
    data class EpisodeEnd(
        val endingId: String?,
        val hasNext: Boolean,
        val season: Int = 1,
        val endingTitle: String? = null,
        val canReplay: Boolean = false,
    ) : GamePrompt

    /** Bu numaradan henüz bölüm yok. */
    data object ComingSoon : GamePrompt

    /** Oyuncunun bitirdiği ilk bölümün sonunda, bölüm sonu kartından önce (E8 §5.5): "[ownerName] yazınca haber verelim mi?" */
    data class NotificationQuestion(val ownerName: String) : GamePrompt
}

enum class GameFailure {
    /** Kayıt ya da bölüm uygulamanın daha yeni bir sürümünü istiyor. */
    NEEDS_UPDATE,

    /** Kayıt ya da bölüm okunamadı. Kayda dokunulmadı. */
    BROKEN,
}

/** Hangi soruya ([GameUiState.promptId]) verildiği bilinen eylem. */
internal data class GameInput(val promptId: Int, val action: GameAction)

/** Oyuncunun eylemleri. Akışın beklemediği eylem ya da önceki bir soruya verilmiş eylem yok sayılır. */
sealed interface GameAction {
    /** [index] seçeneğin gruptaki asıl sırasıdır ([VisibleOption.index]). */
    data class Choose(val index: Int) : GameAction

    data class AnswerEvidence(val found: Boolean) : GameAction

    /** Bekleme sürerken verilebilen atlama eylemleri (H2). Hak, bakiye ya da üyelik yoksa yok sayılır. */
    sealed interface SkipAction : GameAction

    /** Geliştirme sürümündeki ücretsiz atlama: hak harcamaz. */
    data object SkipWait : SkipAction

    /** Oyuncunun ücretsiz atlama hakkı (E8 §5.4: ilk 3 bekleme). Hak kalmadıysa yok sayılır. */
    data object FreeSkip : SkipAction

    /** Anahtarla atlama (H2): bedel o anki kalan süreye göre (1–3); bakiye yetmiyorsa yok sayılır. */
    data object KeySkip : SkipAction

    /** Ödüllü reklam izlendi (F4): bekleme 30 dakika kısalır; bugünkü 10 hak dolduysa yok sayılır. */
    data object AdShorten : SkipAction

    /** Kulüp üyesinin sınırsız atlaması (H2, H4); üyelik yoksa yok sayılır. */
    data object ClubSkip : SkipAction

    /** Bildirim izni sorusunun cevabı: [enabled] bildirim gösterilebilir mi (izin penceresinin sonucu ya da "Şimdi değil"). */
    data class AnswerNotification(val enabled: Boolean) : GameAction

    /** Bölüm sonundaki eylemler. */
    sealed interface EndAction : GameAction

    data object NextEpisode : EndAction

    /** Bitmiş bölümü 1 anahtarla baştan oyna (H5); bakiye yetmiyorsa yok sayılır. */
    data object Replay : EndAction
}
