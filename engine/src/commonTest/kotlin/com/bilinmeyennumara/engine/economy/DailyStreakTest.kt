package com.bilinmeyennumara.engine.economy

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** H3 kabul kriteri: saat değiştirme ve gece yarısı sınırı; seri, telafi hakkı, 7. gün. */
class DailyStreakTest {
    private val rules = EconomyRules()
    private val monday = LocalDate(2026, 11, 9)

    private fun claimDays(vararg days: LocalDate): DailyStreak? {
        var streak: DailyStreak? = null
        days.forEach { day -> DailyRewardRules.claim(streak, day, rules)?.let { streak = it.first } }
        return streak
    }

    @Test
    fun firstClaimIsDayOne() {
        val status = DailyRewardRules.status(null, monday, rules)
        assertEquals(DailyStatus(day = 1, claimed = false, keys = 1), status)
        assertEquals(DailyStreak("2026-11-09", 1) to 1, DailyRewardRules.claim(null, monday, rules))
    }

    /** Gece yarısı sınırı: aynı gün ikinci kez alınamaz, ertesi gün (yerel tarih) alınır. */
    @Test
    fun sameDayIsClaimedOnceNextDayContinues() {
        val streak = claimDays(monday)
        assertNull(DailyRewardRules.claim(streak, monday, rules))
        assertEquals(2, DailyRewardRules.status(streak, monday.plusDays(1), rules).day)
    }

    @Test
    fun seventhDayGivesTheBigRewardThenWraps() {
        val week = (0..6).map { monday.plusDays(it) }.toTypedArray()
        val streak = claimDays(*week)
        assertEquals(7, streak?.day)
        assertEquals(5, rules.dailyRewards[6])
        assertEquals(1, DailyRewardRules.status(streak, monday.plusDays(7), rules).day)
    }

    @Test
    fun oneMissedDayIsForgivenOnce() {
        val streak = claimDays(monday, monday.plusDays(1))
        val graced = DailyRewardRules.status(streak, monday.plusDays(3), rules)
        assertEquals(3, graced.day)
        assertTrue(graced.usesGrace)
        val after = claimDays(monday, monday.plusDays(1), monday.plusDays(3))
        assertTrue(after!!.graceUsed)
        // Aynı turda ikinci kaçırma seriyi bozar.
        assertEquals(1, DailyRewardRules.status(after, monday.plusDays(5), rules).day)
    }

    @Test
    fun twoMissedDaysResetTheStreak() {
        val streak = claimDays(monday, monday.plusDays(1))
        assertEquals(1, DailyRewardRules.status(streak, monday.plusDays(4), rules).day)
    }

    /** Saat geri alınırsa yeni ödül yok; o güne gelinene kadar alınmış sayılır. */
    @Test
    fun clockSetBackGivesNothing() {
        val streak = claimDays(monday, monday.plusDays(1))
        val back = DailyRewardRules.status(streak, monday, rules)
        assertTrue(back.claimed)
        assertNull(DailyRewardRules.claim(streak, monday.minusDays(3), rules))
    }

    /** Saat ileri alınıp alınan ödül, gerçek gün o tarihe gelene kadar yenisini engeller. */
    @Test
    fun clockSetForwardBlocksUntilThatDay() {
        val streak = claimDays(monday, monday.plusDays(5))
        assertFalse(DailyRewardRules.status(streak, monday.plusDays(1), rules).claimable)
    }

    @Test
    fun brokenDateCountsAsNoStreak() {
        assertEquals(1, DailyRewardRules.status(DailyStreak("bozuk", 4), monday, rules).day)
    }

    @Test
    fun clubWeekStartsOnMonday() {
        assertEquals(clubWeekOf(monday), clubWeekOf(monday.plusDays(6)))
        assertEquals(clubWeekOf(monday) + 1, clubWeekOf(monday.plusDays(7)))
        assertEquals(clubWeekOf(monday) - 1, clubWeekOf(monday.minusDays(1)))
    }
}

private fun LocalDate.plusDays(days: Int): LocalDate = LocalDate.fromEpochDays(toEpochDays() + days)

private fun LocalDate.minusDays(days: Int): LocalDate = plusDays(-days)
