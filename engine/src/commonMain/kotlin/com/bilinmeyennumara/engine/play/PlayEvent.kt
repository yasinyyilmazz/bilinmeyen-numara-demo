package com.bilinmeyennumara.engine.play

import com.bilinmeyennumara.engine.model.Attachment
import com.bilinmeyennumara.engine.model.EffectKind
import com.bilinmeyennumara.engine.model.Region
import com.bilinmeyennumara.engine.save.StoryProgress
import com.bilinmeyennumara.engine.save.WaitCause

/**
 * Oynatıcının arayüze bildirdiği olaylar. Arayüz her olayı gösterir, sonra yeniden `next()` çağırır;
 * [AwaitChoice], [AwaitEvidence], [Waiting], [EpisodeEnded] ve [SeasonEnded] dışındaki her olaydan sonra
 * akış kendiliğinden devam eder.
 */
sealed interface PlayEvent {
    /** Bir mesaj. [typingMillis] kadar "yazıyor…" gösterildikten sonra mesaj görünür. Oyuncunun mesajında 0'dır. */
    data class ShowMessage(
        val speaker: String,
        val text: String,
        val attachment: Attachment?,
        val typingMillis: Long,
        val fromPlayer: Boolean,
    ) : PlayEvent

    data class SceneChanged(val imageId: String, val musicId: String?, val ambienceId: String?) : PlayEvent

    data class PhoneMomentStarted(val roomId: String) : PlayEvent

    /** `musicId == null`: müzik durur. */
    data class MusicChanged(val musicId: String?) : PlayEvent

    data class PlaySound(val soundId: String) : PlayEvent

    data class ShowEffect(val effect: EffectKind) : PlayEvent

    /** Bildirimsiz kısa sessizlik. */
    data class Pause(val millis: Long) : PlayEvent

    /**
     * Oyuncunun seçim yapması bekleniyor. Akış `choose()` çağrılana kadar burada durur.
     * Seçimde `@gecikme` varsa [deadlineEpochMillis]'e kadar cevap gelmezse `next()` gecikme etiketine geçer
     * (karakter cevapsızlığa tepki verir); bildirim bu ana planlanır.
     */
    data class AwaitChoice(val choiceId: String, val options: List<VisibleOption>, val deadlineEpochMillis: Long?) : PlayEvent

    /**
     * Gerçek zamanlı bekleme sürüyor: arayüz bekleme kartını (sayaç, atlama seçenekleri) gösterir.
     * Bekleme bitene ya da atlanana kadar `next()` bu olayı tekrar döndürür; sonra akış kendiliğinden devam eder.
     */
    data class Waiting(
        val untilEpochMillis: Long,
        val remainingMillis: Long,
        val notification: String,
        val cause: WaitCause = WaitCause.SCRIPT,
    ) : PlayEvent

    /**
     * Delil (D6): oyuncu [photoId] fotoğrafında [regionId] bölgesini arar. Akış `answerEvidence()` çağrılana kadar burada durur.
     * Dokunulan yerin bölgede olup olmadığına ekran karar verir (bölge koordinatları varlık listesinde).
     */
    data class AwaitEvidence(val photoId: String, val regionId: String, val region: Region? = null) : PlayEvent

    /** Şarj değişti (D6): [level] yeni seviye (0–100). 0'a düştüyse ardından şarj beklemesi gelir. */
    data class BatteryChanged(val level: Int, val delta: Int) : PlayEvent

    /** Arşivdeki bir öğe yeni hâline geçti (D6). Oyuncu Arşiv'i bir sonraki açışında görür. */
    data class GalleryChanged(val itemId: String, val stateId: String) : PlayEvent

    data object EpisodeEnded : PlayEvent

    /** Sezon finali [endingId] sonuyla bitti; son kaydedildi. Arayüz son kartını gösterir. Akış burada durur. */
    data class SeasonEnded(val endingId: String) : PlayEvent
}

/**
 * Seçim grubunda gösterilecek bir seçenek. [index], gruptaki asıl sırasıdır (gizli seçenekler atlanır, sıra korunur).
 * [remembered]: seçenek güveni ya da bir bayrağı değiştirir; seçilince oyun "X bunu hatırlayacak" etiketini gösterir (E8).
 */
data class VisibleOption(val index: Int, val text: String, val remembered: Boolean = false)

/**
 * `next()` sonucu: gösterilecek olay ve güncellenmiş ilerleme (kaydedilmeli).
 * [nodeIndex] olayı üreten düğümün bölümdeki sırasıdır (geliştirici ekranı ve otomatik oynatma için); şarj beklemesinde null.
 */
data class Step(val event: PlayEvent, val progress: StoryProgress, val nodeIndex: Int?)
