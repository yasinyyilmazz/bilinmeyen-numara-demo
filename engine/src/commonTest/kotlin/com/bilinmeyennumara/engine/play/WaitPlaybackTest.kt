package com.bilinmeyennumara.engine.play

import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.model.CharacterDef
import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.WaitDuration
import com.bilinmeyennumara.engine.save.PlayerSave
import com.bilinmeyennumara.engine.save.SaveCodec
import com.bilinmeyennumara.engine.save.SkipMethod
import com.bilinmeyennumara.engine.save.StoryProgress
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** Oynatıcı içinde `@bekle`: saat ileri alınınca akış devam ediyor, kayıttan dönünce bekleme yeniden başlamıyor. */
class WaitPlaybackTest {
    private val episode =
        CompiledEpisode(
            formatVersion = Engine.STORY_FORMAT_VERSION,
            storyId = "ornek",
            season = 1,
            episode = 1,
            title = "Bekleme",
            characters = listOf(CharacterDef("Selin", owner = true)),
            nodes =
            listOf(
                Node.Message(1, "Selin", "birazdan yazarım"),
                Node.Wait(2, WaitDuration.Relative(5 * 60), "Selin yazdı"),
                Node.Message(3, "Selin", "döndüm"),
                Node.EndEpisode(4),
            ),
            labels = mapOf("giris" to 0),
        )
    private val waits = WaitTimer(WaitSettings(TimeZone.UTC))
    private val player = EpisodePlayer(episode, waits)
    private val start = 1_800_000_000_000L
    private val fiveMinutes = 5 * 60 * 1_000L

    /** İlk mesajı gösterip beklemeye gelir. */
    private fun reachWait(): Step {
        val afterMessage = player.next(player.begin(StoryProgress()), start).progress
        return player.next(afterMessage, start)
    }

    @Test
    fun reachingAWaitStartsItAndStopsTheFlow() {
        val step = reachWait()
        assertEquals(PlayEvent.Waiting(start + fiveMinutes, fiveMinutes, "Selin yazdı"), step.event)
        assertEquals(1, step.progress.position!!.nodeIndex)
        assertEquals(start + fiveMinutes, step.progress.pendingWait!!.untilEpochMillis)
    }

    @Test
    fun askingAgainBeforeTheEndKeepsTheSameEndTime() {
        val first = reachWait()
        val again = player.next(first.progress, start + 60_000)
        assertEquals(PlayEvent.Waiting(start + fiveMinutes, fiveMinutes - 60_000, "Selin yazdı"), again.event)
        assertEquals(first.progress, again.progress)
    }

    @Test
    fun clockMovedPastTheEndContinuesTheStory() {
        val waiting = reachWait().progress
        val step = player.next(waiting, start + fiveMinutes)
        assertEquals("döndüm", (step.event as PlayEvent.ShowMessage).text)
        assertNull(step.progress.pendingWait)
        assertEquals(PlayEvent.EpisodeEnded, player.next(step.progress, start + fiveMinutes).event)
    }

    @Test
    fun waitSurvivesClosingTheAppAndEndsWhileItIsClosed() {
        val waiting = reachWait().progress
        val codec = SaveCodec()
        val restored = codec.decode(codec.encode(PlayerSave.empty().withProgress("ornek", waiting))).progress("ornek")
        // Uygulama 1 dakika sonra açılırsa bekleme kaldığı yerden sürer, baştan başlamaz.
        assertEquals(
            PlayEvent.Waiting(start + fiveMinutes, fiveMinutes - 60_000, "Selin yazdı"),
            player.next(restored, start + 60_000).event,
        )
        // Ertesi gün açılırsa bekleme çoktan bitmiştir.
        val nextDay = player.next(restored, start + 24 * 3_600_000L)
        assertEquals("döndüm", (nextDay.event as PlayEvent.ShowMessage).text)
    }

    @Test
    fun skippedWaitContinuesImmediately() {
        val waiting = reachWait().progress
        val skipped = waits.skip(waiting, SkipMethod.FREE, start + 1_000)
        val step = player.next(skipped, start + 1_000)
        assertIs<PlayEvent.ShowMessage>(step.event)
        assertNull(step.progress.pendingWait)
    }
}
