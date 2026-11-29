package com.bilinmeyennumara.app.ui.design

import com.bilinmeyennumara.app.ui.screens.voiceDurationMillis
import kotlin.test.Test
import kotlin.test.assertEquals

/** Ekran okuyucu okunuşları (E9 §3). */
class SpokenTest {
    @Test
    fun remainingIsSpokenInMinutes() {
        assertEquals(SpokenDuration.LessThanMinute, spokenRemaining(30_000))
        assertEquals(SpokenDuration.Minutes(1), spokenRemaining(60_000))
        assertEquals(SpokenDuration.Minutes(2), spokenRemaining(61_000))
        assertEquals(SpokenDuration.Minutes(5), spokenRemaining(4 * 60_000L + 59_000))
        assertEquals(SpokenDuration.HoursMinutes(1, 20), spokenRemaining(80 * 60_000L))
        assertEquals(SpokenDuration.Hours(2), spokenRemaining(120 * 60_000L))
    }

    @Test
    fun maskedNumberEndsWithTheVisibleDigits() {
        assertEquals("47", maskedNumberEnding("+90 5██ ███ ██ 47"))
        assertEquals("00", maskedNumberEnding("+90 5██ ███ ██ 00 "))
        assertEquals(null, maskedNumberEnding("Bilinmeyen"))
    }

    @Test
    fun voiceSecondsMatchTheBubble() {
        // Balon "0:02" gösterir (formatCountdown saniyeyi yukarı yuvarlar); okunuş da 2 saniye.
        assertEquals("0:02", formatCountdown(1_350))
        assertEquals(2, spokenSeconds(1_350))
        val voice = voiceDurationMillis("beni duyuyor musun")
        assertEquals(formatCountdown(voice).substringAfter(":").toLong(), spokenSeconds(voice))
    }
}
