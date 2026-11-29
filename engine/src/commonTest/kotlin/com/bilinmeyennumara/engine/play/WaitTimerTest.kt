package com.bilinmeyennumara.engine.play

import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.WaitDuration
import com.bilinmeyennumara.engine.save.PendingWait
import com.bilinmeyennumara.engine.save.SkipMethod
import com.bilinmeyennumara.engine.save.StoryProgress
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class WaitTimerTest {
    private val istanbul = TimeZone.of("Europe/Istanbul")
    private val timer = WaitTimer(WaitSettings(istanbul))
    private val realTime = WaitTimer(WaitSettings(istanbul, realTimeMode = true))

    /** İstanbul saatiyle 12 Kasım 2026'daki (ya da [day]'deki) bir an. */
    private fun at(hour: Int, minute: Int = 0, day: Int = 12, second: Int = 0): Long =
        LocalDateTime(2026, 11, day, hour, minute, second).toInstant(istanbul).toEpochMilliseconds()

    private fun relative(seconds: Int) = Node.Wait(1, WaitDuration.Relative(seconds), "Selin yazacak")

    private fun clock(hour: Int, minute: Int) = Node.Wait(1, WaitDuration.ClockTime(hour, minute), "Ayla yazdı")

    private val min = 1.minutes.inWholeMilliseconds

    @Test
    fun relativeWaitEndsAtAnAbsoluteMoment() {
        val wait = timer.start(relative(300), at(14, 0))
        assertEquals(PendingWait(at(14, 5), "Selin yazacak", at(14, 0)), wait)
        assertFalse(timer.isOver(wait, at(14, 5) - 1))
        assertTrue(timer.isOver(wait, at(14, 5)))
    }

    @Test
    fun clockMovedForwardFinishesTheWait() {
        val wait = timer.start(relative(2 * 3600), at(14, 0))
        assertEquals(1.hours.inWholeMilliseconds, timer.remainingMillis(wait, at(15, 0)))
        assertTrue(timer.isOver(wait, at(16, 0)))
        assertTrue(timer.isOver(wait, at(9, 0, day = 15)))
        assertEquals(0, timer.remainingMillis(wait, at(9, 0, day = 15)))
    }

    @Test
    fun clockMovedBackNeverShowsMoreThanTheWholeWait() {
        val wait = timer.start(relative(300), at(14, 0))
        assertEquals(5 * min, timer.remainingMillis(wait, at(13, 0)))
        assertFalse(timer.isOver(wait, at(13, 0)))
    }

    @Test
    fun clockTimeWaitIsCappedAtFourHoursWithoutRealTimeMode() {
        assertEquals(at(14, 0), timer.start(clock(21, 0), at(10, 0)).untilEpochMillis)
        assertEquals(at(21, 0), timer.start(clock(21, 0), at(19, 0)).untilEpochMillis)
        // 22.00'de "21.00'e kadar" yarın 21.00 demek; 4 saatle sınırlanır → gece yarısını aşar.
        assertEquals(at(2, 0, day = 13), timer.start(clock(21, 0), at(22, 0)).untilEpochMillis)
        assertFalse(timer.start(clock(21, 0), at(10, 0)).exactTime)
    }

    @Test
    fun realTimeModeWaitsForTheRealClockTime() {
        val wait = realTime.start(clock(3, 12), at(22, 0))
        assertEquals(at(3, 12, day = 13), wait.untilEpochMillis)
        assertTrue(wait.exactTime)
        assertEquals(at(3, 12), realTime.start(clock(3, 12), at(0, 30)).untilEpochMillis)
        // Tam o dakikadaysa bir sonraki gün.
        assertEquals(at(3, 12, day = 13), realTime.start(clock(3, 12), at(3, 12)).untilEpochMillis)
        assertEquals(at(3, 12), realTime.start(clock(3, 12), at(3, 11, second = 59)).untilEpochMillis)
    }

    @Test
    fun clockTimeDependsOnTheTimeZone() {
        val utc = WaitTimer(WaitSettings(TimeZone.UTC, realTimeMode = true))
        // İstanbul 10.00 = UTC 07.00; "21.00" İstanbul'da 11 saat, UTC'de 14 saat sonra.
        assertEquals(at(21, 0), realTime.start(clock(21, 0), at(10, 0)).untilEpochMillis)
        assertEquals(at(0, 0, day = 13), utc.start(clock(21, 0), at(10, 0)).untilEpochMillis)
    }

    @Test
    fun notificationIsMovedOutOfQuietHours() {
        fun notify(until: Long) = timer.notificationAt(PendingWait(until, "x", until - min))
        assertEquals(at(22, 59), notify(at(22, 59)))
        assertEquals(at(9, 0, day = 13), notify(at(23, 0)))
        assertEquals(at(9, 0, day = 13), notify(at(23, 59, second = 59)))
        assertEquals(at(9, 0), notify(at(0, 0)))
        assertEquals(at(9, 0), notify(at(2, 30)))
        assertEquals(at(9, 0), notify(at(8, 59, second = 59)))
        assertEquals(at(9, 0), notify(at(9, 0)))
        assertEquals(at(9, 1), notify(at(9, 1)))
    }

    @Test
    fun quietHoursDoNotExtendTheWaitItself() {
        val wait = timer.start(relative(10 * 60), at(23, 30))
        assertEquals(at(23, 40), wait.untilEpochMillis)
        assertTrue(timer.isOver(wait, at(23, 40)))
        assertEquals(at(9, 0, day = 13), timer.notificationAt(wait))
    }

    @Test
    fun realTimeNotificationIsNotMovedButOtherWaitsAre() {
        val exact = realTime.start(clock(3, 12), at(22, 0))
        assertEquals(at(3, 12, day = 13), realTime.notificationAt(exact))
        val normal = realTime.start(relative(3600), at(2, 0))
        assertEquals(at(9, 0), realTime.notificationAt(normal))
    }

    @Test
    fun quietHoursCanBeTurnedOffOrSetDuringTheDay() {
        val off = WaitTimer(WaitSettings(istanbul, quietHours = null))
        assertEquals(at(2, 0), off.notificationAt(PendingWait(at(2, 0), "x", at(1, 0))))
        val afternoon = WaitTimer(WaitSettings(istanbul, QuietHours(LocalTime(13, 0), LocalTime(14, 0))))
        assertEquals(at(14, 0), afternoon.notificationAt(PendingWait(at(13, 30), "x", at(13, 0))))
        assertEquals(at(2, 0), afternoon.notificationAt(PendingWait(at(2, 0), "x", at(1, 0))))
        assertFailsWith<IllegalArgumentException> { QuietHours(LocalTime(9, 0), LocalTime(9, 0)) }
    }

    @Test
    fun skippingEndsTheWaitNowAndRecordsHow() {
        val waiting = StoryProgress(pendingWait = timer.start(relative(3600), at(14, 0)))
        val skipped = assertNotNull(timer.skip(waiting, SkipMethod.KEY, at(14, 10)).pendingWait)
        assertEquals(at(14, 10), skipped.untilEpochMillis)
        assertEquals(SkipMethod.KEY, skipped.skippedBy)
        assertTrue(timer.isOver(skipped, at(14, 10)))
    }

    @Test
    fun anAdShortensTheWaitByThirtyMinutes() {
        val thirty = 30 * min
        val waiting = StoryProgress(pendingWait = timer.start(relative(2 * 3600), at(14, 0)))
        val once = timer.shorten(waiting, thirty, SkipMethod.AD, at(14, 0))
        val shortened = assertNotNull(once.pendingWait)
        assertEquals(at(15, 30), shortened.untilEpochMillis)
        assertEquals(SkipMethod.AD, shortened.skippedBy)
        // 15.10'da 20 dakika kalmıştır; reklam beklemeyi bitirir.
        val done = timer.shorten(once, thirty, SkipMethod.AD, at(15, 10))
        assertEquals(at(15, 10), done.pendingWait!!.untilEpochMillis)
    }

    @Test
    fun skippingNeedsARunningWait() {
        val waiting = StoryProgress(pendingWait = timer.start(relative(60), at(14, 0)))
        assertFailsWith<IllegalStateException> { timer.skip(StoryProgress(), SkipMethod.FREE, at(14, 0)) }
        assertFailsWith<IllegalStateException> { timer.skip(waiting, SkipMethod.FREE, at(14, 1)) }
        assertFailsWith<IllegalStateException> { timer.shorten(waiting, min, SkipMethod.AD, at(15, 0)) }
        assertFailsWith<IllegalArgumentException> { timer.shorten(waiting, 0, SkipMethod.AD, at(14, 0)) }
    }
}
