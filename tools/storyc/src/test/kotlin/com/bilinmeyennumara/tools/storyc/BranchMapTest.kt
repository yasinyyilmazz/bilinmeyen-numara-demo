package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.Condition
import com.bilinmeyennumara.engine.model.Operator
import com.bilinmeyennumara.engine.model.Subject
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BranchMapTest {
    private fun map(body: String): String {
        val parsed = parseOk(body)
        return BranchMap(parsed.episode!!, parsed.labelLines).toMermaid()
    }

    @Test
    fun smallEpisodeProducesTheExpectedDiagram() {
        val body =
            """
            @sahne a
            Selin: orada mısın
            @gecikme 3sa -> sessiz
            ? Kimsin? -> kimsin
            ? Yanlış numara. -> sessiz [guven -1]
            == kimsin
            Selin: adım selin
            @bekle 5dk "yazacak"
            @eger kutuyu_acti ve guven >= 6 -> sessiz
            @bolum_sonu
            == sessiz
            @telefon_ani oda
            @bolum_sonu
            """
        val expected =
            """
            flowchart TD
                n_giris["giris<br/>«orada mısın»<br/>1 mesaj"]
                n_kimsin["kimsin<br/>«adım selin»<br/>1 mesaj · 1 bekleme"]
                n_sessiz["sessiz<br/>0 mesaj · telefon anı"]
                n_giris -->|"Kimsin?"| n_kimsin
                n_giris -->|"Yanlış numara."| n_sessiz
                n_giris -.->|"cevap yok: 3sa"| n_sessiz
                n_kimsin -.->|"eğer kutuyu_acti ve guven #gt;= 6"| n_sessiz
                n_kimsin --> bolum_sonu
                n_sessiz --> bolum_sonu
                bolum_sonu(["Bölüm sonu"])

            """.trimIndent()
        assertEquals(expected, map(body))
    }

    @Test
    fun seasonEndingsAndEvidence() {
        val body = "@sahne a\n@delil f ipucu=sayac -> b\n? A -> b (eger !x)\n? B -> c\n== b\n@son a\n== c\n@son b"
        val diagram = map(body)
        assertTrue(diagram.contains("n_giris -.->|\"delil: sayac\"| n_b"))
        assertTrue(diagram.contains("n_giris -->|\"A (eğer !x)\"| n_b"))
        assertTrue(diagram.contains("son_a{{\"Son: a\"}}"))
        assertTrue(diagram.contains("n_c --> son_b"))
    }

    @Test
    fun longFirstMessageIsShortened() {
        val diagram = map("@sahne a\nSelin: ${"uzun ".repeat(10)}\n@bolum_sonu")
        assertTrue(diagram.contains("«uzun uzun uzun uzun uzun…»"), diagram)
    }

    @Test
    fun conditionsRenderInScriptSyntax() {
        val condition =
            Condition.Or(
                listOf(
                    Condition.Flag("a", negated = true),
                    Condition.And(listOf(Condition.Compare(Subject.BATTERY, Operator.LT, 10), Condition.PreviousEnding("c"))),
                ),
            )
        assertEquals("!a veya sarj < 10 ve onceki_son == c", BranchMap.render(condition))
    }

    @Test
    fun specialCharactersAreEscaped() {
        assertEquals("#quot;evet#quot; #lt;b#gt;", BranchMap.escape("\"evet\" <b>"))
    }

    @Test
    fun markdownWrapsDiagramWithTitleAndSource() {
        val parsed = parseOk("@sahne a\n@bolum_sonu")
        val md = BranchMap(parsed.episode!!, parsed.labelLines).toMarkdown("stories/ornek/s1/b01.numara")
        assertTrue(md.startsWith("# ornek · sezon 1 · bölüm 1 — Test"))
        assertTrue(md.contains("`stories/ornek/s1/b01.numara`"))
        assertTrue(md.contains("```mermaid\nflowchart TD"))
        assertTrue(md.trimEnd().endsWith("```"))
    }

    @Test
    fun cliOptions() {
        assertEquals(CliOptions(File("stories"), File("build/stories"), null), CliOptions.parse(emptyList()))
        assertEquals(CliOptions(File("s"), File("o"), File("h")), CliOptions.parse(listOf("--harita", "h", "s", "o")))
        assertEquals(CliOptions(File("s"), File("o"), File("h")), CliOptions.parse(listOf("s", "o", "--harita", "h")))
        assertNull(CliOptions.parse(listOf("s")).mapsRoot)
    }

    @Test
    fun compilerWritesMapsForPublishedAndDraftEpisodes() {
        val temp = createTempDirectory("storyc-map").toFile()
        try {
            val source = File(temp, "stories")
            val ep = "@hikaye g\n@sezon 1\n@bolum 1\n@baslik B\n@karakter Selin sahip\n@sahne a\nSelin: x\n@bolum_sonu\n"
            File(source, "g/s1").mkdirs()
            File(source, "g/s1/b01.numara").writeText(ep, Charsets.UTF_8)
            File(source, "g/s1/b01-taslak.numara").writeText(ep, Charsets.UTF_8)
            val maps = File(temp, "haritalar")
            StoryCompiler(source, File(temp, "out"), registryFile = null, mapsRoot = maps).compileAll()
            assertTrue(File(maps, "g/s1/b01.md").readText().contains("flowchart TD"))
            assertTrue(File(maps, "g/s1/b01-taslak.md").exists())
        } finally {
            temp.deleteRecursively()
        }
    }
}
