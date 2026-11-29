package com.bilinmeyennumara.engine.play

import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.model.BatteryFeature
import com.bilinmeyennumara.engine.model.CharacterDef
import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.EffectKind
import com.bilinmeyennumara.engine.model.Features
import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.save.PlayerSave
import com.bilinmeyennumara.engine.save.Position
import com.bilinmeyennumara.engine.save.SaveCodec
import com.bilinmeyennumara.engine.save.SkipMethod
import com.bilinmeyennumara.engine.save.Stage
import com.bilinmeyennumara.engine.save.StoryProgress
import com.bilinmeyennumara.engine.save.WaitCause
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** D6 kabul kriteri: her özel mekaniğin (delil, şarj, galeri, telefon anı) olay testi. */
class MechanicsTest {
    private val istanbul = TimeZone.of("Europe/Istanbul")
    private val waits = WaitTimer(WaitSettings(istanbul))

    private fun at(hour: Int, minute: Int = 0, day: Int = 12): Long =
        LocalDateTime(2026, 11, day, hour, minute).toInstant(istanbul).toEpochMilliseconds()

    private fun episode(nodes: List<Node>, labels: Map<String, Int> = mapOf("giris" to 0), features: Features = Features()) =
        CompiledEpisode(
            formatVersion = Engine.STORY_FORMAT_VERSION,
            storyId = "ornek",
            season = 1,
            episode = 1,
            title = "Mekanikler",
            characters = listOf(CharacterDef("Deniz", owner = true)),
            features = features,
            nodes = nodes,
            labels = labels,
        )

    /** Seçim ve delil olmadan [stopAt] olayına (ya da bölüm sonuna) kadar oynatır. */
    private fun run(player: EpisodePlayer, start: StoryProgress, now: Long): Pair<List<PlayEvent>, StoryProgress> {
        var progress = start
        val events = mutableListOf<PlayEvent>()
        while (true) {
            val step = player.next(progress, now)
            events += step.event
            progress = step.progress
            if (step.event is PlayEvent.Waiting || step.event is PlayEvent.AwaitEvidence || step.event == PlayEvent.EpisodeEnded) {
                return events to progress
            }
        }
    }

    private fun texts(events: List<PlayEvent>) = events.filterIsInstance<PlayEvent.ShowMessage>().map { it.text }

    // ---------- Delil ----------

    private val evidence =
        episode(
            listOf(
                Node.Evidence(1, "kapi_alti", "sayac", "buldu"),
                Node.Message(2, "Deniz", "bir şey göremedin mi?"),
                Node.EndEpisode(3),
                // 3: buldu
                Node.Message(5, "Deniz", "sayaç! nasıl görmedim"),
                Node.EndEpisode(6),
            ),
            mapOf("giris" to 0, "buldu" to 3),
        )
    private val evidencePlayer = EpisodePlayer(evidence, waits)

    @Test
    fun evidenceWaitsForTheAnswer() {
        val first = evidencePlayer.next(evidencePlayer.begin(StoryProgress()), 0)
        assertEquals(PlayEvent.AwaitEvidence("kapi_alti", "sayac"), first.event)
        // Uygulama kapanıp açılırsa aynı delil ekranı geri gelir.
        assertEquals(first, evidencePlayer.next(first.progress, 0))
    }

    @Test
    fun foundEvidenceGoesToItsLabelOtherwiseTheStoryContinuesBelow() {
        val waiting = evidencePlayer.next(evidencePlayer.begin(StoryProgress()), 0).progress
        val found = evidencePlayer.answerEvidence(waiting, found = true)
        assertEquals(listOf("sayaç! nasıl görmedim"), texts(run(evidencePlayer, found, 0).first))
        val missed = evidencePlayer.answerEvidence(waiting, found = false)
        assertEquals(listOf("bir şey göremedin mi?"), texts(run(evidencePlayer, missed, 0).first))
    }

