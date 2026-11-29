package com.bilinmeyennumara.app.review

import com.bilinmeyennumara.data.AppSettings
import com.bilinmeyennumara.data.SettingsRepository
import com.bilinmeyennumara.platform.StoreReview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

/** F7 kabul kriteri: bekleme ya da satın alma ekranından sonra hiç açılmıyor; 90 günde bir. */
class ReviewPolicyTest {
    private val minute = 60_000L
    private val day = 24 * 60 * minute

    @Test
    fun asksAfterAFinaleWhenCalmAndDue() {
        assertTrue(shouldAskForReview(nowMillis = day, requestedAtMillis = null, lastNegativeMillis = null))
    }

    @Test
    fun neverWithinTenMinutesOfAWaitOrTheStore() {
        assertFalse(shouldAskForReview(nowMillis = day, requestedAtMillis = null, lastNegativeMillis = day - 9 * minute))
        assertTrue(shouldAskForReview(nowMillis = day, requestedAtMillis = null, lastNegativeMillis = day - 10 * minute))
    }

    @Test
    fun atMostOnceInNinetyDays() {
        assertFalse(shouldAskForReview(nowMillis = 100 * day, requestedAtMillis = 11 * day, lastNegativeMillis = null))
        assertTrue(shouldAskForReview(nowMillis = 101 * day, requestedAtMillis = 11 * day, lastNegativeMillis = null))
    }

    @Test
    fun policyRemembersTheRequestAndTheNegativeMoment() = runTest {
        var now = day
        val clock =
            object : Clock {
                override fun now(): Instant = Instant.fromEpochMilliseconds(now)
            }
        val settings = MemorySettings()
        var asked = 0
        val policy = ReviewPolicy(
            settings,
            clock,
            StoreReview {
                asked++
                true
            },
        )
        policy.negativeMoment()
        now += 5 * minute
        assertFalse(policy.seasonFinaleShown())
        now += 10 * minute
        assertTrue(policy.seasonFinaleShown())
        assertEquals(now, settings.value.reviewRequestedAt)
        now += day
        assertFalse(policy.seasonFinaleShown())
        assertEquals(1, asked)
    }

    private class MemorySettings : SettingsRepository {
        private val state = MutableStateFlow(AppSettings())
        val value: AppSettings get() = state.value
        override val settings: Flow<AppSettings> = state

        override suspend fun update(transform: (AppSettings) -> AppSettings): AppSettings = state.updateAndGet(transform)
    }
}
