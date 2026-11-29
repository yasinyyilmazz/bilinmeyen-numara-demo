package com.bilinmeyennumara.app.inbox

import com.bilinmeyennumara.app.dev.SampleTexts
import com.bilinmeyennumara.app.dev.sampleSave
import com.bilinmeyennumara.engine.model.Attachment
import com.bilinmeyennumara.engine.save.EndingRecord
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.HistoryEntry
import com.bilinmeyennumara.engine.save.PendingWait
import com.bilinmeyennumara.engine.save.Position
import com.bilinmeyennumara.engine.save.StoryProgress
import com.bilinmeyennumara.engine.save.WaitCause
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InboxModelTest {
    private val now = 1_800_000_000_000L
    private val ep = EpisodeRef(1, 1)
    private val started = StoryProgress(position = Position(1, 1, 4))

    @Test
    fun neverStartedStoryIsNewAndUnread() {
        val entry = inboxEntry("ayla1998", StoryProgress(), now)
        assertEquals(InboxStatus.New, entry.status)
        assertEquals(1, entry.unread)
        assertNull(entry.preview)
        assertNull(entry.lastActivityMillis)
    }

    @Test
    fun runningWaitShowsTheCountdown() {
        val waiting = started.copy(pendingWait = PendingWait(now + 47 * 60_000, "Selin yazacak", now - 13 * 60_000))
        val entry = inboxEntry("gece0312", waiting, now)
        assertEquals(InboxStatus.Waiting(47 * 60_000, 60 * 60_000, "Selin yazacak", WaitCause.SCRIPT), entry.status)
        assertEquals(0, entry.unread)
    }

    @Test
    fun finishedWaitMeansTheCharacterWrote() {
        val over = started.copy(pendingWait = PendingWait(now - 1, "Selin yazacak", now - 60_000))
        val entry = inboxEntry("gece0312", over, now)
        assertEquals(InboxStatus.Wrote, entry.status)
        assertEquals(1, entry.unread)
    }

    @Test
    fun batteryWaitKeepsItsCause() {
        val battery = started.copy(pendingWait = PendingWait(now + 1_000, "", now, cause = WaitCause.BATTERY))
        assertEquals(WaitCause.BATTERY, (inboxEntry("kayipsinyal", battery, now).status as InboxStatus.Waiting).cause)
    }

    @Test
    fun endsOfEpisodesAndSeasons() {
        val episodeDone = started.copy(completedEpisodes = setOf(ep))
        assertEquals(InboxStatus.EpisodeFinished, inboxEntry("x", episodeDone, now).status)
        val seasonDone = episodeDone.copy(endings = listOf(EndingRecord(1, "c", now)))
        assertEquals(InboxStatus.SeasonFinished(1, "c"), inboxEntry("x", seasonDone, now).status)
        assertEquals(InboxStatus.Ongoing, inboxEntry("x", started, now).status)
    }

    @Test
    fun previewShowsTheLastLine() {
        val history =
            listOf(
                HistoryEntry.Message(ep, now - 3, "Selin", "orada mısın?"),
                HistoryEntry.Choice(ep, now - 2, "giris#1", 0, "Buradayım."),
                HistoryEntry.Message(ep, now - 1, "Selin", "", Attachment.Photo("kapi")),
            )
        assertEquals(InboxPreview("Selin", "", AttachmentKind.PHOTO), inboxEntry("x", started.copy(history = history), now).preview)
        val byPlayer = inboxEntry("x", started.copy(history = history.take(2)), now)
        assertEquals(InboxPreview(null, "Buradayım.", null), byPlayer.preview)
        assertEquals(true, byPlayer.preview?.fromPlayer)
        assertEquals(now - 2, byPlayer.lastActivityMillis)
        val sentForPlayer = started.copy(history = listOf(HistoryEntry.Message(ep, now, "Sen", "benim")))
        assertEquals(InboxPreview(null, "benim", null), inboxEntry("x", sentForPlayer, now).preview)
    }

    @Test
    fun timeLabelIsTodayYesterdayOrDate() {
        val zone = TimeZone.of("Europe/Istanbul")
        fun at(day: Int, hour: Int, minute: Int) = LocalDateTime(2026, 11, day, hour, minute).toInstant(zone).toEpochMilliseconds()
        val now = at(12, 9, 0)
        assertEquals(InboxTime.Today(0, 5), inboxTime(at(12, 0, 5), now, zone))
        assertEquals("0:05", inboxTime(at(12, 0, 5), now, zone).toString())
        assertEquals("14:32", InboxTime.Today(14, 32).toString())
        assertEquals(InboxTime.Yesterday, inboxTime(at(11, 23, 59), now, zone))
        assertEquals(InboxTime.Earlier(10, 11), inboxTime(at(10, 23, 59), now, zone))
        assertEquals("10.11", InboxTime.Earlier(10, 11).toString())
    }

    @Test
    fun developerSampleShowsEveryKindOfRow() {
        val texts = SampleTexts("Selin", "Deniz", "a", "b", "c", "d", "Deniz 47 dakika sonra yazacak")
        val save = sampleSave(now, texts)
        assertEquals(InboxStatus.Wrote, inboxEntry("gece0312", save.progress("gece0312"), now).status)
        val kayip = inboxEntry("kayipsinyal", save.progress("kayipsinyal"), now)
        assertEquals(InboxStatus.Waiting(47 * 60_000, 60 * 60_000, "Deniz 47 dakika sonra yazacak", WaitCause.SCRIPT), kayip.status)
        assertEquals(AttachmentKind.VOICE, kayip.preview?.attachment)
        assertEquals(InboxStatus.New, inboxEntry("ayla1998", save.progress("ayla1998"), now).status)
    }
}
