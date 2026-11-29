package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.StoryJson
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StoryCompilerTest {
    private val temp = createTempDirectory("storyc").toFile()
    private val source = File(temp, "stories")
    private val output = File(temp, "out")

    @AfterTest
    fun cleanUp() {
        temp.deleteRecursively()
    }

    private fun write(path: String, text: String) {
        File(source, path).apply { parentFile.mkdirs() }.writeText(text, Charsets.UTF_8)
    }

    private fun episode(story: String, season: Int, ep: Int) =
        "@hikaye $story\n@sezon $season\n@bolum $ep\n@baslik B\n@karakter Selin sahip\n@sahne a\nSelin: merhaba\n@bolum_sonu\n"

    @Test
    fun publishedEpisodeIsWrittenAsJson() {
        write("gece0312/s1/b01.numara", episode("gece0312", 1, 1))
        val summary = StoryCompiler(source, output).compileAll()
        assertEquals(1, summary.compiled)
        assertEquals(0, summary.errorCount)
        val json = File(output, "gece0312/s1/b01.json")
        assertTrue(json.exists())
        val decoded = StoryJson.decode(json.readText())
        assertEquals(Node.Message(7, "Selin", "merhaba"), decoded.nodes[1])
    }

    @Test
    fun draftFilesAreCheckedButNotPublished() {
        write("gece0312/s1/b01-ornek.numara", episode("gece0312", 1, 1))
        val summary = StoryCompiler(source, output).compileAll()
        assertEquals(0, summary.compiled)
        assertEquals(1, summary.drafts)
        assertFalse(File(output, "gece0312/s1/b01.json").exists())
    }

    @Test
    fun pathMustMatchHeader() {
        write("gece0312/s1/b02.numara", episode("gece0312", 1, 1))
        val summary = StoryCompiler(source, output).compileAll()
        assertEquals(1, summary.errorCount)
        assertTrue(summary.errors().single().message.contains("gece0312/s1/b01.numara"))
        assertEquals(0, summary.compiled)
    }

    @Test
    fun errorsAreReportedWithFileAndLine() {
        write("gece0312/s1/b01.numara", episode("gece0312", 1, 1).replace("Selin: merhaba", "Nermin: merhaba"))
        val summary = StoryCompiler(source, output).compileAll()
        assertEquals(
            "gece0312/s1/b01.numara:7: hata: tanımsız karakter: Nermin (@karakter ile tanımlanmalı)",
            summary.errors().single().toString(),
        )
    }

    @Test
    fun validationErrorBlocksPublishing() {
        write("gece0312/s1/b01.numara", episode("gece0312", 1, 1).replace("@bolum_sonu", "@git yok"))
        val summary = StoryCompiler(source, output).compileAll()
        assertTrue(summary.errors().any { it.message.contains("'yok' etiketi tanımlı değil") })
        assertEquals(0, summary.compiled)
        assertFalse(File(output, "gece0312/s1/b01.json").exists())
    }

    @Test
    fun registryAndPlanAreReadFromTheRepositoryLayout() {
        File(temp, "docs").mkdirs()
        File(temp, "docs/varliklar.md").writeText("| gece0312 | gorsel | a | planlandi | |\n", Charsets.UTF_8)
        write("gece0312/sezon-1.md", "### B1 — Tek\n### B2 — Final\n")
        write("gece0312/s1/b01.numara", episode("gece0312", 1, 1).replace("@bolum_sonu", "@son a"))
        val summary = StoryCompiler(source, output).compileAll()
        // Plan okundu: bölüm 1 final değil, @son hata.
        assertTrue(summary.errors().any { it.message.contains("sadece sezon finalinde (bölüm 2)") })
        // Varlık listesi okundu: 'a' görseli listede, varlık hatası yok.
        assertTrue(summary.diagnostics.none { it.message.contains("varlık") })
    }

    private fun CompileSummary.errors() = diagnostics.filter { it.severity == Diagnostic.Severity.ERROR }
}