    @Test
    fun answeringWithoutEvidenceFails() {
        val atMessage = StoryProgress(position = Position(1, 1, 1))
        assertFailsWith<IllegalStateException> { evidencePlayer.answerEvidence(atMessage, found = true) }
    }

    // ---------- Şarj ----------

    private fun battery(vararg deltas: Int, start: Int? = 23): EpisodePlayer {
        val nodes =
            deltas.mapIndexed { i, d -> Node.BatteryChange(i + 1, d) } + Node.Message(90, "Deniz", "sabah oldu") + Node.EndEpisode(91)
        return EpisodePlayer(episode(nodes, features = Features(BatteryFeature(start))), waits)
    }

    @Test
    fun batteryStartsAtTheSeasonStartAndEveryChangeIsAnEvent() {
        val player = battery(-1, 30, 90)
        val started = player.begin(StoryProgress())
        assertEquals(23, started.battery)
        val (events, end) = run(player, started, at(14, 0))
        assertEquals(
            listOf(PlayEvent.BatteryChanged(22, -1), PlayEvent.BatteryChanged(52, 30), PlayEvent.BatteryChanged(100, 90)),
            events.filterIsInstance<PlayEvent.BatteryChanged>(),
        )
        assertEquals(100, end.battery)
    }

    @Test
    fun laterEpisodesKeepTheBatteryLevel() {
        val noStart = battery(-2, start = null)
        assertEquals(8, noStart.begin(StoryProgress(battery = 8)).battery)
    }

    @Test
    fun emptyBatteryDefersTheRestOfTheEpisodeUntilEightInTheMorning() {
        val player = battery(-5, start = 3)
        val (events, waiting) = run(player, player.begin(StoryProgress()), at(23, 30))
        assertEquals(PlayEvent.BatteryChanged(0, -5), events[0])
        assertEquals(
            PlayEvent.Waiting(at(8, 0, day = 13), at(8, 0, day = 13) - at(23, 30), "", WaitCause.BATTERY),
            events.last(),
        )
        // Sabah olmadan akış durur; 08.00'de kaldığı yerden devam eder.
        assertEquals(
            PlayEvent.Waiting(at(8, 0, day = 13), 60 * 60_000L, "", WaitCause.BATTERY),
            player.next(waiting, at(7, 0, day = 13)).event,
        )
        val morning = player.next(waiting, at(8, 0, day = 13))
        assertEquals("sabah oldu", (morning.event as PlayEvent.ShowMessage).text)
        assertNull(morning.progress.pendingWait)
        assertEquals(0, morning.progress.battery)
    }

    @Test
    fun batteryDyingBeforeEightWaitsUntilEightTheSameMorning() {
        val player = battery(-1, start = 1)
        val (events, _) = run(player, player.begin(StoryProgress()), at(3, 12))
        assertEquals(at(8, 0), (events.last() as PlayEvent.Waiting).untilEpochMillis)
    }

    @Test
    fun alreadyEmptyBatteryDoesNotDeferAgain() {
        val player = battery(-1, start = 0)
        val (events, end) = run(player, player.begin(StoryProgress()), at(14, 0))
        assertEquals(listOf("sabah oldu"), texts(events))
        assertEquals(PlayEvent.EpisodeEnded, events.last())
        assertNull(end.pendingWait)
    }

    @Test
    fun batteryWaitCanBeSkippedAndSurvivesASave() {
        val player = battery(-1, start = 1)
        val waiting = run(player, player.begin(StoryProgress()), at(22, 0)).second
        val codec = SaveCodec()
        val restored = codec.decode(codec.encode(PlayerSave.empty().withProgress("ornek", waiting))).progress("ornek")
        assertEquals(WaitCause.BATTERY, restored.pendingWait?.cause)
        val skipped = waits.skip(restored, SkipMethod.KEY, at(22, 5))
        assertEquals("sabah oldu", (player.next(skipped, at(22, 5)).event as PlayEvent.ShowMessage).text)
    }

    // ---------- Galeri ----------

