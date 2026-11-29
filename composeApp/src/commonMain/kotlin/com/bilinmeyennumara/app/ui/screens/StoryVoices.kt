package com.bilinmeyennumara.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.bilinmeyennumara.app.audio.GameAudio
import com.bilinmeyennumara.app.ui.design.VoiceMessage
import com.bilinmeyennumara.app.ui.design.VoiceState
import kotlinx.coroutines.delay

/** Sohbetin sesli mesaj oynatıcısı (F2). Verilmemişse (testler, önizleme) süre yazılı hâlden tahmin edilir. */
internal class StoryVoices(val storyId: String, val audio: GameAudio)

internal val LocalStoryVoices = staticCompositionLocalOf<StoryVoices?> { null }

/**
 * Sesli mesaj. Dosyası varsa (I3) gerçek ses çalar, ilerleme ve süre oynatıcıdan gelir; yoksa ilerleme yazılı hâlin
 * uzunluğundan tahmin edilir. Yazılı hâli her zaman görünür.
 */
@Composable
internal fun VoiceItem(audioId: String, transcript: String, speaker: String?, description: String) {
    val voices = LocalStoryVoices.current
    val uri = remember(voices, audioId) { voices?.audio?.voiceUri(voices.storyId, audioId) }
    val modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description }
    if (voices != null && uri != null) {
        PlayedVoice(voices.audio, uri, transcript, speaker, modifier)
    } else {
        EstimatedVoice(transcript, speaker, modifier)
    }
}

@Composable
private fun PlayedVoice(audio: GameAudio, uri: String, transcript: String, speaker: String?, modifier: Modifier) {
    val playback by audio.voice.collectAsState()
    val mine = playback?.takeIf { it.uri == uri }
    val duration = mine?.durationMillis?.takeIf { it > 0 } ?: voiceDurationMillis(transcript)
    val progress = mine?.let { (it.positionMillis.toFloat() / duration).coerceIn(0f, 1f) } ?: 0f
    VoiceMessage(
        transcript = transcript,
        state = VoiceState(duration, playing = mine?.playing == true, progress = progress),
        onToggle = { audio.toggleVoice(uri) },
        speaker = speaker,
        modifier = modifier,
    )
}

@Composable
private fun EstimatedVoice(transcript: String, speaker: String?, modifier: Modifier) {
    val duration = remember(transcript) { voiceDurationMillis(transcript) }
    var playing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        while (playing && progress < 1f) {
            delay(VOICE_TICK_MILLIS)
            progress = (progress + VOICE_TICK_MILLIS.toFloat() / duration).coerceAtMost(1f)
        }
        if (progress >= 1f) {
            playing = false
            progress = 0f
        }
    }
    VoiceMessage(
        transcript = transcript,
        state = VoiceState(duration, playing, progress),
        onToggle = { playing = !playing },
        speaker = speaker,
        modifier = modifier,
    )
}

/** Ses dosyası yokken süre tahmini: kelime başına 0,45 sn, 2–30 sn arası. */
fun voiceDurationMillis(transcript: String): Long =
    (transcript.split(' ', '\n').count { it.isNotBlank() } * MILLIS_PER_WORD).coerceIn(MIN_VOICE_MILLIS, MAX_VOICE_MILLIS)

private const val VOICE_TICK_MILLIS = 100L
private const val MILLIS_PER_WORD = 450L
private const val MIN_VOICE_MILLIS = 2_000L
private const val MAX_VOICE_MILLIS = 30_000L
