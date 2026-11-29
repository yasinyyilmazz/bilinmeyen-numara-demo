package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.Region
import com.bilinmeyennumara.engine.model.StoryJson
import com.bilinmeyennumara.engine.model.WaitDuration
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * D7 kabul kriteri: bütün komutları kullanan test hikâyesi (src/test/resources/uctan-uca) derleniyor,
 * JSON'dan okunuyor ve motorla bütün yollarıyla otomatik oynatılıyor.
 */
class EndToEndTest {
    private val source = repoFile("tools/storyc/src/test/resources/uctan-uca")
    private val output: File = Files.createTempDirectory("uctan-uca").toFile()

    @AfterTest
    fun cleanUp() {
        output.deleteRecursively()
    }

    /** Derler, sonra yazılan JSON dosyalarını geri okur: oynatılan bölümler uygulamanın indireceği bölümlerin aynısı. */
    private fun compileAndReload(): List<CompiledFile> {
        // Test hikâyesinin kendi varlık listesi (src/test/resources/docs/varliklar.md): bütün varlıkları listede olmalı.
        val summary = StoryCompiler(source, output).compileAll()
        val errors = summary.diagnostics.filter { it.severity == Diagnostic.Severity.ERROR }
        assertEquals(emptyList(), errors, "test hikâyesi hatasız derlenmeli")
        assertEquals(3, summary.compiled)
        return summary.published.map { file ->
            val json = File(output, file.path.replace(".numara", ".json")).readText(Charsets.UTF_8)
            val reloaded = StoryJson.decode(json)
            assertEquals(file.episode, reloaded, "${file.path}: JSON'a yazılıp okununca aynı kalmalı")
            CompiledFile(file.path, reloaded, draft = false)
        }
    }

    @Test
    fun testStoryUsesEveryCommand() {
        val nodes = compileAndReload().flatMap { it.episode.nodes }
        val kinds = nodes.map { it::class.simpleName }.toSet()
        val everyKind =
            setOf(
                "Message", "ChoiceGroup", "Goto", "Branch", "EndEpisode", "EndSeason", "Wait", "Pause", "Scene", "PhoneMoment",
                "Music", "Sound", "VisualEffect", "SetFlag", "TrustChange", "BatteryChange", "Evidence", "GalleryChange",
            )
        assertEquals(everyKind, kinds)
        val waits = nodes.filterIsInstance<Node.Wait>().map { it.duration::class }.toSet()
        assertEquals(setOf(WaitDuration.Relative::class, WaitDuration.ClockTime::class), waits)
        assertTrue(nodes.filterIsInstance<Node.ChoiceGroup>().any { it.timeout != null }, "@gecikme kullanılmalı")
        assertTrue(nodes.filterIsInstance<Node.ChoiceGroup>().any { group -> group.options.any { it.condition != null } })
        assertTrue(nodes.filterIsInstance<Node.ChoiceGroup>().any { group -> group.options.any { it.effects.isNotEmpty() } })
    }

    @Test
    fun everyPathPlaysToTheEndAndEveryLineIsShown() {
        val exploration = StoryExplorer(compileAndReload()).explore()
        assertEquals(emptyList(), exploration.diagnostics, "hata yok, gösterilmeyen satır yok")
        assertEquals(mapOf(1 to setOf("a", "b", "c")), exploration.endings)
        val everyEvent =
            setOf(
                "ShowMessage", "SceneChanged", "PhoneMomentStarted", "MusicChanged", "PlaySound", "ShowEffect", "Pause",
                "AwaitChoice", "Waiting", "AwaitEvidence", "BatteryChanged", "GalleryChanged", "EpisodeEnded", "SeasonEnded",
            )
        assertEquals(everyEvent, exploration.eventKinds)
        assertTrue(exploration.decisions > 0)
        assertEquals("oynatma: testhikaye, ${exploration.decisions} karar anı; 1. sezon sonları: a, b, c", exploration.summary())
    }

    @Test
    fun storyIndexListsPublishedEpisodesAndFinaleEndings() {
        compileAndReload()
        val index = StoryJson.decodeIndex(File(output, "testhikaye/${StoryCompiler.INDEX_FILE}").readText(Charsets.UTF_8))
        assertEquals(listOf(1, 2), index.seasons.map { it.season })
        val (first, second) = index.seasons
        assertEquals(listOf(1, 2), first.episodes.map { it.episode })
        assertEquals(listOf("a" to false, "b" to false, "c" to true), first.endings.map { it.id to it.hidden })
        assertEquals("Gizli: sayaç", first.endings.last().title)
        // 2. sezonun finali yayında değil: sonları dizinde yok.
        assertEquals(listOf(1), second.episodes.map { it.episode })
        assertEquals(emptyList(), second.endings)
    }

    @Test
    fun evidenceGetsItsRegionFromTheTestStorysAssetList() {
        val evidence = compileAndReload().flatMap { it.episode.nodes }.filterIsInstance<Node.Evidence>().single()
        assertEquals(Region(0.62f, 0.7f, 0.14f, 0.1f), evidence.region)
    }

    @Test
    fun bundledCopyInTheAppIsUpToDate() {
        val index = repoFile("composeApp/src/commonMain/composeResources/files/hikayeler/testhikaye/${StoryCompiler.INDEX_FILE}")
        compileAndReload()
        assertEquals(File(output, "testhikaye/${StoryCompiler.INDEX_FILE}").readText(Charsets.UTF_8), index.readText(Charsets.UTF_8))
        compileAndReload().forEach { file ->
            val json = file.path.replace(".numara", ".json")
            val bundled = repoFile("composeApp/src/commonMain/composeResources/files/hikayeler/$json")
            assertTrue(bundled.isFile, "$json uygulamada yok: ./gradlew :tools:storyc:testHikayesi")
            assertEquals(
                File(output, json).readText(Charsets.UTF_8),
                bundled.readText(Charsets.UTF_8),
                "$json uygulamadaki kopya eski: ./gradlew :tools:storyc:testHikayesi",
            )
        }
    }

    @Test
    fun cliOptionTurnsOnPlaying() {
        assertTrue(CliOptions.parse(listOf("--oynat")).explore)
        assertEquals(false, CliOptions.parse(emptyList()).explore)
        val all = StoryExplorer.exploreAll(compileAndReload())
        assertEquals(listOf("testhikaye"), all.map { it.storyId })
    }
}
