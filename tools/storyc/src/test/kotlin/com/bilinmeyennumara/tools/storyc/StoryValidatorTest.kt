package com.bilinmeyennumara.tools.storyc

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StoryValidatorTest {
    private val plan =
        SeasonPlan.parse(
            """
            # Plan
            ## Bölümler
            ### B1 — Başlangıç
            ### B2 — Final
            ## Sonlar
            | Son | Koşul | Ne olur? | 2. sezon nasıl açılır? |
            | --- | --- | --- | --- |
            | **A — İyi son** | x | y | Yeni mesaj gelir. |
            | **B — Kötü son** | x | y | Numara susar, sonra biri yazar. |
            | **Gizli — Gizli son** | x | y |  |
            """.trimIndent(),
        )

    private fun file(name: String, episode: Int, body: String, draft: Boolean = false, season: Int = 1): CompiledFile {
        val header = "@hikaye ornek\n@sezon $season\n@bolum $episode\n@baslik T\n@karakter Selin sahip\n"
        return CompiledFile(name, parseOk(body, header).episode!!, draft)
    }

    private fun validate(vararg files: CompiledFile, registry: AssetRegistry? = AssetRegistry(emptySet())): List<Diagnostic> =
        StoryValidator({ _, _ -> plan }, registry).validate(files.toList())

    private fun List<Diagnostic>.errors() = filter { it.severity == Diagnostic.Severity.ERROR }

    @Test
    fun seasonPlanIsParsed() {
        assertEquals(
            listOf(
                PlannedEnding("a", "İyi son", hidden = false),
                PlannedEnding("b", "Kötü son", false),
                PlannedEnding("gizli", "Gizli son", true),
            ),
            plan.endings,
        )
        assertEquals(2, plan.episodeCount)
        assertEquals(
            mapOf("a" to "Yeni mesaj gelir.", "b" to "Numara susar, sonra biri yazar.", "gizli" to ""),
            plan.continuationNotes,
        )
    }

    @Test
    fun endingOutsideFinaleIsAnError() {
        val d = validate(file("b01", 1, "@son a"), registry = null)
        assertTrue(d.errors().any { it.message.contains("sadece sezon finalinde (bölüm 2)") })
    }

    @Test
    fun finaleRules() {
        val tooFew = validate(file("b02", 2, "@son a"), registry = null)
        assertTrue(tooFew.errors().any { it.message.contains("en az iki farklı @son") })
        val withEpisodeEnd = validate(file("b02", 2, "? A -> a\n? B -> b\n== a\n@son a\n== b\n@bolum_sonu"), registry = null)
        assertTrue(withEpisodeEnd.errors().any { it.message.contains("@bolum_sonu kullanılmaz") })
        val good = validate(file("b02", 2, "? A -> a\n? B -> b\n== a\n@son a\n== b\n@son b"), registry = null)
        assertEquals(emptyList(), good.errors())
    }

    @Test
    fun everyEndingNeedsAContinuationNote() {
        val d = validate(file("b02", 2, "? A -> a\n? B -> b\n== a\n@son a\n== b\n@son gizli"), registry = null)
        assertTrue(d.errors().any { it.message.contains("'gizli' sonu için 2. sezon devam notu yok") })
    }

    @Test
    fun previousEndingMustNameAnEndingOfTheLastSeason() {
        // Gövde 6. satırdan başlar; yanlış yazılmış 'c' 7. satırda.
        val opener = "@eger onceki_son == a -> x\n@eger onceki_son == gizli veya onceki_son == c -> x\n@git x\n== x\n@bolum_sonu"
        val d = validate(file("s2/b01", 1, opener, season = 2), registry = null)
        val error = d.errors().single()
        assertEquals("'c' 1. sezonun sonlarından biri değil (sonlar: a, b, gizli)", error.message)
        assertEquals(7, error.line)
    }

    @Test
    fun previousEndingWithoutTheLastSeasonPlanOnlyWarns() {
        val plans = { _: String, season: Int -> plan.takeIf { season == 2 } }
        val opener = file("s2/b01", 1, "@eger onceki_son == a -> x\n@git x\n== x\n@bolum_sonu", season = 2)
        val d = StoryValidator(plans, null).validate(listOf(opener))
        assertEquals(emptyList(), d.errors())
        assertTrue(d.any { it.message.contains("sezon-1.md) bulunamadı; onceki_son denetlenmedi") })
    }

    @Test
    fun missingPlanOnlyWarns() {
        val d = StoryValidator({ _, _ -> null }, null).validate(listOf(file("b02", 2, "@son a")))
        assertEquals(emptyList(), d.errors())
        assertTrue(d.any { it.message.contains("sezon planı") })
    }

    @Test
    fun flagsMustBeSetSomewhereBeforeUse() {
        val first = file("b01", 1, "? A -> x [bayrak kutuyu_acti]\n? B -> x\n== x\n@bolum_sonu")
        val second = file("b02", 2, "@eger kutuyu_acti -> x\n@eger kutuyu_ackti -> x\n@son a\n== x\n@son b")
        val messages = validate(first, second, registry = null).map { it.message }
        assertTrue(messages.none { it.contains("'kutuyu_acti' bayrağı") })
        assertTrue(messages.any { it.contains("'kutuyu_ackti' bayrağı bu bölüme kadar hiç açılmıyor") })
    }

    @Test
    fun assetsMissingFromRegistry() {
        val registry = AssetRegistry.parse("| ornek | gorsel | ev | planlandi | |\n| * | muzik | tema | planlandi | |")
        val body = "@sahne ev muzik=tema\nSelin: [foto kapi] bak\n@bolum_sonu"
        val published = validate(file("b01", 1, body), registry = registry)
        assertTrue(published.errors().any { it.message.contains("gorsel 'kapi'") })
        assertTrue(published.none { it.message.contains("'ev'") || it.message.contains("'tema'") })
        val draft = validate(file("b01-taslak", 1, body, draft = true), registry = registry)
        assertEquals(emptyList(), draft.errors())
        assertTrue(draft.any { it.message.contains("gorsel 'kapi'") })
    }

    @Test
    fun assetReferencesCoverEveryKind() {
        val body =
            "@sahne s muzik=m ortam=o\n@telefon_ani r\n@muzik m2\n@ses e\nSelin: [ses v] x\n" +
                "@delil f ipucu=b -> z\n@galeri g d\n@git z\n== z\n@bolum_sonu"
        val refs = AssetRegistry.referencesOf(file("b01", 1, body).episode).map { it.type to it.id }.toSet()
        assertEquals(
            setOf(
                "gorsel" to "s", "muzik" to "m", "ortam" to "o", "oda" to "r", "muzik" to "m2", "efekt" to "e",
                "ses" to "v", "gorsel" to "f", "bolge" to "f/b", "galeri" to "g/d",
            ),
            refs,
        )
    }

    @Test
    fun missingRegistryWarnsOnce() {
        val d = validate(file("b01", 1, "@sahne a\n@bolum_sonu"), registry = null)
        assertEquals(1, d.count { it.message.contains("varlık listesi bulunamadı") })
    }
}
