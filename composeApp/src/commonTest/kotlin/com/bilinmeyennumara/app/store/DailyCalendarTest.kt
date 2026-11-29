package com.bilinmeyennumara.app.store

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DailyCalendarTest {
    @Test
    fun daysBeforeTodayAreClaimedAndTodayAfterClaiming() {
        val calendar = DailyCalendar(today = 3, claimedToday = false, claimable = true)
        assertEquals(listOf(DayStatus.CLAIMED, DayStatus.CLAIMED, DayStatus.TODAY, DayStatus.UPCOMING), (1..4).map(calendar::status))
        assertEquals(DayStatus.CLAIMED, calendar.copy(claimedToday = true).status(3))
    }

    @Test
    fun theCalendarHasSevenDays() {
        assertFailsWith<IllegalArgumentException> { DailyCalendar(today = 8, claimedToday = false, claimable = false) }
        assertFailsWith<IllegalArgumentException> { DailyCalendar(today = 0, claimedToday = false, claimable = false) }
    }
}
