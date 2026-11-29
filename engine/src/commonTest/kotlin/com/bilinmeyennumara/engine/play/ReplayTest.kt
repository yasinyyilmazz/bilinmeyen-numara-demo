package com.bilinmeyennumara.engine.play

import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.model.CharacterDef
import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.Condition
import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.HistoryEntry
import com.bilinmeyennumara.engine.save.Position
import com.bilinmeyennumara.engine.save.StoryProgress
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/**
 * H5: bitmiş bölümü yeniden oynama. Durum bölümün başına döner; sohbet geçmişi ve son koleksiyonu korunur.
 * Final: bayrak varsa gizli son (c), yoksa bayrağı açar ve a sonunu verir. İlk oyunda a, yeniden oynayınca da a (bayrak
 * başa dönmüştür); bayrak bölüm başında açıksa c.
 */
class ReplayTest {
    private val finale =
        CompiledEpisode(
            formatVersion = Engine.STORY_FORMAT_VERSION,
            storyId = "ornek",
            season = 1,
            episode = 2,
            title = "final",
            characters = listOf(CharacterDef("Selin", owner = true)),
            nodes =
            listOf(
                Node.Branch(1, Condition.Flag("kutu"), "gizli"),
                Node.SetFlag(2, "kutu", true),
                Node.TrustChange(3, 2),
                Node.Message(4, "Selin", "açtın"),
                Node.EndSeason(5, "a"),
                // 5: gizli
                Node.Message(7, "Selin", "???"),
                Node.EndSeason(8, "c"),
            ),
            labels = mapOf("giris" to 0, "gizli" to 5),
        )
    private val player = EpisodePlayer(finale, WaitTimer(WaitSettings(TimeZone.UTC)))

    private fun playToEnd(start: StoryProgress): StoryProgress {
        var progress = start
        while (true) {
            val step = player.next(progress, 1_000)
            progress = step.progress
            if (step.event is PlayEvent.SeasonEnded) return progress
        }
    }

    @Test
    fun finishedEpisodeReplaysFromItsStart() {
        val first = playToEnd(player.begin(StoryProgress(position = Position(1, 1, 3), trust = 5)))
        assertEquals(EpisodeRef(1, 2), first.replayable())
        assertEquals(setOf("kutu"), first.flags)
        assertEquals(7, first.trust)

        val replay = first.replayed()
        assertEquals(Position(1, 2, 0), replay.position)
        assertEquals(emptySet(), replay.flags)
        assertEquals(5, replay.trust)
        assertNull(replay.replayable())
        // Geçmiş ve son koleksiyonu korunur; yeni oyunun mesajları eklenir.
        val again = playToEnd(replay)
        assertEquals(listOf("açtın", "açtın"), again.history.map { (it as HistoryEntry.Message).text })
        // Aynı son ikinci kez yazılmaz (karar kaydı); başka son alınsaydı eklenirdi.
        assertEquals(listOf("a"), again.endings.map { it.endingId })
        assertEquals(setOf(EpisodeRef(1, 2)), again.completedEpisodes)
    }

    @Test
    fun unfinishedEpisodeCannotBeReplayed() {
        val started = player.begin(StoryProgress())
        assertNull(started.replayable())
        assertFailsWith<IllegalArgumentException> { started.replayed() }
    }

    /** Sonraki bölüme geçildiyse önceki bölüm yeniden oynanmaz (sonraki bölümün durumu onun üstüne kuruldu). */
    @Test
    fun olderEpisodesAreNotReplayable() {
        val finished = playToEnd(player.begin(StoryProgress()))
        val moved = finished.copy(position = Position(2, 1, 0))
        assertNull(moved.replayable())
    }
}
