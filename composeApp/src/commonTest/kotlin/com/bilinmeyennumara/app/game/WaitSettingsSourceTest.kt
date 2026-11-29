package com.bilinmeyennumara.app.game

import com.bilinmeyennumara.data.AppSettings
import com.bilinmeyennumara.engine.play.QuietHours
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Oyuncunun ayarları beklemeye (E7): sessiz saatler ve gerçek saat modu. */
class WaitSettingsSourceTest {
    private val zone = TimeZone.of("Europe/Istanbul")

    @Test
    fun defaultsAreTheReportsQuietHours() {
        val settings = AppSettings().waitSettings(zone)
        assertEquals(QuietHours.DEFAULT, settings.quietHours)
        assertEquals(zone, settings.timeZone)
        assertEquals(false, settings.realTimeMode)
    }

    @Test
    fun playersHoursAndRealTimeModeAreUsed() {
        val settings = AppSettings(quietStartHour = 22, quietEndHour = 7, realTimeMode = true).waitSettings(zone)
        assertEquals(QuietHours(LocalTime(22, 0), LocalTime(7, 0)), settings.quietHours)
        assertTrue(settings.realTimeMode)
    }

    @Test
    fun quietHoursOffOrEmptyMeansNone() {
        assertNull(AppSettings(quietHours = false).waitSettings(zone).quietHours)
        assertNull(AppSettings(quietStartHour = 5, quietEndHour = 5).waitSettings(zone).quietHours)
    }
}
