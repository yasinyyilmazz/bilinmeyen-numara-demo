package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.BatteryFeature
import com.bilinmeyennumara.engine.model.CharacterDef
import kotlin.test.Test
import kotlin.test.assertEquals

class HeaderTest {
    @Test
    fun validHeaderFillsEpisodeFields() {
        val header = "@hikaye gece0312\n@sezon 2\n@bolum 3\n@baslik Ayak sesleri\n@karakter Selin sahip\n@karakter Ayla ascii\n"
        val episode = parseOk("@sahne a\n@bolum_sonu", header).episode!!
        assertEquals("gece0312", episode.storyId)
        assertEquals(2, episode.season)
        assertEquals(3, episode.episode)
        assertEquals("Ayak sesleri", episode.title)
        assertEquals(listOf(CharacterDef("Selin", owner = true), CharacterDef("Ayla", asciiOnly = true)), episode.characters)
    }

    @Test
    fun missingHeaderFieldsAreReported() {
        val result = parse("Selin: merhaba", header = "@karakter Selin sahip\n")
        assertError(result, 2, "@hikaye eksik")
        assertError(result, 2, "@sezon eksik")
        assertError(result, 2, "@bolum eksik")
        assertError(result, 2, "@baslik eksik")
    }

    @Test
    fun exactlyOneOwnerIsRequired() {
        val noOwner = "@hikaye o\n@sezon 1\n@bolum 1\n@baslik T\n@karakter Selin\n"
        assertError(parse("@sahne a", noOwner), 6, "tam olarak bir karakter 'sahip'")
        val twoOwners = "@hikaye o\n@sezon 1\n@bolum 1\n@baslik T\n@karakter Selin sahip\n@karakter Deniz sahip\n"
        assertError(parse("@sahne a", twoOwners), 7, "(şu an 2)")
    }

    @Test
    fun invalidCharacterDefinitionsAreReported() {
        assertError(parse("", HEADER + "@karakter Sen\n"), 6, "ayrılmış")
        assertError(parse("", HEADER + "@karakter Selin\n"), 6, "iki kez")
        assertError(parse("", HEADER + "@karakter Deniz kotu\n"), 6, "bilinmeyen karakter özelliği")
    }

    @Test
    fun invalidHeaderValuesAreReported() {
        assertError(parse("", "@hikaye Gece-0312\n@sezon 0\n@bolum x\n@baslik T\n@karakter S sahip\n"), 1, "geçersiz hikâye kimliği")
        assertError(parse("", "@hikaye g\n@sezon 0\n@bolum 1\n@baslik T\n@karakter S sahip\n"), 2, "@sezon 1 ya da daha büyük")
        assertError(parse("", "@hikaye g\n@sezon 1\n@bolum 1\n@baslik  \n@karakter S sahip\n"), 4, "@baslik boş")
    }

    @Test
    fun headerCommandAfterBodyIsAnError() {
        assertError(parse("@sahne a\n@karakter Deniz"), 7, "başlık komutu")
    }

    @Test
    fun batteryFeatureIsParsed() {
        val withStart = parseOk("@sahne a\n@sarj -1\n@bolum_sonu", HEADER + "@ozellik sarj baslangic=23\n").episode!!
        assertEquals(BatteryFeature(23), withStart.features.battery)
        val continuing = parseOk("@sahne a\n@bolum_sonu", HEADER + "@ozellik sarj\n").episode!!
        assertEquals(BatteryFeature(null), continuing.features.battery)
        assertError(parse("", HEADER + "@ozellik sarj baslangic=150\n"), 6, "0–100")
        assertError(parse("", HEADER + "@ozellik ucmak\n"), 6, "bilinmeyen özellik")
    }
}
