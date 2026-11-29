package com.bilinmeyennumara.platform

import android.content.Context
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

actual fun PlatformContext.audioPlayer(): AudioPlayer = AndroidAudioPlayer(applicationContext)

/**
 * Media3 ExoPlayer ile sesler (F2, rapor): müzik, ortam, efekt ve sesli mesaj için ayrı oynatıcılar. Ses odağı tek
 * istekle elle yönetilir (her oynatıcı kendi odağını isteseydi birbirini durdururdu): başka uygulama çalınca hepsi
 * durur, kısa kesintide kısılır. Hiçbir şey çalmıyorsa odak bırakılır; oyuncunun müziği boşuna kesilmez.
 */
private class AndroidAudioPlayer(context: Context) : AudioPlayer {
    private val main = Handler(Looper.getMainLooper())
    private val focus = AudioFocus(context, main) { refresh(acquire = false) }
    private val music = Channel(context, loop = true)
    private val ambience = Channel(context, loop = true)
    private val effects = Channel(context, loop = false)
    private val voiceChannel = Channel(context, loop = false, onEnded = { stopVoice() })
    private val voiceState = MutableStateFlow<VoicePlayback?>(null)
    private var voiceWanted = false
    private var foreground = true
    private val ticker =
        object : Runnable {
            override fun run() {
                publishVoice()
                if (voiceChannel.uri != null) main.postDelayed(this, TICK_MILLIS)
            }
        }

    override val voice: StateFlow<VoicePlayback?> = voiceState

    override fun music(uri: String?) {
        music.load(uri)
        refresh(acquire = true)
    }

    override fun ambience(uri: String?) {
        ambience.load(uri)
        refresh(acquire = true)
    }

    override fun effect(uri: String) {
        if (!foreground || !focus.acquire()) return
        effects.load(uri)
        effects.restart()
        refresh(acquire = false)
    }

    override fun toggleVoice(uri: String) {
        if (voiceChannel.uri == uri) {
            voiceWanted = !voiceWanted
        } else {
            voiceChannel.load(uri)
            voiceChannel.restart()
            voiceWanted = true
            main.removeCallbacks(ticker)
            main.post(ticker)
        }
        refresh(acquire = voiceWanted)
        publishVoice()
    }

    override fun stopVoice() {
        voiceWanted = false
        voiceChannel.load(null)
        main.removeCallbacks(ticker)
        voiceState.value = null
        refresh(acquire = false)
    }

    override fun pause() {
        foreground = false
        refresh(acquire = false)
    }

    override fun resume() {
        foreground = true
        refresh(acquire = true)
    }

    /** Oynatıcıları ön plan ve odak durumuna göre çalar ya da duraklatır. [acquire]: odak kaybedildiyse yeniden iste. */
    private fun refresh(acquire: Boolean) {
        val wanted = music.uri != null || ambience.uri != null || voiceWanted
        when {
            !wanted -> focus.release()
            acquire && foreground -> focus.acquire()
        }
        val audible = foreground && focus.held
        val volume = if (focus.ducked) DUCKED_VOLUME else 1f
        music.apply(audible, volume)
        ambience.apply(audible, volume)
        effects.apply(audible, volume)
        voiceChannel.apply(audible && voiceWanted, volume)
        publishVoice()
    }

    private fun publishVoice() {
        val uri = voiceChannel.uri ?: return
        voiceState.value =
            VoicePlayback(uri, voiceChannel.position(), voiceChannel.duration(), playing = voiceWanted && foreground && focus.held)
    }

    private companion object {
        const val TICK_MILLIS = 100L
        const val DUCKED_VOLUME = 0.25f
    }
}

/** Uygulamanın tek ses odağı isteği. */
private class AudioFocus(context: Context, handler: Handler, private val onChange: () -> Unit) {
    private val manager = context.getSystemService(AudioManager::class.java)
    private val request =
        AudioFocusRequest
            .Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                android.media.AudioAttributes
                    .Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_GAME)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            ).setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener({ change -> changed(change) }, handler)
            .build()

    var held = false
        private set
    var ducked = false
        private set

    fun acquire(): Boolean {
        if (!held) held = manager?.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return held
    }

    fun release() {
        if (held) manager?.abandonAudioFocusRequest(request)
        held = false
        ducked = false
    }

    private fun changed(change: Int) {
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                held = true
                ducked = false
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> ducked = true

            // Kısa kesinti (arama, sesli asistan): istek kayıtlı kalır, odak dönünce GAIN gelir.
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> held = false

            // Başka bir uygulama çalmaya başladı: oyuncu uygulamaya dönünce (resume) yeniden istenir.
            AudioManager.AUDIOFOCUS_LOSS -> release()
        }
        onChange()
    }
}

/** Tek bir oynatıcı. Oynatıcı ilk seste kurulur; dosya açılamazsa o ses susar. */
private class Channel(private val context: Context, private val loop: Boolean, private val onEnded: () -> Unit = {}) {
    private var player: ExoPlayer? = null

    var uri: String? = null
        private set

    fun load(next: String?) {
        if (next == uri) return
        uri = next
        val player = player ?: if (next == null) return else create()
        if (next == null) {
            player.stop()
            player.clearMediaItems()
        } else {
            player.setMediaItem(MediaItem.fromUri(next))
            player.prepare()
        }
    }

    fun restart() {
        player?.seekTo(0)
    }

    fun apply(play: Boolean, volume: Float) {
        val player = player ?: return
        player.volume = volume
        player.playWhenReady = play && uri != null
    }

    fun position(): Long = player?.currentPosition ?: 0

    fun duration(): Long = player?.duration?.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0

    private fun create(): ExoPlayer = ExoPlayer
        .Builder(context)
        .build()
        .apply {
            setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_GAME).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                false,
            )
            repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            addListener(
                object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        // Dosya yok ya da açılamadı: bu ses susar; oyun sürer.
                        uri = null
                        stop()
                        clearMediaItems()
                        onEnded()
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED && !loop) onEnded()
                    }
                },
            )
        }.also { player = it }
}
