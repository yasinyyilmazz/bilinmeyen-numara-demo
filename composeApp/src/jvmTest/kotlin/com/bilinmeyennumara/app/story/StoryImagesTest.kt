package com.bilinmeyennumara.app.story

import androidx.compose.ui.graphics.ImageBitmap
import com.bilinmeyennumara.platform.encodePng
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Gömülü hikâye görselleri (I2): çözme, önbellek ve olmayan dosya. */
class StoryImagesTest {
    private val png = ImageBitmap(4, 2).encodePng()

    @Test
    fun loadsFromTheStoryFolderAndCaches() = runTest {
        val reads = mutableListOf<String>()
        val images = BundledStoryImages({ path ->
            reads += path
            if (path == "gorsel/gece0312/kapi_alti.webp") png else null
        })
        val image = images.load("gece0312", ImageFolder.IMAGE, "kapi_alti")
        assertEquals(4 to 2, image?.width to image?.height)
        images.load("gece0312", ImageFolder.IMAGE, "kapi_alti")
        assertEquals(listOf("gorsel/gece0312/kapi_alti.webp"), reads, "ikinci yükleme önbellekten")
    }

    @Test
    fun missingImageIsNullAndRemembered() = runTest {
        var reads = 0
        val images = BundledStoryImages({
            reads++
            null
        })
        assertNull(images.load("gece0312", ImageFolder.ROOM, "yok"))
        assertNull(images.load("gece0312", ImageFolder.ROOM, "yok"))
        assertEquals(1, reads)
    }

    @Test
    fun onlyTheLastFewImagesStayInMemory() = runTest {
        val reads = mutableListOf<String>()
        val images = BundledStoryImages({ path ->
            reads += path
            png
        }, capacity = 2)
        listOf("a", "b", "c", "a").forEach { images.load("s", ImageFolder.IMAGE, it) }
        // "a" en eskiydi, "c" gelince çıktı; yeniden okunur.
        assertEquals(listOf("a", "b", "c", "a").map { "gorsel/s/$it.webp" }, reads)
        assertEquals("gorsel/s/x.webp", BundledStoryImages.pathOf("s", ImageFolder.IMAGE, "x"))
    }
}
