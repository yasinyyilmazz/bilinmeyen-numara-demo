package com.bilinmeyennumara.app.ui.effects

import com.bilinmeyennumara.platform.HapticPattern
import com.bilinmeyennumara.platform.Haptics
import kotlin.test.Test
import kotlin.test.assertEquals

/** F3 kabul kriteri: titreşim ayarlardan kapatılabiliyor. */
class GameHapticsTest {
    private val played = mutableListOf<HapticPattern>()
    private val phone = Haptics { played += it }

    @Test
    fun vibrationOffPlaysNothing() {
        GameHaptics(phone, enabled = false).apply {
            play(HapticPattern.MESSAGE)
            play(HapticPattern.EFFECT)
        }
        assertEquals(emptyList(), played)
    }

    @Test
    fun vibrationOnPlaysEveryPattern() {
        GameHaptics(phone, enabled = true).apply {
            play(HapticPattern.MESSAGE)
            play(HapticPattern.EFFECT)
        }
        assertEquals(listOf(HapticPattern.MESSAGE, HapticPattern.EFFECT), played)
    }
}
