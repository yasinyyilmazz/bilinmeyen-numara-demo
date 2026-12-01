package com.bilinmeyennumara.app.game

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Sohbetin oynatılma hızı (K4). Yayın sürümünde ve varsayılan olarak [Normal]: "yazıyor…" ve duraklamalar senaryodaki gibi,
 * beklemeler oyuncuyu bekler. Geliştirme sürümünde [QuickPlayback] hızlı test modunu uygular. Seçim süreleri (`@gecikme`),
 * efektler ve sesler hiçbir modda değişmez.
 */
interface PlaybackMode {
    /** Karakterin mesajından önceki "yazıyor…" süresi. */
    fun typingMillis(millis: Long): Long

    /** `@duraklat` süresi. */
    fun pauseMillis(millis: Long): Long

    /** true ise her bekleme (süre, saat, şarj) soru gösterilmeden geliştirici atlamasıyla geçilir. */
    val autoSkipWaits: Boolean

    data object Normal : PlaybackMode {
        override fun typingMillis(millis: Long): Long = millis

        override fun pauseMillis(millis: Long): Long = millis

        override val autoSkipWaits: Boolean = false
    }
}

/** Geliştiricinin hızlı test modu anahtarı. Yalnız bellekte: kayda ve ayarlara yazılmaz, uygulama kapanınca kapanır. */
class QuickMode {
    private val state = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = state.asStateFlow()

    fun set(on: Boolean) {
        state.value = on
    }
}

/**
 * Geliştirme sürümünün oynatma modu: [quick] açıkken süreler 10'da 1 (en az [MIN_MILLIS]; zaten kısa süre uzamaz) ve
 * beklemeler kendiliğinden atlanır, kapalıyken [PlaybackMode.Normal] gibi. Anahtar her çağrıda okunur: açılınca sürmekte
 * olan sohbet de hızlanır.
 */
class QuickPlayback(private val quick: QuickMode) : PlaybackMode {
    override fun typingMillis(millis: Long): Long = scaled(millis)

    override fun pauseMillis(millis: Long): Long = scaled(millis)

    override val autoSkipWaits: Boolean get() = quick.enabled.value

    private fun scaled(millis: Long): Long = when {
        !quick.enabled.value || millis <= MIN_MILLIS -> millis
        else -> maxOf(millis / SPEED, MIN_MILLIS)
    }

    private companion object {
        const val SPEED = 10
        const val MIN_MILLIS = 60L
    }
}
