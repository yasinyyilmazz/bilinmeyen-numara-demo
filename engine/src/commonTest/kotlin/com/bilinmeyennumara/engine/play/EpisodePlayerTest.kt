package com.bilinmeyennumara.engine.play

import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.model.Attachment
import com.bilinmeyennumara.engine.model.CharacterDef
import com.bilinmeyennumara.engine.model.ChoiceOption
import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.Condition
import com.bilinmeyennumara.engine.model.Effect
import com.bilinmeyennumara.engine.model.EffectKind
import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.Operator
import com.bilinmeyennumara.engine.model.Subject
import com.bilinmeyennumara.engine.model.Timeout
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.HistoryEntry
import com.bilinmeyennumara.engine.save.PlayerSave
import com.bilinmeyennumara.engine.save.Position
import com.bilinmeyennumara.engine.save.SaveCodec
import com.bilinmeyennumara.engine.save.StoryProgress
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class EpisodePlayerTest {
    private val episode =
        CompiledEpisode(
            formatVersion = Engine.STORY_FORMAT_VERSION,
            storyId = "ornek",
            season = 1,
            episode = 2,
            title = "Oynatıcı testi",
            characters = listOf(CharacterDef("Selin", owner = true)),
            nodes =
            listOf(
                Node.Scene(1, "koridor", musicId = "gerilim"),
                Node.Message(2, "Selin", "orada mısın"),
                Node.Message(3, "Selin", "bak", Attachment.Photo("kapi")),
                Node.ChoiceGroup(
                    4,
                    "giris#1",
                    listOf(ChoiceOption("Kimsin?", "kimsin"), ChoiceOption("Yazma bana.", "sessiz")),
                    Timeout(3600, "sessiz"),
                ),
                // 4: kimsin
                Node.Message(7, "Sen", "benim"),
                Node.Message(8, "Selin", "dinle", Attachment.Voice("v")),
                Node.Goto(9, "son"),
                // 7: sessiz
                Node.PhoneMoment(11, "oda"),
                Node.VisualEffect(12, EffectKind.LIGHT_OFF),
                Node.Sound(13, "kapi_gicirti"),
                Node.Pause(14, 3),
                Node.Music(15, null),
                Node.Goto(16, "son"),
                // 13: son
                Node.Message(18, "Selin", "yarın konuşuruz"),
                Node.EndEpisode(19),
            ),
            labels = mapOf("giris" to 0, "kimsin" to 4, "sessiz" to 7, "son" to 13),
        )
    private val waits = WaitTimer(WaitSettings(TimeZone.UTC))
    private val player = EpisodePlayer(episode, waits)
    private val ref = EpisodeRef(1, 2)

    /** Bölümü baştan sona oynatır; seçimlerde [answers] sırayla verilir. Olayları ve son ilerlemeyi döner. */
    private fun playThrough(answers: List<Int>, start: StoryProgress = StoryProgress()): Pair<List<PlayEvent>, StoryProgress> {
        var progress = player.begin(start)
        val events = mutableListOf<PlayEvent>()
        val remaining = ArrayDeque(answers)
        var now = 1_000L
        while (true) {
            val step = player.next(progress, now++)
            events += step.event
            progress = step.progress
            when (step.event) {
                is PlayEvent.AwaitChoice -> progress = player.choose(progress, remaining.removeFirst(), now++)
                PlayEvent.EpisodeEnded -> return events to progress
                else -> Unit
            }
        }
    }

    /** Seçim [shownAt]'te gösterildiyse `@gecikme 1sa` son anı [shownAt] + 1 saattir. */
    private fun choice(shownAt: Long) = PlayEvent.AwaitChoice(
        "giris#1",
        listOf(VisibleOption(0, "Kimsin?"), VisibleOption(1, "Yazma bana.")),
        deadlineEpochMillis = shownAt + 3_600_000,
    )

    @Test
    fun firstPathPlaysInScriptOrder() {
        val (events, _) = playThrough(listOf(0))
        assertEquals(
            listOf(
                PlayEvent.SceneChanged("koridor", "gerilim", null),
                PlayEvent.ShowMessage("Selin", "orada mısın", null, 940, fromPlayer = false),
                PlayEvent.ShowMessage("Selin", "bak", Attachment.Photo("kapi"), 2_200, fromPlayer = false),
                choice(shownAt = 1_003),
                PlayEvent.ShowMessage("Sen", "benim", null, 0, fromPlayer = true),
                PlayEvent.ShowMessage("Selin", "dinle", Attachment.Voice("v"), 2_500, fromPlayer = false),
                PlayEvent.ShowMessage("Selin", "yarın konuşuruz", null, 1_100, fromPlayer = false),
                PlayEvent.EpisodeEnded,
            ),
            events,
        )
    }

    @Test
    fun secondPathPlaysPresentationEvents() {
        val (events, _) = playThrough(listOf(1))
        assertEquals(
            listOf(
                PlayEvent.PhoneMomentStarted("oda"),
                PlayEvent.ShowEffect(EffectKind.LIGHT_OFF),
                PlayEvent.PlaySound("kapi_gicirti"),
                PlayEvent.Pause(3_000),
                PlayEvent.MusicChanged(null),
                PlayEvent.ShowMessage("Selin", "yarın konuşuruz", null, 1_100, fromPlayer = false),
                PlayEvent.EpisodeEnded,
            ),
            events.drop(4),
        )
    }

    @Test
    fun choiceWaitsUntilChosen() {
        var progress = player.begin(StoryProgress())
        repeat(3) { progress = player.next(progress, 0).progress }
        val first = player.next(progress, 0)
        // Bir dakika sonra sorulsa da aynı seçim, aynı son anla gelir.
        val again = player.next(first.progress, 60_000)
        assertEquals(choice(0), first.event)
        assertEquals(choice(0), again.event)
        assertEquals(first.progress, again.progress)
    }

    @Test
    fun unansweredTimedChoiceGoesToTheDelayLabel() {
        var progress = player.begin(StoryProgress())
        repeat(3) { progress = player.next(progress, 0).progress }
        val waiting = player.next(progress, 0).progress
        assertEquals(3_600_000, waiting.choiceDeadlineEpochMillis)
        assertEquals(choice(0), player.next(waiting, 3_599_999).event)
        // Süre doldu: karakter cevapsızlığa tepki verir ("sessiz" etiketi), seçim kaydedilmez.
        val timedOut = player.next(waiting, 3_600_000)
        assertEquals(PlayEvent.PhoneMomentStarted("oda"), timedOut.event)
        assertEquals(null, timedOut.progress.choiceDeadlineEpochMillis)
        assertEquals(emptyMap(), timedOut.progress.choices)
    }

    @Test
    fun answeringATimedChoiceClearsTheDeadline() {
        var progress = player.begin(StoryProgress())
        repeat(4) { progress = player.next(progress, 0).progress }
        val chosen = player.choose(progress, 0, 10)
        assertEquals(null, chosen.choiceDeadlineEpochMillis)
        assertEquals(PlayEvent.ShowMessage("Sen", "benim", null, 0, fromPlayer = true), player.next(chosen, 4_000_000).event)
    }

    @Test
    fun historyChoicesAndCompletionAreRecorded() {
        val (_, progress) = playThrough(listOf(0))
        val texts = progress.history.map { if (it is HistoryEntry.Message) it.text else (it as HistoryEntry.Choice).text }
        assertEquals(listOf("orada mısın", "bak", "Kimsin?", "benim", "dinle", "yarın konuşuruz"), texts)
        assertEquals(mapOf("s1b2:giris#1" to 0), progress.choices)
        assertEquals(setOf(ref), progress.completedEpisodes)
        assertTrue(progress.history.all { it.episode == ref })
    }

    @Test
    fun endedEpisodeStaysEnded() {
        val (_, progress) = playThrough(listOf(1))
        assertEquals(PlayEvent.EpisodeEnded, player.next(progress, 0).event)
    }

    @Test
    fun resumingFromASaveContinuesExactlyWhereItStopped() {
        val uninterrupted = playThrough(listOf(0)).first
        // Seçim ekranına kadar oyna, kaydet, "uygulamayı kapat", kayıttan aç, devam et.
        var progress = player.begin(StoryProgress())
        val before = mutableListOf<PlayEvent>()
        var now = 1_000L
        while (true) {
            val step = player.next(progress, now++)
            before += step.event
            progress = step.progress
            if (step.event is PlayEvent.AwaitChoice) break
        }
        val codec = SaveCodec()
        val restored = codec.decode(codec.encode(PlayerSave.empty().withProgress("ornek", progress))).progress("ornek")
        val (after, _) = playThroughFrom(restored, listOf(0))
        // Kayıttan dönünce seçim aynı son anla geri gelir.
        assertEquals(choice(shownAt = 1_003), after.first())
        assertEquals(uninterrupted, before + after.drop(1))
    }

    private fun playThroughFrom(start: StoryProgress, answers: List<Int>): Pair<List<PlayEvent>, StoryProgress> {
        var progress = start
        val events = mutableListOf<PlayEvent>()
        val remaining = ArrayDeque(answers)
        while (true) {
            val step = player.next(progress, 0)
            events += step.event
            progress = step.progress
            when (step.event) {
                is PlayEvent.AwaitChoice -> progress = player.choose(progress, remaining.removeFirst(), 0)
                PlayEvent.EpisodeEnded -> return events to progress
                else -> Unit
            }
        }
    }

    @Test
    fun misuseFailsLoudly() {
        assertFailsWith<IllegalStateException> { player.next(StoryProgress(), 0) }
        assertFailsWith<IllegalStateException> { player.next(StoryProgress(position = Position(1, 1, 0)), 0) }
        val started = player.begin(StoryProgress())
        assertFailsWith<IllegalStateException> { player.choose(started, 0, 0) }
        var atChoice = started
        repeat(3) { atChoice = player.next(atChoice, 0).progress }
        assertFailsWith<IllegalArgumentException> { player.choose(atChoice, 5, 0) }
    }

    @Test
    fun endlessGotoLoopIsDetected() {
        val loop = episode.copy(nodes = listOf(Node.Goto(1, "a")), labels = mapOf("giris" to 0, "a" to 0))
        val e =
            assertFailsWith<IllegalStateException> { EpisodePlayer(loop, waits).next(EpisodePlayer(loop, waits).begin(StoryProgress()), 0) }
        assertTrue(e.message!!.contains("Sonsuz döngü"))
    }

    @Test
    fun episodeRunningOffTheEndIsAnError() {
        val open = episode.copy(nodes = listOf(Node.Scene(1, "a")), labels = mapOf("giris" to 0))
        val p = EpisodePlayer(open, waits)
        val afterScene = p.next(p.begin(StoryProgress()), 0).progress
        assertFailsWith<IllegalStateException> { p.next(afterScene, 0) }
    }

    /** "Selin bunu hatırlayacak" (E8): güveni ya da bayrağı değiştiren seçenek hatırlanır; gizli seçenek atlanır, sıra korunur. */
    @Test
    fun optionsThatChangeTrustOrFlagsAreRemembered() {
        val choice =
            Node.ChoiceGroup(
                1,
                "giris#1",
                listOf(
                    ChoiceOption("Kimsin?", "son", listOf(Effect.SetFlag("merak", true))),
                    ChoiceOption("Yazma.", "son"),
                    ChoiceOption("Polis", "son", listOf(Effect.TrustDelta(1)), Condition.Compare(Subject.TRUST, Operator.GE, 9)),
                ),
            )
        val remembering =
            episode.copy(nodes = listOf(choice, Node.EndEpisode(2)), labels = mapOf("giris" to 0, "son" to 1))

        fun awaitChoiceAt(trust: Int): PlayEvent.AwaitChoice {
            val p = EpisodePlayer(remembering, waits)
            return p.next(p.begin(StoryProgress(trust = trust)), 0).event as PlayEvent.AwaitChoice
        }

        assertEquals(
            listOf(VisibleOption(0, "Kimsin?", remembered = true), VisibleOption(1, "Yazma.", remembered = false)),
            awaitChoiceAt(trust = 5).options,
        )
        assertEquals(VisibleOption(2, "Polis", remembered = true), awaitChoiceAt(trust = 9).options.last())
    }
}
