package com.bilinmeyennumara.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.bilinmeyennumara.app.audio.AudioSettings
import com.bilinmeyennumara.app.audio.GameAudio
import com.bilinmeyennumara.app.game.GameUiState
import com.bilinmeyennumara.data.SettingsRepository
import org.koin.compose.koinInject

/**
 * Sohbetin sesleri (F2): sahnenin müziği ve ortam sesi, senaryodaki `@ses` efektleri. Sohbetten çıkınca hepsi susar.
 * Sesli mesajlar için oynatıcıyı döndürür (balon dokununca çalar).
 */
@Composable
internal fun GameSound(
    storyId: String,
    state: GameUiState,
    audio: GameAudio = koinInject(),
    settings: SettingsRepository = koinInject(),
): StoryVoices {
    val current by settings.settings.collectAsState(null)
    val audioSettings = current?.let { AudioSettings(music = it.music, sounds = it.sounds) }
    LaunchedEffect(state.loading, state.stage.musicId, state.stage.ambienceId, audioSettings) {
        if (!state.loading && audioSettings != null) audio.scene(storyId, state.stage.musicId, state.stage.ambienceId, audioSettings)
    }
    LaunchedEffect(state.sound?.id) {
        val sound = state.sound ?: return@LaunchedEffect
        if (audioSettings != null) audio.effect(storyId, sound.soundId, audioSettings)
    }
    DisposableEffect(audio) { onDispose { audio.leave() } }
    return remember(storyId, audio) { StoryVoices(storyId, audio) }
}
