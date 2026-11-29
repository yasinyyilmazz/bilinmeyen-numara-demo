package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.Region
import com.bilinmeyennumara.engine.model.StoryJson
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Telefon anı odasının kapı aralığı varlık listesinden hikâye dizinine taşınır (I2, format 4). */
class RoomDoorTest {
    private val root: File = Files.createTempDirectory("kapi").toFile()

    @AfterTest
    fun cleanUp() {
        root.deleteRecursively()
    }

    @Test
    fun registryReadsTheDoorOfARoom() {
        val registry = AssetRegistry.parse(
            "| ornek | oda | karanlik | uretildi | kapi=0.93,0.34,0.055,0.46 |\n| ornek | oda | bos | planlandi | |",
        )
        assertEquals(Region(0.93f, 0.34f, 0.055f, 0.46f), registry.door("ornek", "karanlik"))
        assertNull(registry.door("ornek", "bos"))
    }

    @Test
    fun indexListsTheDoorsOfRoomsUsedByPublishedEpisodes() {
        val stories = File(root, "stories/ornek/s1").apply { mkdirs() }
        File(stories, "b01.numara").writeText(
            "@hikaye ornek\n@sezon 1\n@bolum 1\n@baslik T\n@karakter Selin sahip\n@sahne sahne\n" +
                "Selin: bak\n@telefon_ani karanlik\nSelin: ışık\n@sahne sahne\n@bolum_sonu\n",
            Charsets.UTF_8,
        )
        val registry =
            File(root, "varliklar.md").apply {
                writeText(
                    "| ornek | gorsel | sahne | uretildi | |\n| ornek | oda | karanlik | uretildi | kapi=0.93,0.34,0.055,0.46 |\n" +
                        "| ornek | oda | kullanilmayan | uretildi | kapi=0.1,0.1,0.1,0.1 |\n",
                    Charsets.UTF_8,
                )
            }
        val summary = StoryCompiler(File(root, "stories"), File(root, "cikti"), registryFile = registry).compileAll()
        assertEquals(emptyList(), summary.diagnostics.filter { it.severity == Diagnostic.Severity.ERROR })
        val index = StoryJson.decodeIndex(File(root, "cikti/ornek/${StoryCompiler.INDEX_FILE}").readText(Charsets.UTF_8))
        // Yalnız yayındaki bölümlerin kullandığı oda dizine girer.
        assertEquals(mapOf("karanlik" to Region(0.93f, 0.34f, 0.055f, 0.46f)), index.doors)
    }
}
