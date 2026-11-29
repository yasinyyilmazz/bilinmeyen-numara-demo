package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.Region
import com.bilinmeyennumara.engine.model.StoryJson
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Delil bölgesinin koordinatı varlık listesinden bölüme taşınır (E6). */
class EvidenceRegionTest {
    private val root: File = Files.createTempDirectory("delil").toFile()

    @AfterTest
    fun cleanUp() {
        root.deleteRecursively()
    }

    private val registryRow =
        "| ornek | bolge | kapi/sayac | planlandi | sayacın camı alan=0.62,0.71,0.12,0.08 betimleme=\"Sayacın camı\" |"

    @Test
    fun registryReadsTheRegionFromTheNoteColumn() {
        val registry = AssetRegistry.parse("$registryRow\n| ornek | bolge | kapi/iz | planlandi | koordinat sonra |")
        assertEquals(Region(0.62f, 0.71f, 0.12f, 0.08f), registry.region("ornek", "kapi/sayac"))
        assertEquals(null, registry.region("ornek", "kapi/iz"))
        assertTrue(registry.contains("ornek", "bolge", "kapi/iz"))
    }

    private fun compile(registryText: String): CompileSummary {
        val stories = File(root, "stories").apply { mkdirs() }
        File(stories, "ornek/s1").mkdirs()
        File(stories, "ornek/s1/b01.numara").writeText(
            "@hikaye ornek\n@sezon 1\n@bolum 1\n@baslik T\n@karakter Selin sahip\n@sahne oda\n" +
                "@delil kapi ipucu=sayac -> buldu\nSelin: yok\n@bolum_sonu\n== buldu\nSelin: var\n@bolum_sonu\n",
            Charsets.UTF_8,
        )
        val registry = File(root, "varliklar.md").apply { writeText(registryText, Charsets.UTF_8) }
        return StoryCompiler(stories, File(root, "cikti"), registryFile = registry).compileAll()
    }

    private val otherAssets = "| ornek | gorsel | oda | planlandi | |\n| ornek | gorsel | kapi | planlandi | betimleme=\"Aralık kapı\" |\n"

    @Test
    fun compiledEvidenceCarriesTheRegion() {
        val summary = compile(otherAssets + registryRow)
        assertEquals(emptyList(), summary.diagnostics.filter { it.severity == Diagnostic.Severity.ERROR })
        val evidence = StoryJson.decode(File(root, "cikti/ornek/s1/b01.json").readText()).nodes.filterIsInstance<Node.Evidence>().single()
        assertEquals(Region(0.62f, 0.71f, 0.12f, 0.08f), evidence.region)
    }

    @Test
    fun publishedEvidenceWithoutCoordinatesIsAnError() {
        val summary = compile(otherAssets + "| ornek | bolge | kapi/sayac | planlandi | henüz yok betimleme=\"Sayaç\" |")
        val error = summary.diagnostics.single { it.severity == Diagnostic.Severity.ERROR }
        assertTrue(error.message.contains("delil bölgesinin koordinatı yok: 'kapi/sayac'"), error.message)
    }
}
