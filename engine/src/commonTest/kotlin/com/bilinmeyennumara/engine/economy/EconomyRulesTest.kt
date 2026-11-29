package com.bilinmeyennumara.engine.economy

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class EconomyRulesTest {
    private val rules = EconomyRules()

    @Test
    fun skipCostFollowsTheReportsTable() {
        assertEquals(1, rules.skipKeys(29.minutes.inWholeMilliseconds))
        assertEquals(2, rules.skipKeys(30.minutes.inWholeMilliseconds))
        assertEquals(2, rules.skipKeys(2.hours.inWholeMilliseconds))
        assertEquals(3, rules.skipKeys(2.hours.inWholeMilliseconds + 1))
    }

    @Test
    fun anAdShortensByHalfAnHourAndEndsShortWaits() {
        assertEquals(15.minutes.inWholeMilliseconds, rules.remainingAfterAd(45.minutes.inWholeMilliseconds))
        assertEquals(0, rules.remainingAfterAd(10.minutes.inWholeMilliseconds))
    }

    @Test
    fun theCalendarHasSevenDaysWithTheBigRewardLast() {
        assertEquals(EconomyRules.DAYS, rules.dailyRewards.size)
        assertEquals(rules.dailyRewards.max(), rules.dailyRewards.last())
        assertFailsWith<IllegalArgumentException> { EconomyRules(dailyRewards = listOf(1, 2, 3)) }
    }
}
