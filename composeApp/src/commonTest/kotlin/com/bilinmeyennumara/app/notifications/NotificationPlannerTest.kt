package com.bilinmeyennumara.app.notifications

import com.bilinmeyennumara.engine.play.QuietHours
import com.bilinmeyennumara.engine.play.WaitSettings
import com.bilinmeyennumara.engine.save.PendingWait
import com.bilinmeyennumara.engine.save.PlayerSave
import com.bilinmeyennumara.engine.save.StoryProgress
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals

/** Bildirim planı (F1): sessiz saatler, gerçek saat modu, günde 4 sınırı, toplam sınır. */
class NotificationPlannerTest {
    private val zone = TimeZone.UTC
    private val settings = WaitSettings(zone, QuietHours(LocalTime(23, 0), LocalTime(9, 0)))

    private fun at(day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime(2026, 11, day, hour, minute).toInstant(zone).toEpochMilliseconds()

    private val now = at(11, 12)

    private fun waiting(until: Long, exactTime: Boolean = false) = StoryProgress(
        pendingWait = PendingWait(untilEpochMillis = until, notification = "", startedAtEpochMillis = now, exactTime = exactTime),
    )

    private fun text(id: String) = NotificationText(id, "Selin yazdı")

    private fun plan(save: PlayerSave, shownToday: Int = 0, enabled: Boolean = true, rules: NotificationRules = NotificationRules()) =
        planNotifications(save, now, save.stories.keys.associateWith(::text), NotificationContext(enabled, settings, shownToday, rules))

    private fun save(vararg stories: Pair<String, StoryProgress>) = stories.fold(PlayerSave.empty()) { s, (id, p) -> s.withProgress(id, p) }

    @Test
    fun waitEndingInDaytimeIsNotifiedOnTime() {
        val planned = plan(save("gece0312" to waiting(at(11, 12, 5))))
        assertEquals(listOf(PlannedNotification("gece0312", at(11, 12, 5), text("gece0312"))), planned)
    }

    @Test
    fun quietHoursShiftTheNotificationToTheMorning() {
        val planned = plan(save("gece0312" to waiting(at(11, 23, 30))))
        assertEquals(at(12, 9), planned.single().atEpochMillis)
    }

    @Test
    fun realTimeWaitIsNotShifted() {
        val planned = plan(save("gece0312" to waiting(at(12, 3, 12), exactTime = true)))
        assertEquals(at(12, 3, 12), planned.single().atEpochMillis)
    }

    @Test
    fun nothingWhenNotificationsAreOffOrTheWaitIsOver() {
        assertEquals(emptyList(), plan(save("gece0312" to waiting(at(11, 13))), enabled = false))
        assertEquals(emptyList(), plan(save("gece0312" to waiting(at(11, 11)))))
        assertEquals(emptyList(), plan(save("gece0312" to StoryProgress())))
    }

    @Test
    fun atMostFourPerDayCountingThoseAlreadyShown() {
        val five = (1..5).map { i -> "h$i" to waiting(at(11, 12 + i)) }.toTypedArray()
        assertEquals(listOf("h1", "h2", "h3", "h4"), plan(save(*five)).map { it.storyId })
        // Bugün 3 bildirim gösterildi: yalnız 1 yer kaldı.
        assertEquals(listOf("h1"), plan(save(*five), shownToday = 3).map { it.storyId })
    }

    @Test
    fun theDailyLimitIsPerDay() {
        val stories =
            (1..4).map { i -> "bugun$i" to waiting(at(11, 12 + i)) } + (1..2).map { i -> "yarin$i" to waiting(at(12, 10 + i)) }
        val planned = plan(save(*stories.toTypedArray()), shownToday = 4)
        assertEquals(listOf("yarin1", "yarin2"), planned.map { it.storyId })
    }

    @Test
    fun totalIsCapped() {
        val many = (1..10).map { i -> "h$i" to waiting(at(11 + i, 12)) }.toTypedArray()
        assertEquals(3, plan(save(*many), rules = NotificationRules(maxScheduled = 3)).size)
    }
}
