package com.bilinmeyennumara.app.dev

import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.dev_sample_deniz_1
import com.bilinmeyennumara.app.resources.dev_sample_deniz_wait
import com.bilinmeyennumara.app.resources.dev_sample_player_1
import com.bilinmeyennumara.app.resources.dev_sample_selin_1
import com.bilinmeyennumara.app.resources.dev_sample_selin_2
import com.bilinmeyennumara.app.resources.dev_sample_speaker_deniz
import com.bilinmeyennumara.app.resources.dev_sample_speaker_selin
import com.bilinmeyennumara.data.SaveRepository
import com.bilinmeyennumara.engine.model.Attachment
import com.bilinmeyennumara.engine.model.SeasonInfo
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.HistoryEntry
import com.bilinmeyennumara.engine.save.PendingWait
import com.bilinmeyennumara.engine.save.PlayerSave
import com.bilinmeyennumara.engine.save.Position
import com.bilinmeyennumara.engine.save.StoryProgress
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import kotlin.time.Clock

/**
 * Geliştirici araçları (sadece geliştirme sürümünde, Ayarlar'dan). Rapor: test sürümünde beklemeleri sıfırlamak gibi
 * işler için gizli bir ekran. Oyun ekranı (E3) gelene kadar mesaj kutusunu gerçek kayıtla denemeye yarar.
 */
class DeveloperTools(private val saves: SaveRepository, private val clock: Clock) {
    /** Örnek kayıt: Gece 03.12'de bekleme bitmiş (yeni mesaj), Kayıp Sinyal'de bekleme sürüyor, Ayla 1998 başlanmamış. */
    suspend fun loadSample() {
        val texts =
            SampleTexts(
                selin = getString(Res.string.dev_sample_speaker_selin),
                deniz = getString(Res.string.dev_sample_speaker_deniz),
                selin1 = getString(Res.string.dev_sample_selin_1),
                player1 = getString(Res.string.dev_sample_player_1),
                selin2 = getString(Res.string.dev_sample_selin_2),
                deniz1 = getString(Res.string.dev_sample_deniz_1),
                denizWait = getString(Res.string.dev_sample_deniz_wait),
            )
        val now = clock.now().toEpochMilliseconds()
        saves.update { sampleSave(now, texts) }
    }

    suspend fun reset() {
        saves.update { PlayerSave.empty() }
    }

    /**
     * "Bölüme git" (K4): yalnız [jump]'ın hikâyesinin kaydı o bölümün başına alınır ([jumpProgress]); diğer hikâyelere dokunulmaz.
     * Desteklenmeyen bölümde (sonraki bir sezonun 1. bölümü) kayıt değişmez ve false döner.
     */
    suspend fun jumpTo(jump: EpisodeJump): Boolean {
        val progress = jumpProgress(jump.season, jump.episode) ?: return false
        saves.update { it.withProgress(jump.storyId, progress) }
        return true
    }
}

data class SampleTexts(
    val selin: String,
    val deniz: String,
    val selin1: String,
    val player1: String,
    val selin2: String,
    val deniz1: String,
    val denizWait: String,
)

/** Örnek kaydın zaman çizelgesi: şu andan kaç dakika önce/sonra. */
private object Sample {
    const val MINUTE = 60_000L
    const val SELIN_FIRST_AGO = 190L
    const val PLAYER_REPLY_AGO = 188L
    const val SELIN_PHOTO_AGO = 187L
    const val GECE_WAIT_STARTED_AGO = 70L
    const val GECE_WAIT_ENDED_AGO = 10L
    const val DENIZ_VOICE_AGO = 13L
    const val DENIZ_WAIT_LEFT = 47L
    const val GECE_NODE = 12
    const val KAYIP_NODE = 30
    const val KAYIP_BATTERY = 21
}

/** Örnek kayıt (testli). Zamanlar [now]'a göredir. */
fun sampleSave(now: Long, t: SampleTexts): PlayerSave {
    fun ago(minutes: Long) = now - minutes * Sample.MINUTE
    val s1b1 = EpisodeRef(1, 1)
    val gece =
        StoryProgress(
            position = Position(1, 1, Sample.GECE_NODE),
            history =
            listOf(
                HistoryEntry.Message(s1b1, ago(Sample.SELIN_FIRST_AGO), t.selin, t.selin1),
                HistoryEntry.Choice(s1b1, ago(Sample.PLAYER_REPLY_AGO), "giris#1", 0, t.player1),
                HistoryEntry.Message(s1b1, ago(Sample.SELIN_PHOTO_AGO), t.selin, t.selin2, Attachment.Photo("kapi_alti")),
            ),
            pendingWait = PendingWait(ago(Sample.GECE_WAIT_ENDED_AGO), "", ago(Sample.GECE_WAIT_STARTED_AGO)),
        )
    val kayip =
        StoryProgress(
            position = Position(1, 1, Sample.KAYIP_NODE),
            battery = Sample.KAYIP_BATTERY,
            history = listOf(HistoryEntry.Message(s1b1, ago(Sample.DENIZ_VOICE_AGO), t.deniz, t.deniz1, Attachment.Voice("deniz_01"))),
            pendingWait = PendingWait(ago(-Sample.DENIZ_WAIT_LEFT), t.denizWait, ago(Sample.DENIZ_VOICE_AGO)),
        )
    return PlayerSave.empty().withProgress("gece0312", gece).withProgress("kayipsinyal", kayip)
}

/**
 * Geliştirici araçları (sadece geliştirme sürümünde Ayarlar'da görünür). [quickMode] hızlı test modunun anahtarı, [onQuickMode]
 * onu değiştirir; [onJumpToEpisode] "Bölüme git" ekranını açar (K4).
 */
data class DeveloperActions(
    val onDesignPreview: () -> Unit,
    val onLoadSample: () -> Unit,
    val onReset: () -> Unit,
    val quickMode: Boolean = false,
    val onQuickMode: (Boolean) -> Unit = {},
    val onJumpToEpisode: () -> Unit = {},
)

/** "Bölüme git" ekranındaki bir hikâye (K4): adı ve yayındaki sezonları (hikâye dizininden; dizin yoksa boş). */
data class JumpStory(val storyId: String, val title: StringResource, val seasons: List<SeasonInfo>)
