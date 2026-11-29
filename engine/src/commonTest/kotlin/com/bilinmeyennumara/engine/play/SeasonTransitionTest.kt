package com.bilinmeyennumara.engine.play

import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.model.CharacterDef
import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.Condition
import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.Operator
import com.bilinmeyennumara.engine.model.Subject
import com.bilinmeyennumara.engine.save.EndingRecord
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.Position
import com.bilinmeyennumara.engine.save.StoryProgress
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * D5 kabul kriteri: her son için doğru açılış seçiliyor.
 *
 * 1. sezon finali (s1b3):
 * ```
 * @eger kutuyu_acti ve polis -> gizli
 * @eger guven >= 7 -> iyi
 * Selin: kötü
 * @son b
 * == iyi
 * Selin: iyi
 * @son a
 * == gizli
 * Selin: ???
 * @son c
 * ```
 * 2. sezon açılışı (s2b1): a ve c'nin kendi açılışı var, b (ve kaydı olmayan) varsayılan açılışa düşer;
 * üçü de bölümün sonunda tek yolda birleşir.
 * ```
 * @eger onceki_son == a -> acilis_a
 * @eger onceki_son == c -> acilis_c
 * Kerem: Bu telefon artık bende.
 * @git ortak
 * == acilis_a
 * Selin: Yine ben.
 * @git ortak
 * == acilis_c
 * Kerem: Kutuyu sen açtın.
 * @git ortak
 * == ortak
 * Selin: Bitmedi.
 * @bolum_sonu
 * ```
 */
class SeasonTransitionTest {
    private fun episode(season: Int, number: Int, nodes: List<Node>, labels: Map<String, Int>) = CompiledEpisode(
        formatVersion = Engine.STORY_FORMAT_VERSION,
        storyId = "ornek",
        season = season,
        episode = number,
        title = "s${season}b$number",
        characters = listOf(CharacterDef("Selin", owner = true), CharacterDef("Kerem")),
        nodes = nodes,
        labels = labels,
    )

    private val finale =
        episode(
            1,
            3,
            listOf(
                Node.Branch(1, Condition.And(listOf(Condition.Flag("kutuyu_acti"), Condition.Flag("polis"))), "gizli"),
                Node.Branch(2, Condition.Compare(Subject.TRUST, Operator.GE, 7), "iyi"),
                Node.Message(3, "Selin", "kötü"),
                Node.EndSeason(4, "b"),
                // 4: iyi
                Node.Message(6, "Selin", "iyi"),
                Node.EndSeason(7, "a"),
                // 6: gizli
                Node.Message(9, "Selin", "???"),
                Node.EndSeason(10, "c"),
            ),
            mapOf("giris" to 0, "iyi" to 4, "gizli" to 6),
        )

    private val opener =
        episode(
            2,
            1,
            listOf(
                Node.Branch(1, Condition.PreviousEnding("a"), "acilis_a"),
                Node.Branch(2, Condition.PreviousEnding("c"), "acilis_c"),
                Node.Message(3, "Kerem", "Bu telefon artık bende."),
                Node.Goto(4, "ortak"),
                // 4: acilis_a
                Node.Message(6, "Selin", "Yine ben."),
                Node.Goto(7, "ortak"),
                // 6: acilis_c
                Node.Message(9, "Kerem", "Kutuyu sen açtın."),
                Node.Goto(10, "ortak"),
                // 8: ortak
                Node.Message(12, "Selin", "Bitmedi."),
                Node.EndEpisode(13),
            ),
            mapOf("giris" to 0, "acilis_a" to 4, "acilis_c" to 6, "ortak" to 8),
        )

    private val waits = WaitTimer(WaitSettings(TimeZone.UTC))
    private val episodes = listOf(finale, opener).associateBy { EpisodeRef(it.season, it.episode) }

    /** Bölümü sonuna kadar oynatır; gösterilen mesajları ve son olayı döner. */
    private fun play(episode: CompiledEpisode, start: StoryProgress, now: Long): Triple<List<String>, PlayEvent, StoryProgress> {
        val player = EpisodePlayer(episode, waits)
        var progress = player.begin(start)
        val messages = mutableListOf<String>()
        while (true) {
            val step = player.next(progress, now)
            progress = step.progress
            when (val event = step.event) {
                is PlayEvent.ShowMessage -> messages += event.text
                PlayEvent.EpisodeEnded, is PlayEvent.SeasonEnded -> return Triple(messages, event, progress)
                else -> error("Beklenmeyen olay: $event")
            }
        }
    }

