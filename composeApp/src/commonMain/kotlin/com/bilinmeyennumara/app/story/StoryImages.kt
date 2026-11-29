package com.bilinmeyennumara.app.story

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap

/**
 * Hikâyenin görselleri (I2, docs/tasarim/i2-gorseller.md). Klasör düzeni varlık klasörüyle aynıdır:
 * `files/<klasör>/<hikâye>/<kimlik>.webp` ([ImageFolder]). Görsel yoksa (henüz üretilmedi ya da sunucudan inecek) null:
 * ekran yer tutucuyu çizer.
 */
fun interface StoryImages {
    suspend fun load(storyId: String, folder: String, id: String): ImageBitmap?

    companion object {
        /** Görsel yok (testler, önizlemeler): her yüzey yer tutucusunu çizer. */
        val None: StoryImages = StoryImages { _, _, _ -> null }
    }
}

/** Varlık türünün klasörü (docs/varliklar.md türleri, storyc Packager ile aynı). */
object ImageFolder {
    /** `@sahne` görseli, mesajdaki ve delil fotoğrafı, kapak. */
    const val IMAGE = "gorsel"

    /** Telefon anı odası. */
    const val ROOM = "oda"

    /** Arşiv öğesinin durumu (`öğe/durum`). */
    const val GALLERY = "galeri"

    /** Hikâye kartının kapağı, [IMAGE] klasöründe. */
    const val COVER_ID = "kapak"
}

/** Bir görselin kimliği ve klasörü ([ImageFolder]); fotoğraf görüntüleyici ve delil bunu gösterir. */
data class PhotoRef(val id: String, val folder: String = ImageFolder.IMAGE)

/**
 * Uygulamaya gömülü görseller. Çözülmüş görseller büyüktür (1080×2340 ≈ 10 MB): yalnız son [capacity] görsel bellekte
 * tutulur; olmayan dosya da hatırlanır, her karede yeniden aranmaz.
 *
 * @param read gömülü dosyanın baytları (`files/` altına göre yol); dosya yoksa null
 */
class BundledStoryImages(private val read: suspend (path: String) -> ByteArray?, private val capacity: Int = DEFAULT_CAPACITY) :
    StoryImages {
    private val mutex = Mutex()
    private val cache = LinkedHashMap<String, ImageBitmap?>()

    override suspend fun load(storyId: String, folder: String, id: String): ImageBitmap? {
        val path = pathOf(storyId, folder, id)
        mutex.withLock {
            if (path in cache) return cache.remove(path).also { cache[path] = it }
        }
        val bitmap = read(path)?.let { bytes -> withContext(Dispatchers.Default) { bytes.decodeToImageBitmap() } }
        mutex.withLock {
            cache[path] = bitmap
            while (cache.size > capacity) cache.remove(cache.keys.first())
        }
        return bitmap
    }

    companion object {
        private const val DEFAULT_CAPACITY = 4

        fun pathOf(storyId: String, folder: String, id: String): String = "$folder/$storyId/$id.webp"
    }
}

/** Uygulamanın görsel kaynağı; kökte Koin'den verilir, testlerde [StoryImages.None]. */
val LocalStoryImages = staticCompositionLocalOf { StoryImages.None }

/** Ekranın ait olduğu hikâye (hikâye ekranlarında AppNavHost verir); görseller bu hikâyenin klasöründen yüklenir. */
val LocalStoryId = staticCompositionLocalOf<String?> { null }

/** [folder]/[id] görseli; yüklenene kadar ve yoksa null. */
@Composable
fun rememberStoryImage(folder: String, id: String?, storyId: String? = LocalStoryId.current): ImageBitmap? {
    val images = LocalStoryImages.current
    val image by produceState<ImageBitmap?>(null, images, storyId, folder, id) {
        value = if (storyId != null && id != null) images.load(storyId, folder, id) else null
    }
    return image
}
