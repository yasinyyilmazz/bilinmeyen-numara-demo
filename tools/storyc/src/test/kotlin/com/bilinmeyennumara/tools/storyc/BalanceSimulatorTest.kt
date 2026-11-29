package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.tools.storyc.BalanceSimulator.Strategy
import kotlin.test.Test
import kotlin.test.assertTrue

/** H6 kabul kriteri: rapordaki denge hedefi tutuyor mu (para harcamayan ~1 gün, ödeyen ~15 dk). */
class BalanceSimulatorTest {
    private val simulator = BalanceSimulator()

    @Test
    fun patientPlayerFinishesEveryProfileWithinADay() {
        BalanceSimulator.PROFILES.forEach { profile ->
            BalanceSimulator.START_HOURS.forEach { hour ->
                val result = simulator.run(profile, Strategy.PATIENT, hour, keys = 5, freeSkips = 0)
                assertTrue(result.minutes <= 26 * 60, "${profile.name} $hour.00: ${result.minutes} dk")
            }
        }
    }

    @Test
    fun payingPlayerFinishesATypicalEpisodeInAboutFifteenMinutes() {
        val result = simulator.run(BalanceSimulator.PROFILES[1], Strategy.PAYING, 19, keys = 0, freeSkips = 0)
        assertTrue(result.minutes <= 16, "${result.minutes} dk")
    }

    @Test
    fun adsAndEarnedKeysAreFasterThanWaiting() {
        val typical = BalanceSimulator.PROFILES[1]
        val patient = simulator.run(typical, Strategy.PATIENT, 9, keys = 5, freeSkips = 0).minutes
        assertTrue(simulator.run(typical, Strategy.ADS, 9, keys = 5, freeSkips = 0).minutes < patient)
        assertTrue(simulator.run(typical, Strategy.EARNED_KEYS, 9, keys = 5, freeSkips = 0).minutes < patient)
    }

    @Test
    fun reportListsEveryCombination() {
        val report = balanceReport()
        val rows = report.lines().count { it.startsWith("| ") && it.contains(" dk |") }
        assertTrue(rows >= BalanceSimulator.PROFILES.size * BalanceSimulator.START_HOURS.size * Strategy.entries.size)
    }
}