    /** Finalden sonra sıradaki bölümü bulup oynatır: alınan son ve yeni sezonun ilk mesajları. */
    private fun finishSeasonThenOpen(trust: Int, flags: Set<String>): Pair<String, List<String>> {
        val atFinale = StoryProgress(position = Position(1, 3, 0), trust = trust, flags = flags)
        val (_, end, afterFinale) = play(finale, atFinale, now = 5_000)
        val next = afterFinale.nextEpisode()
        assertEquals(EpisodeRef(2, 1), next)
        val (openingMessages, openingEnd, _) = play(episodes.getValue(next), afterFinale, now = 9_000)
        assertEquals(PlayEvent.EpisodeEnded, openingEnd)
        return (end as PlayEvent.SeasonEnded).endingId to openingMessages
    }

    @Test
    fun everyEndingOpensTheNextSeasonWithItsOwnOpening() {
        assertEquals("a" to listOf("Yine ben.", "Bitmedi."), finishSeasonThenOpen(trust = 8, flags = emptySet()))
        assertEquals("b" to listOf("Bu telefon artık bende.", "Bitmedi."), finishSeasonThenOpen(trust = 5, flags = setOf("polis")))
        assertEquals(
            "c" to listOf("Kutuyu sen açtın.", "Bitmedi."),
            finishSeasonThenOpen(trust = 8, flags = setOf("kutuyu_acti", "polis")),
        )
    }

    @Test
    fun endingIsRecordedOnceAndTheFinaleIsComplete() {
        val (messages, end, progress) = play(finale, StoryProgress(position = Position(1, 3, 0), trust = 9), now = 5_000)
        assertEquals(listOf("iyi"), messages)
        assertEquals(PlayEvent.SeasonEnded("a"), end)
        assertEquals(listOf(EndingRecord(1, "a", 5_000)), progress.endings)
        assertEquals(setOf(EpisodeRef(1, 3)), progress.completedEpisodes)
        assertEquals("a", progress.endingOf(1))
        // Uygulama son kartında kapanıp açılırsa son ikinci kez yazılmaz.
        val again = EpisodePlayer(finale, waits).next(progress, 6_000)
        assertEquals(PlayEvent.SeasonEnded("a"), again.event)
        assertEquals(progress, again.progress)
    }

    @Test
    fun replayedFinaleWithAnotherEndingDecidesTheOpening() {
        val first = play(finale, StoryProgress(position = Position(1, 3, 0), trust = 9), now = 5_000).third
        val replay = play(finale, first.copy(trust = 3), now = 7_000).third
        assertEquals(listOf(EndingRecord(1, "a", 5_000), EndingRecord(1, "b", 7_000)), replay.endings)
        assertEquals(listOf("Bu telefon artık bende.", "Bitmedi."), play(opener, replay, now = 9_000).first)
    }

    @Test
    fun openingWithoutARecordedEndingFallsBackToTheDefault() {
        val (messages, _, _) = play(opener, StoryProgress(), now = 9_000)
        assertEquals(listOf("Bu telefon artık bende.", "Bitmedi."), messages)
    }

    @Test
    fun nextEpisodeFollowsTheSeason() {
        assertEquals(EpisodeRef(1, 1), StoryProgress().nextEpisode())
        val inEpisodeTwo = StoryProgress(position = Position(1, 2, 14))
        assertEquals(EpisodeRef(1, 2), inEpisodeTwo.nextEpisode())
        assertEquals(EpisodeRef(1, 3), inEpisodeTwo.copy(completedEpisodes = setOf(EpisodeRef(1, 2))).nextEpisode())
        val finished =
            StoryProgress(
                position = Position(1, 3, 3),
                completedEpisodes = setOf(EpisodeRef(1, 3)),
                endings = listOf(EndingRecord(1, "b", 0)),
            )
        assertEquals(EpisodeRef(2, 1), finished.nextEpisode())
    }
}
