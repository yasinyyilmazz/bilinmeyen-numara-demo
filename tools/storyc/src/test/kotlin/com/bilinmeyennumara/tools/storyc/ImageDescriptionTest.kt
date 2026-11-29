package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.StoryJson
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Görsel betimlemeleri (E9 §6): varlık listesinden okunur, denetlenir ve hikâye dizinine yazılır. */
class ImageDescriptionTest {
    private val root: File = Files.createTempDirectory("betimleme").toFile()

    @AfterTest
    fun cleanUp() {
        root.deleteRecursively()
    }

    private val photo = """| ornek | gorsel | kapi | planlandi | delil betimleme="Aralık kapı, altından ışık; ğüşıöç İĞÜŞÖÇ" |"""
    private val region = """| ornek | bolge | kapi/sayac | planlandi | alan=0.62,0.71,0.12,0.08 betimleme="Duvardaki sayaç" |"""
    private val gallery = """| ornek | galeri | haber/ilk | planlandi | betimleme="Gazete küpürü" |"""
    private val scene = "| ornek | gorsel | oda | planlandi | |"

    @Test
    fun registryReadsTheDescriptionFromTheNoteColumn() {
        val registry = AssetRegistry.parse(listOf(photo, region, scene).joinToString("\n"))
        assertEquals("Aralık kapı, altından ışık; ğüşıöç İĞÜŞÖÇ", registry.description("ornek", "gorsel", "kapi"))
        assertEquals("Duvardaki sayaç", registry.description("ornek", "bolge", "kapi/sayac"))
        // `alan=` ile aynı satırda: ikisi birlikte okunur.
        assertEquals(0.62f, registry.region("ornek", "kapi/sayac")?.x)
        assertEquals(null, registry.description("ornek", "gorsel", "oda"))
    }

    /** [script] bölümün gövdesi (başlıktan sonrası); [draft] ise dosya taslak adıyla yazılır. */
    private fun compile(rows: List<String>, script: String, draft: Boolean = false): CompileSummary {
        val stories = File(root, "stories").apply { mkdirs() }
        File(stories, "ornek/s1").mkdirs()
        val name = if (draft) "b01-taslak.numara" else "b01.numara"
        File(stories, "ornek/s1/$name").writeText(
            "@hikaye ornek\n@sezon 1\n@bolum 1\n@baslik T\n@karakter Selin sahip\n@sahne oda\n$script",
            Charsets.UTF_8,
        )
        val registry = File(root, "varliklar.md").apply { writeText(rows.joinToString("\n"), Charsets.UTF_8) }
        return StoryCompiler(stories, File(root, "cikti"), registryFile = registry).compileAll()
    }

    private val photoScript = "Selin: [foto kapi] bak\n@bolum_sonu\n"
    private val evidenceScript = "@delil kapi ipucu=sayac -> buldu\nSelin: yok\n@bolum_sonu\n== buldu\nSelin: var\n@bolum_sonu\n"
    private val galleryScript = "@galeri haber ilk\nSelin: oku\n@bolum_sonu\n"

    private fun CompileSummary.errors() = diagnostics.filter { it.severity == Diagnostic.Severity.ERROR }

    private fun CompileSummary.warnings() = diagnostics.filter { it.severity == Diagnostic.Severity.WARNING }

    @Test
    fun missingDescriptionIsAnErrorWhenPublishedAndAWarningInDraft() {
        val noPhoto = "| ornek | gorsel | kapi | planlandi | |"
        val published = compile(listOf(scene, noPhoto), photoScript)
        assertTrue(published.errors().any { it.message.contains("betimleme yok: gorsel 'kapi'") }, published.diagnostics.toString())

        root.resolve("stories").deleteRecursively()
        val draft = compile(listOf(scene, noPhoto), photoScript, draft = true)
        assertEquals(emptyList(), draft.errors())
        assertTrue(draft.warnings().any { it.message.contains("betimleme yok: gorsel 'kapi'") })

        root.resolve("stories").deleteRecursively()
        val noRegion = "| ornek | bolge | kapi/sayac | planlandi | alan=0.62,0.71,0.12,0.08 |"
        val evidence = compile(listOf(scene, photo, noRegion), evidenceScript)
        assertTrue(evidence.errors().any { it.message.contains("betimleme yok: bolge 'kapi/sayac'") })

        root.resolve("stories").deleteRecursively()
        val noGallery = "| ornek | galeri | haber/ilk | planlandi | |"
        val galleryChange = compile(listOf(scene, noGallery), galleryScript)
        assertTrue(galleryChange.errors().any { it.message.contains("betimleme yok: galeri 'haber/ilk'") })
    }

    @Test
    fun sceneImagesNeedNoDescription() {
        val summary = compile(listOf(scene, photo), photoScript)
        assertEquals(emptyList(), summary.diagnostics.filter { it.message.contains("betimleme") })
    }

    @Test
    fun descriptionLongerThan300IsAnError() {
        val long = "x".repeat(AssetRegistry.MAX_DESCRIPTION + 1)
        val summary = compile(listOf(scene, """| ornek | gorsel | kapi | planlandi | betimleme="$long" |"""), photoScript)
        assertTrue(summary.errors().any { it.message.contains("betimleme çok uzun: gorsel 'kapi' (301 > 300)") })
    }

    @Test
    fun indexCarriesDescriptionsOfPublishedEpisodes() {
        val summary = compile(listOf(scene, photo, region, gallery), evidenceScript)
        assertEquals(emptyList(), summary.errors())
        val index = StoryJson.decodeIndex(File(root, "cikti/ornek/${StoryCompiler.INDEX_FILE}").readText())
        // Yalnız bölümün okuduğu varlıklar: delil fotoğrafı ve bölgesi; kullanılmayan galeri durumu yazılmaz.
        assertEquals(
            mapOf("kapi" to "Aralık kapı, altından ışık; ğüşıöç İĞÜŞÖÇ", "kapi/sayac" to "Duvardaki sayaç"),
            index.descriptions,
        )
    }
}
