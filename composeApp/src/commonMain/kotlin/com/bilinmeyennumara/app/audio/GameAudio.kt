package com.bilinmeyennumara.app.audio

import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.platform.AudioPlayer
import com.bilinmeyennumara.platform.VoicePlayback
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.MissingResourceException

/**
 * Ses kimliğinden dosya adresi (F2). Dosya yoksa null: ses henüz üretilmedi (I3, I4), oyun sessiz sürer.
 * Arama sırası: hikâyenin klasörü, sonra bütün hikâyelerin ortak klasörü; her birinde önce `.mp3`, sonra `.wav`.
 */
fun interface AudioFiles {
    fun uriOf(storyId: String, id: String): String?
}

/** Uygulamaya gömülü sesler: `composeResources/files/ses/<hikâye>/<kimlik>.mp3` (test tonları `.wav`). */
class BundledAudioFiles : AudioFiles {
    private val found = mutableMapOf<String, String?>()

    override fun uriOf(storyId: String, id: String): String? = found.getOrPut("$storyId/$id") {
        candidates(storyId, id).firstNotNullOfOrNull(::uriOrNull)
    }

    @Suppress("SwallowedException")
    private fun uriOrNull(path: String): String? = try {
        Res.getUri("files/$path")
    } catch (e: MissingResourceException) {
        null
    }
}

/** Bir sesin aranacağı yollar, sırayla. */
internal fun candidates(storyId: String, id: String): List<String> =
    listOf(storyId, SHARED_FOLDER).flatMap { folder -> EXTENSIONS.map { "ses/$folder/$id.$it" } }

/** Müzik ve efekt ayarları (Ayarlar: "Müzik ve ortam sesi", "Ses efektleri"). */
data class AudioSettings(val music: Boolean, val sounds: Boolean)

/**
 * Sahnenin ve senaryonun sesleri (F2). Müzik anahtarı müzik ve ortam sesini, efekt anahtarı `@ses` efektlerini susturur.
 * Sesli mesajlar içeriktir (yazılı hâli de var), oyuncu dokununca çalar; ayarlara bağlı değildir.
 */
class GameAudio(private val player: AudioPlayer, private val files: AudioFiles) {
    val voice: StateFlow<VoicePlayback?> = player.voice

    /** Sahnenin müziği ve ortam sesi. Aynı müzik sürerken çağrılırsa baştan başlamaz (oynatıcı korur). */
    fun scene(storyId: String, musicId: String?, ambienceId: String?, settings: AudioSettings) {
        player.music(musicId?.takeIf { settings.music }?.let { files.uriOf(storyId, it) })
        player.ambience(ambienceId?.takeIf { settings.music }?.let { files.uriOf(storyId, it) })
    }

    fun effect(storyId: String, soundId: String, settings: AudioSettings) {
        if (!settings.sounds) return
        files.uriOf(storyId, soundId)?.let(player::effect)
    }

    /** Sesli mesajın dosyası; yoksa null (balon süreyi yazılı hâlden tahmin eder). */
    fun voiceUri(storyId: String, audioId: String): String? = files.uriOf(storyId, audioId)

    fun toggleVoice(uri: String) = player.toggleVoice(uri)

    /** Sohbetten çıkınca: müzik, ortam ve sesli mesaj susar. */
    fun leave() {
        player.music(null)
        player.ambience(null)
        player.stopVoice()
    }
}

private const val SHARED_FOLDER = "ortak"
private val EXTENSIONS = listOf("mp3", "wav")