    @Test
    fun galleryChangesAreEventsAndAreSaved() {
        val player =
            EpisodePlayer(
                episode(
                    listOf(
                        Node.GalleryChange(1, "kayip_haberi", "liste_cumlesi"),
                        Node.GalleryChange(2, "fotograf", "yirtik"),
                        Node.GalleryChange(3, "kayip_haberi", "silinmis"),
                        Node.EndEpisode(4),
                    ),
                ),
                waits,
            )
        val (events, end) = run(player, player.begin(StoryProgress()), 0)
        assertEquals(
            listOf(
                PlayEvent.GalleryChanged("kayip_haberi", "liste_cumlesi"),
                PlayEvent.GalleryChanged("fotograf", "yirtik"),
                PlayEvent.GalleryChanged("kayip_haberi", "silinmis"),
                PlayEvent.EpisodeEnded,
            ),
            events,
        )
        assertEquals(mapOf("kayip_haberi" to "silinmis", "fotograf" to "yirtik"), end.gallery)
        val codec = SaveCodec()
        assertEquals(end.gallery, codec.decode(codec.encode(PlayerSave.empty().withProgress("ornek", end))).progress("ornek").gallery)
    }

    // ---------- Sahne durumu (kayıttan dönüş) ----------

    @Test
    fun stageIsSavedSoTheScreenComesBackTheSame() {
        val player =
            EpisodePlayer(
                episode(
                    listOf(
                        Node.Scene(1, "koridor", musicId = "gerilim", ambienceId = "yagmur"),
                        Node.PhoneMoment(2, "oda_karanlik"),
                        Node.Scene(3, "cati"),
                        Node.Music(4, null),
                        Node.EndEpisode(5),
                    ),
                ),
                waits,
            )
        var progress = player.begin(StoryProgress())
        val stages = List(4) { player.next(progress, 0).progress.also { progress = it }.stage }
        assertEquals(Stage("koridor", "gerilim", "yagmur"), stages[0])
        assertEquals(Stage("koridor", "gerilim", "yagmur", phoneRoomId = "oda_karanlik"), stages[1])
        // Müzik ve ortam verilmeyen sahne öncekileri sürdürür, telefon anını bitirir.
        assertEquals(Stage("cati", "gerilim", "yagmur"), stages[2])
        assertEquals(Stage("cati", null, "yagmur"), stages[3])
        val codec = SaveCodec()
        assertEquals(stages[3], codec.decode(codec.encode(PlayerSave.empty().withProgress("ornek", progress))).progress("ornek").stage)
    }

    @Test
    fun lightGoesOffAndComesBackWithTheEffectOrTheNextScene() {
        val player =
            EpisodePlayer(
                episode(
                    listOf(
                        Node.PhoneMoment(1, "oda"),
                        Node.VisualEffect(2, EffectKind.LIGHT_OFF),
                        Node.VisualEffect(3, EffectKind.GLITCH),
                        Node.VisualEffect(4, EffectKind.LIGHT_ON),
                        Node.VisualEffect(5, EffectKind.LIGHT_OFF),
                        Node.Scene(6, "koridor"),
                        Node.EndEpisode(7),
                    ),
                ),
                waits,
            )
        var progress = player.begin(StoryProgress())
        val lights = List(6) { player.next(progress, 0).progress.also { progress = it }.stage.lightOff }
        assertEquals(listOf(false, true, true, false, true, false), lights)
    }

    // ---------- Telefon anı ----------

    @Test
    fun phoneMomentStartsAndTheNextSceneEndsIt() {
        val player =
            EpisodePlayer(
                episode(
                    listOf(
                        Node.PhoneMoment(1, "oda_karanlik"),
                        Node.Message(2, "Deniz", "ışığı söndür"),
                        Node.Scene(3, "koridor"),
                        Node.EndEpisode(4),
                    ),
                ),
                waits,
            )
        val (events, _) = run(player, player.begin(StoryProgress()), 0)
        assertEquals(PlayEvent.PhoneMomentStarted("oda_karanlik"), events[0])
        assertEquals(PlayEvent.SceneChanged("koridor", null, null), events[2])
    }
}
