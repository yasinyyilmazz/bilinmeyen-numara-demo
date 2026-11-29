package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.Condition
import com.bilinmeyennumara.engine.model.EffectKind
import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.Operator
import com.bilinmeyennumara.engine.model.Subject
import com.bilinmeyennumara.engine.model.WaitDuration
import kotlin.test.Test
import kotlin.test.assertEquals

class CommandTest {
    private fun single(command: String, header: String = HEADER): Node = parseOk(command, header).episode!!.nodes.single()

    @Test
    fun flowCommands() {
        assertEquals(Node.Goto(6, "ses"), single("@git ses"))
        assertEquals(Node.EndEpisode(6), single("@bolum_sonu"))
        assertEquals(Node.EndSeason(6, "a"), single("@son a"))
        assertError(parse("@bolum_sonu simdi"), 6, "argüman almaz")
        assertError(parse("@git Ses Yeri"), 6, "geçerli bir kimlik")
    }

    @Test
    fun conditionalJumpWithPrecedence() {
        val node = single("@eger a veya b ve guven >= 6 -> x") as Node.Branch
        assertEquals(
            Condition.Or(
                listOf(
                    Condition.Flag("a"),
                    Condition.And(listOf(Condition.Flag("b"), Condition.Compare(Subject.TRUST, Operator.GE, 6))),
                ),
            ),
            node.condition,
        )
        assertEquals("x", node.target)
        assertEquals(Condition.PreviousEnding("c"), (single("@eger onceki_son == c -> x") as Node.Branch).condition)
        assertError(parse("@eger a ve -> x"), 6, "boş ifade")
        assertError(parse("@eger a"), 6, "@eger sözdizimi")
    }

    @Test
    fun waits() {
        assertEquals(Node.Wait(6, WaitDuration.Relative(300), "Selin yazacak"), single("@bekle 5dk \"Selin yazacak\""))
        assertEquals(Node.Wait(6, WaitDuration.ClockTime(21, 0), "Ayla yazdı"), single("@bekle 21:00 \"Ayla yazdı\""))
        assertError(parse("@bekle 10sn \"kısa\""), 6, "30sn ile 4sa")
        assertError(parse("@bekle 5sa \"uzun\""), 6, "30sn ile 4sa")
        assertError(parse("@bekle 5dk \"\""), 6, "boş")
        assertError(parse("@bekle 5dk \"${"x".repeat(81)}\""), 6, "80 karakteri")
        assertError(parse("@bekle 25:00 \"x\""), 6, "geçersiz süre ya da saat")
        assertError(parse("@bekle 5dk"), 6, "@bekle sözdizimi")
    }

    @Test
    fun pauses() {
        assertEquals(Node.Pause(6, 3), single("@duraklat 3sn"))
        assertError(parse("@duraklat 1dk"), 6, "en fazla 10sn")
        assertError(parse("@duraklat biraz"), 6, "geçersiz süre")
    }

    @Test
    fun sceneMusicSoundAndEffects() {
        assertEquals(Node.Scene(6, "oda", "gerilim", "yagmur"), single("@sahne oda muzik=gerilim ortam=yagmur"))
        assertEquals(Node.Scene(6, "oda"), single("@sahne oda"))
        assertEquals(Node.PhoneMoment(6, "oda_karanlik"), single("@telefon_ani oda_karanlik"))
        assertEquals(Node.Music(6, null), single("@muzik dur"))
        assertEquals(Node.Music(6, "tema"), single("@muzik tema"))
        assertEquals(Node.Sound(6, "kapi"), single("@ses kapi"))
        assertEquals(Node.VisualEffect(6, EffectKind.LIGHT_OFF), single("@efekt isik_soner"))
        assertError(parse("@efekt patlama"), 6, "bilinmeyen efekt")
        assertError(parse("@sahne oda isik=acik"), 6, "bilinmeyen @sahne seçeneği")
        assertError(parse("@sahne"), 6, "görsel kimliği")
    }

    @Test
    fun stateCommands() {
        assertEquals(Node.SetFlag(6, "kutuyu_acti", true), single("@bayrak kutuyu_acti"))
        assertEquals(Node.SetFlag(6, "supheci", false), single("@bayrak -supheci"))
        assertEquals(Node.TrustChange(6, -2), single("@guven -2"))
        assertEquals(Node.BatteryChange(7, -1), single("@sarj -1", HEADER + "@ozellik sarj\n"))
        assertError(parse("@sarj -1"), 6, "@ozellik sarj")
        assertError(parse("@guven 2"), 6, "+n ya da -n")
        assertError(parse("@bayrak Kutu"), 6, "@bayrak sözdizimi")
    }

    @Test
    fun storySpecificMechanics() {
        assertEquals(Node.Evidence(6, "kapi_alti", "sayac", "buldu"), single("@delil kapi_alti ipucu=sayac -> buldu"))
        assertEquals(Node.GalleryChange(6, "kayip_haberi", "liste"), single("@galeri kayip_haberi liste"))
        assertError(parse("@delil kapi_alti sayac"), 6, "@delil sözdizimi")
        assertError(parse("@galeri tek"), 6, "@galeri sözdizimi")
    }

    @Test
    fun unknownCommandIsAnError() {
        assertError(parse("@ucmak"), 6, "bilinmeyen komut")
    }
}
