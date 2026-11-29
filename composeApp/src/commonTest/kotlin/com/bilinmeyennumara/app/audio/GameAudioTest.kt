package com.bilinmeyennumara.app.audio

import com.bilinmeyennumara.platform.AudioPlayer
import com.bilinmeyennumara.platform.VoicePlayback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** F2: ayarlar, sahne değişimi, sesli mesaj. */
class GameAudioTest {
    private val player = RecordingPlayer()
    private val files = AudioFiles { story, id -> if (id == "yok") null else "$story/$id" }
    private val audio = GameAudio(player, files)
    private val on = AudioSettings(music = true, sounds = true)

    @Test
    fun sceneChangeChangesMusicAndAmbience() {
        audio.scene("test", "gerilim", "yagmur", on)
        audio.scene("test", "sakin", null, on)
        assertEquals(listOf<String?>("test/gerilim", "test/sakin"), player.music)
        assertEquals(listOf("test/yagmur", null), player.ambience)
    }

    @Test
    fun musicOffSilencesMusicAndAmbience() {
        audio.scene("test", "gerilim", "yagmur", on.copy(music = false))
        assertEquals(listOf<String?>(null), player.music)
        assertEquals(listOf<String?>(null), player.ambience)
    }

    @Test
    fun soundsOffSilencesEffectsOnly() {
        audio.effect("test", "kapi", on.copy(sounds = false))
        assertEquals(emptyList(), player.effects)
        audio.effect("test", "kapi", on)
        assertEquals(listOf("test/kapi"), player.effects)
    }

    /** Sesli mesaj içeriktir: ayarlar kapalıyken de dosyası bulunur ve çalar. */
    @Test
    fun voiceIgnoresSettings() {
        audio.scene("test", null, null, AudioSettings(music = false, sounds = false))
        val uri = audio.voiceUri("test", "kerem_01")!!
        audio.toggleVoice(uri)
        assertEquals(listOf("test/kerem_01"), player.voices)
    }

    @Test
    fun missingFilesStaySilent() {
        audio.scene("test", "yok", null, on)
        audio.effect("test", "yok", on)
        assertEquals(listOf<String?>(null), player.music)
        assertEquals(emptyList(), player.effects)
        assertNull(audio.voiceUri("test", "yok"))
    }

    @Test
    fun leavingTheChatStopsEverything() {
        audio.scene("test", "gerilim", "yagmur", on)
        audio.leave()
        assertEquals(null, player.music.last())
        assertEquals(null, player.ambience.last())
        assertEquals(1, player.voiceStops)
    }

    @Test
    fun storyFolderComesBeforeSharedFolder() {
        assertEquals(
            listOf("ses/test/kapi.mp3", "ses/test/kapi.wav", "ses/ortak/kapi.mp3", "ses/ortak/kapi.wav"),
            candidates("test", "kapi"),
        )
    }
}

private class RecordingPlayer : AudioPlayer {
    val music = mutableListOf<String?>()
    val ambience = mutableListOf<String?>()
    val effects = mutableListOf<String>()
    val voices = mutableListOf<String>()
    var voiceStops = 0
    override val voice: StateFlow<VoicePlayback?> = MutableStateFlow(null)

    override fun music(uri: String?) {
        music += uri
    }

    override fun ambience(uri: String?) {
        ambience += uri
    }

    override fun effect(uri: String) {
        effects += uri
    }

    override fun toggleVoice(uri: String) {
        voices += uri
    }

    override fun stopVoice() {
        voiceStops++
    }

    override fun pause() = Unit

    override fun resume() = Unit
}
