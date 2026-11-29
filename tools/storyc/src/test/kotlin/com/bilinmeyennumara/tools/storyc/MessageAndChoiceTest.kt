package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.Attachment
import com.bilinmeyennumara.engine.model.ChoiceOption
import com.bilinmeyennumara.engine.model.Condition
import com.bilinmeyennumara.engine.model.Effect
import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.Timeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MessageAndChoiceTest {
    @Test
    fun messagesKeepSpeakerTextAndLine() {
        val nodes = parseOk("@sahne a\nSelin: orada mısın\nSen: buradayım\n@bolum_sonu").episode!!.nodes
        assertEquals(Node.Message(7, "Selin", "orada mısın"), nodes[1])
        assertEquals(Node.Message(8, "Sen", "buradayım"), nodes[2])
    }

    @Test
    fun attachmentsAreParsed() {
        val nodes =
            parseOk("@sahne a\nSelin: [foto kapi_alti] bak\nSelin: [foto bos]\nSelin: [ses s_01] dinle\n@bolum_sonu")
                .episode!!.nodes
        assertEquals(Node.Message(7, "Selin", "bak", Attachment.Photo("kapi_alti")), nodes[1])
        assertEquals(Node.Message(8, "Selin", "", Attachment.Photo("bos")), nodes[2])
        assertEquals(Node.Message(9, "Selin", "dinle", Attachment.Voice("s_01")), nodes[3])
    }

    @Test
    fun voiceMessageNeedsTranscript() {
        assertError(parse("Selin: [ses s_01]"), 6, "yazılı hâli yok")
    }

    @Test
    fun unknownSpeakerIsAnError() {
        assertError(parse("Nermin: merhaba"), 6, "tanımsız karakter: Nermin")
    }

    @Test
    fun asciiCharacterCannotUseTurkishLetters() {
        val header = HEADER + "@karakter Ayla ascii\n"
        parseOk("@sahne a\nAyla: cok korktum abi\n@bolum_sonu", header)
        assertError(parse("Ayla: çok korktum", header), 7, "Türkçe karakter")
    }

    @Test
    fun unmaskedPhoneNumberIsAnError() {
        assertError(parse("Selin: beni ara 05321234567"), 6, "maskesiz telefon")
        parseOk("@sahne a\nSelin: +90 5██ ███ ██ 47\n@bolum_sonu")
    }

    @Test
    fun longMessageIsOnlyAWarning() {
        val result = parseOk("@sahne a\nSelin: ${"a".repeat(201)}\n@bolum_sonu")
        assertTrue(result.diagnostics.any { it.severity == Diagnostic.Severity.WARNING && it.line == 7 })
    }

    @Test
    fun unparseableLineIsAnError() {
        assertError(parse("bu bir mesaj değil"), 6, "anlaşılamayan satır")
    }

    @Test
    fun choiceGroupWithEffectsAndConditions() {
        val body =
            """
            @sahne a
            ? Kimsin? -> kimsin
            ? Yanlış numara. -> kimsin [guven -1]
            ? İnanıyorum. -> kimsin [bayrak inandi] [guven +2] [bayrak -supheci] (eger !supheci)
            == kimsin
            @bolum_sonu
            """
        val choice = parseOk(body).episode!!.nodes[1] as Node.ChoiceGroup
        assertEquals("giris#1", choice.id)
        assertEquals(7, choice.line)
        assertEquals(ChoiceOption("Kimsin?", "kimsin"), choice.options[0])
        assertEquals(listOf(Effect.TrustDelta(-1)), choice.options[1].effects)
        assertEquals(
            ChoiceOption(
                "İnanıyorum.",
                "kimsin",
                listOf(Effect.SetFlag("inandi", true), Effect.TrustDelta(2), Effect.SetFlag("supheci", false)),
                Condition.Flag("supheci", negated = true),
            ),
            choice.options[2],
        )
    }

    @Test
    fun choiceGroupIdsCountPerLabel() {
        val body =
            """
            @sahne a
            ? A -> x
            ? B -> x
            == x
            Selin: bir
            ? C -> y
            ? D -> y
            == y
            Selin: iki
            ? E -> z
            ? F -> z
            == z
            @bolum_sonu
            """
        val ids = parseOk(body).episode!!.nodes.filterIsInstance<Node.ChoiceGroup>().map { it.id }
        assertEquals(listOf("giris#1", "x#1", "y#1"), ids)
    }

    @Test
    fun optionErrors() {
        assertError(parse("? ${"x".repeat(41)} -> a"), 6, "40 karakteri aşıyor")
        assertError(parse("? Hedefi yok"), 6, "seçenek sözdizimi")
        assertError(parse("? Tamam -> a [ucmak +1]"), 6, "bilinmeyen etki")
        assertError(parse("? Tamam -> a (eger guven >> 3)"), 6, "anlaşılamayan koşul")
    }

    @Test
    fun timeoutAttachesToTheNextChoiceGroup() {
        val body = "@sahne a\n@gecikme 3sa -> sessiz\n? A -> sessiz\n? B -> sessiz\n== sessiz\n@bolum_sonu"
        val choice = parseOk(body).episode!!.nodes[1] as Node.ChoiceGroup
        assertEquals(Timeout(3 * 3600, "sessiz"), choice.timeout)
    }

    @Test
    fun timeoutWithoutChoiceGroupIsAnError() {
        assertError(parse("@gecikme 3sa -> x\nSelin: merhaba"), 6, "hemen altında seçim grubu")
        assertError(parse("@gecikme 3sa -> x"), 6, "seçim grubu yok")
        assertError(parse("@gecikme uzun -> x"), 6, "@gecikme sözdizimi")
    }

    @Test
    fun labelsMapToNodeIndexes() {
        val episode = parseOk("@sahne a\n@git b\n== b\nSelin: x\n@bolum_sonu").episode!!
        assertEquals(mapOf("giris" to 0, "b" to 2), episode.labels)
    }

    @Test
    fun labelErrors() {
        assertError(parse("== b\n== b"), 7, "iki kez")
        assertError(parse("== Kotu-Ad"), 6, "geçersiz etiket")
    }
}
