package com.bilinmeyennumara.tools.storyc

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Otomatik oynatıcının hata ve uyarı durumları (hikâyeler elle yazılmış küçük bölümler). */
class StoryExplorerTest {
    private fun episode(body: String, episode: Int = 1, season: Int = 1): CompiledFile {
        val header = "@hikaye ornek\n@sezon $season\n@bolum $episode\n@baslik T\n@karakter Selin sahip\n"
        return CompiledFile("ornek/s$season/b0$episode.numara", parseOk(body, header).episode!!, draft = false)
    }

    @Test
    fun lineBehindAnImpossibleConditionIsReported() {
        // Güven en fazla 5 + 1 = 6 olabilir; "imkânsız" satırı hiçbir yolda gösterilmez.
        val body = "@sahne a\n? Evet. -> x [guven +1]\n? Hayır. -> x\n== x\n@eger guven >= 9 -> imkansiz\nSelin: olağan\n@bolum_sonu\n" +
            "== imkansiz\nSelin: imkânsız\n@bolum_sonu"
        val exploration = StoryExplorer(listOf(episode(body))).explore()
        // Gövde 6. satırdan başlar: "imkânsız" mesajı 14., ardından gelen @bolum_sonu 15. satır.
        assertEquals(
            listOf(
                "ornek/s1/b01.numara:14: uyarı: ${StoryExplorer.UNREACHED}",
                "ornek/s1/b01.numara:15: uyarı: ${StoryExplorer.UNREACHED}",
            ),
            exploration.diagnostics.map { it.toString() },
        )
    }

    @Test
    fun aLoopWithoutDecisionsIsAnError() {
        val exploration = StoryExplorer(
            listOf(episode("@sahne a\nSelin: döngü\n@git giris_tekrar\n== giris_tekrar\nSelin: yine\n@git giris_tekrar")),
            maxSteps = 50,
        )
            .explore()
        val error = exploration.diagnostics.single()
        assertEquals(Diagnostic.Severity.ERROR, error.severity)
        assertTrue(error.message.contains("sonsuz döngü"), error.message)
    }

    @Test
    fun stopsAtTheDecisionLimit() {
        val body = "@sahne a\n? A -> x [bayrak a]\n? B -> x\n== x\n? C -> y [bayrak c]\n? D -> y\n== y\nSelin: son\n@bolum_sonu"
        val exploration = StoryExplorer(listOf(episode(body)), maxDecisions = 1).explore()
        assertEquals(1, exploration.decisions)
        assertTrue(exploration.diagnostics.single().message.contains("1 karar anında durduruldu"))
    }

    @Test
    fun sameDecisionWithTheSameStateIsPlayedOnce() {
        // İki seçenek de aynı duruma çıkar: ikinci seçim grubu bir kez denenir.
        val body = "@sahne a\n? A -> x\n? B -> x\n== x\n? C -> y\n? D -> y\n== y\nSelin: son\n@bolum_sonu"
        assertEquals(2, StoryExplorer(listOf(episode(body))).explore().decisions)
    }

    @Test
    fun withoutTheFirstEpisodeNothingIsPlayed() {
        val exploration = StoryExplorer(listOf(episode("@sahne a\nSelin: x\n@bolum_sonu", episode = 2))).explore()
        assertEquals(0, exploration.decisions)
        assertTrue(exploration.diagnostics.single().message.contains("1. bölümü yayında değil"))
        assertEquals("oynatma: ornek, 0 karar anı", exploration.summary())
    }
}
