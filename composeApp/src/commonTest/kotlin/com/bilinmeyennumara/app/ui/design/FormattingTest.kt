package com.bilinmeyennumara.app.ui.design

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class FormattingTest {
    @Test
    fun countdownRoundsSecondsUpAndShowsHoursOnlyWhenNeeded() {
        assertEquals("0:00", formatCountdown(0))
        assertEquals("0:00", formatCountdown(-5_000))
        assertEquals("0:01", formatCountdown(1))
        assertEquals("0:42", formatCountdown(41_001))
        assertEquals("47:12", formatCountdown(47 * 60_000L + 12_000))
        assertEquals("59:59", formatCountdown(3_599_000))
        assertEquals("1:00:00", formatCountdown(3_600_000))
        assertEquals("1:05:09", formatCountdown(3_909_000))
        assertEquals("4:00:00", formatCountdown(4 * 3_600_000L))
    }

    @Test
    fun badgeTextCapsAtNinetyNine() {
        assertEquals("1", badgeText(1))
        assertEquals("99", badgeText(99))
        assertEquals("99+", badgeText(100))
    }

    @Test
    fun turkishUppercaseKeepsTheDots() {
        assertEquals("SELİN", "selin".turkishUppercase())
        assertEquals("IŞIK GÜÇLÜ", "ışık güçlü".turkishUppercase())
        assertEquals("GECE 03.12", "Gece 03.12".turkishUppercase())
        assertEquals("İĞÜŞÖÇ", "iğüşöç".turkishUppercase())
    }

    @Test
    fun waveformIsStableAndInRange() {
        val a = waveformHeights("dinle… ileri… geri…", 28)
        assertEquals(28, a.size)
        assertEquals(a, waveformHeights("dinle… ileri… geri…", 28))
        assertNotEquals(a, waveformHeights("başka bir mesaj", 28))
        assertTrue(a.all { it in 0.25f..1f }, a.toString())
    }

    @Test
    fun waitTextLosesItsFinalPeriodBeforeTheSpokenTemplate() {
        assertEquals("Şarjı bitti. Sabah yazacak", "Şarjı bitti. Sabah yazacak.".withoutFinalPeriod())
        assertEquals("Selin 5 dakika sonra yazacak", "Selin 5 dakika sonra yazacak".withoutFinalPeriod())
    }
}
