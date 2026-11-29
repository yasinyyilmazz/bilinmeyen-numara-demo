package com.bilinmeyennumara.engine.play

import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.model.CharacterDef
import com.bilinmeyennumara.engine.model.ChoiceOption
import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.Condition
import com.bilinmeyennumara.engine.model.Effect
import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.Operator
import com.bilinmeyennumara.engine.model.Subject
import com.bilinmeyennumara.engine.save.StoryProgress
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * D3 kabul kriteri: bütün dal kombinasyonları. Bölüm:
 *
 * ```
 * ? İnanıyorum.  -> x [bayrak inandi] [guven +2]
 * ? İnanmıyorum. -> x [guven -1]
 * ? Polisi ara.  -> x [bayrak polis] (eger guven >= 6)
 * == x
 * @eger inandi ve guven >= 7 -> iyi
 * @eger !inandi veya guven <= 4 -> kotu
 * Selin: orta
 * @git son
 * == iyi
 * Selin: iyi
 * @bayrak gizli
 * @guven +5
 * @git son
 * == kotu
 * Selin: kötü
 * @bayrak -inandi
 * @git son
 * == son
 * Selin: son
 * @bolum_sonu
 * ```
 */
class BranchingTest {
    private val episode =
        CompiledEpisode(
            formatVersion = Engine.STORY_FORMAT_VERSION,
            storyId = "ornek",
            season = 1,
            episode = 1,
            title = "Dallar",
            characters = listOf(CharacterDef("Selin", owner = true)),
            nodes =
            listOf(
                Node.ChoiceGroup(
                    1,
                    "giris#1",
                    listOf(
                        ChoiceOption("İnanıyorum.", "x", listOf(Effect.SetFlag("inandi", true), Effect.TrustDelta(2))),
                        ChoiceOption("İnanmıyorum.", "x", listOf(Effect.TrustDelta(-1))),
                        ChoiceOption(
                            "Polisi ara.",
                            "x",
                            listOf(Effect.SetFlag("polis", true)),
                            Condition.Compare(Subject.TRUST, Operator.GE, 6),
                        ),
                    ),
                ),
                // 1: x
                Node.Branch(
                    5,
                    Condition.And(listOf(Condition.Flag("inandi"), Condition.Compare(Subject.TRUST, Operator.GE, 7))),
                    "iyi",
                ),
                Node.Branch(
                    6,
                    Condition.Or(listOf(Condition.Flag("inandi", negated = true), Condition.Compare(Subject.TRUST, Operator.LE, 4))),
                    "kotu",
                ),
                Node.Message(7, "Selin", "orta"),
                Node.Goto(8, "son"),
                // 5: iyi
                Node.Message(10, "Selin", "iyi"),
                Node.SetFlag(11, "gizli", true),
                Node.TrustChange(12, 5),
                Node.Goto(13, "son"),
                // 9: kotu
                Node.Message(15, "Selin", "kötü"),
                Node.SetFlag(16, "inandi", false),
                Node.Goto(17, "son"),
                // 12: son
                Node.Message(19, "Selin", "son"),
                Node.EndEpisode(20),
            ),
            labels = mapOf("giris" to 0, "x" to 1, "iyi" to 5, "kotu" to 9, "son" to 12),
        )
    private val waits = WaitTimer(WaitSettings(TimeZone.UTC))
    private val player = EpisodePlayer(episode, waits)

    private data class Outcome(val messages: List<String>, val progress: StoryProgress, val shownOptions: List<Int>)

    private fun play(startTrust: Int, answer: Int, startFlags: Set<String> = emptySet()): Outcome {
        var progress = player.begin(StoryProgress(trust = startTrust, flags = startFlags))
        val messages = mutableListOf<String>()
        var shown = emptyList<Int>()
        while (true) {
            val step = player.next(progress, 0)
            progress = step.progress
            when (val event = step.event) {
                is PlayEvent.ShowMessage -> messages += event.text

                is PlayEvent.AwaitChoice -> {
                    shown = event.options.map { it.index }
                    progress = player.choose(progress, answer, 0)
                }

                PlayEvent.EpisodeEnded -> return Outcome(messages, progress, shown)

                else -> Unit
            }
        }
    }

    @Test
    fun believingWithEnoughTrustLeadsToTheGoodBranch() {
        val o = play(startTrust = 5, answer = 0)
        assertEquals(listOf("iyi", "son"), o.messages)
        assertEquals(setOf("inandi", "gizli"), o.progress.flags)
        assertEquals(10, o.progress.trust) // 5 + 2 + 5 → 10'da kırpıldı
    }

    @Test
    fun believingWithLowTrustLeadsToTheMiddle() {
        val o = play(startTrust = 3, answer = 0)
        assertEquals(listOf("orta", "son"), o.messages)
        assertEquals(setOf("inandi"), o.progress.flags)
        assertEquals(5, o.progress.trust)
    }

    @Test
    fun notBelievingLeadsToTheBadBranch() {
        val o = play(startTrust = 5, answer = 1)
        assertEquals(listOf("kötü", "son"), o.messages)
        assertEquals(4, o.progress.trust)
        assertEquals(emptySet(), o.progress.flags)
    }

    @Test
    fun badBranchClearsAFlagSetEarlier() {
        val o = play(startTrust = 2, answer = 1, startFlags = setOf("inandi"))
        // inandi açık ama güven 1 ≤ 4 → kötü dal; kötü dal bayrağı kapatır.
        assertEquals(listOf("kötü", "son"), o.messages)
        assertEquals(emptySet(), o.progress.flags)
    }

    @Test
    fun conditionalOptionIsHiddenWithLowTrust() {
        assertEquals(listOf(0, 1), play(startTrust = 5, answer = 0).shownOptions)
        assertEquals(listOf(0, 1, 2), play(startTrust = 6, answer = 0).shownOptions)
    }

    @Test
    fun hiddenOptionCannotBeChosen() {
        var progress = player.begin(StoryProgress(trust = 5))
        progress = player.next(progress, 0).progress
        assertFailsWith<IllegalArgumentException> { player.choose(progress, 2, 0) }
    }

    @Test
    fun conditionalOptionWorksWhenVisible() {
        val o = play(startTrust = 6, answer = 2)
        assertEquals(listOf("kötü", "son"), o.messages) // polis açık, inandi kapalı → kötü
        assertEquals(setOf("polis"), o.progress.flags)
        assertEquals(6, o.progress.trust)
    }

    @Test
    fun everyAnswerReachesTheEndForEveryStartingTrust() {
        for (trust in 0..10) {
            for (answer in 0..2) {
                if (answer == 2 && trust < 6) continue
                val o = play(trust, answer)
                // Tam olarak bir dal mesajı ve ardından ortak son.
                assertEquals(2, o.messages.size, "güven $trust, seçenek $answer")
                assertEquals("son", o.messages.last(), "güven $trust, seçenek $answer")
            }
        }
    }
}
