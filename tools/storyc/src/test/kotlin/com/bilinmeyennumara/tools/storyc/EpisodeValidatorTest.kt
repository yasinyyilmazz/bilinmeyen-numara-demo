package com.bilinmeyennumara.tools.storyc

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EpisodeValidatorTest {
    private fun validate(body: String, header: String = HEADER): List<Diagnostic> {
        val parsed = parseOk(body, header)
        return EpisodeValidator("t.numara", parsed.episode!!, parsed.labelLines).validate()
    }

    private fun errors(body: String, header: String = HEADER) = validate(body, header).filter { it.severity == Diagnostic.Severity.ERROR }

    private fun warnings(body: String) = validate(body).filter { it.severity == Diagnostic.Severity.WARNING }

    private fun assertHasError(diagnostics: List<Diagnostic>, line: Int, fragment: String) {
        assertTrue(
            diagnostics.any { it.line == line && it.message.contains(fragment) },
            "Satır $line'da '$fragment' bekleniyordu:\n" + diagnostics.joinToString("\n"),
        )
    }

    @Test
    fun validEpisodeHasNoErrors() {
        val body =
            """
            @sahne a
            Selin: merhaba
            ? A -> x
            ? B -> y
            == x
            Selin: x
            @git y
            == y
            @bolum_sonu
            """
        assertEquals(emptyList(), errors(body))
    }

    @Test
    fun undefinedTargetsAreErrors() {
        val e = errors("@sahne a\n@eger b -> yok1\n@delil f ipucu=r -> yok2\n@gecikme 1sa -> yok3\n? A -> yok4\n? B -> yok4")
        assertHasError(e, 7, "'yok1' etiketi tanımlı değil")
        assertHasError(e, 8, "'yok2'")
        assertHasError(e, 10, "'yok3'")
        assertHasError(e, 10, "'yok4'")
    }

    @Test
    fun sectionMustBeClosed() {
        val e = errors("@sahne a\n@git b\n== b\nSelin: akıp gidiyor\n== c\n@bolum_sonu")
        assertHasError(e, 9, "'b' bölümü kapanmadan bitiyor")
    }

    @Test
    fun emptySectionIsAnError() {
        val e = errors("@sahne a\n@git b\n== b\n== c\n@bolum_sonu")
        assertHasError(e, 8, "'b' bölümü boş")
    }

    @Test
    fun unreachableLabelIsAnError() {
        val e = errors("@sahne a\n@bolum_sonu\n== kimse_gelmez\nSelin: x\n@bolum_sonu")
        assertHasError(e, 8, "'kimse_gelmez' etiketine hiçbir yerden gidilmiyor")
    }

    @Test
    fun deadLineAfterClosingIsAWarning() {
        val w = warnings("@sahne a\n@git b\nSelin: buraya gelinmez\n== b\n@bolum_sonu")
        assertHasError(w, 8, "hiçbir zaman gelinmez")
    }

    @Test
    fun branchAndEvidenceKeepBothPaths() {
        val body = "@sahne a\n@eger x -> b\n@delil f ipucu=r -> c\n@git d\n== b\n@git d\n== c\n@git d\n== d\n@bolum_sonu"
        assertEquals(emptyList(), errors(body))
    }

    @Test
    fun choiceGroupSizeAndVisibility() {
        assertHasError(errors("@sahne a\n? Tek -> b\n== b\n@bolum_sonu"), 7, "1 seçenek var")
        assertHasError(errors("@sahne a\n? A -> b\n? B -> b\n? C -> b\n? D -> b\n== b\n@bolum_sonu"), 7, "4 seçenek var")
        assertHasError(
            errors("@sahne a\n? A -> b (eger x)\n? B -> b (eger !x)\n== b\n@bolum_sonu"),
            7,
            "bütün seçenekler koşullu",
        )
    }

    @Test
    fun entrySectionNeedsAScene() {
        assertHasError(errors("Selin: merhaba\n@bolum_sonu"), 6, "@sahne yok")
    }

    @Test
    fun previousEndingOnlyInSeasonOpenings() {
        assertHasError(errors("@sahne a\n@eger onceki_son == c -> b\n@git b\n== b\n@bolum_sonu"), 7, "'onceki_son'")
        val opening = "@hikaye ornek\n@sezon 2\n@bolum 1\n@baslik T\n@karakter Selin sahip\n"
        assertEquals(emptyList(), errors("@sahne a\n@eger onceki_son == c -> b\n@git b\n== b\n@bolum_sonu", opening))
    }

    @Test
    fun episodeSizeWarnings() {
        val messages = warnings("@sahne a\nSelin: kısa\n@bolum_sonu").map { it.message }
        assertTrue(messages.any { it.contains("1 mesaj var") })
        assertTrue(messages.any { it.contains("0 seçim grubu") })
        assertTrue(messages.any { it.contains("hiç @bekle yok") })
        assertTrue(messages.any { it.contains("hiç @telefon_ani yok") })
    }

    @Test
    fun formatExampleFilePassesEpisodeRules() {
        val parsed = NumaraParser("ornek.numara").parse(repoFile("docs/ornekler/ornek.numara").readText(Charsets.UTF_8))
        val diagnostics = EpisodeValidator("ornek.numara", parsed.episode!!, parsed.labelLines).validate()
        assertEquals(emptyList(), diagnostics.filter { it.severity == Diagnostic.Severity.ERROR })
        // Format belgesi §11: tam olarak iki uyarı (bilerek kısa tutuldu).
        assertEquals(2, diagnostics.count { it.severity == Diagnostic.Severity.WARNING }, diagnostics.joinToString("\n"))
    }
}
