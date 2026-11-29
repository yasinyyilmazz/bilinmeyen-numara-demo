package com.bilinmeyennumara.platform

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import java.io.File

actual fun ImageBitmap.encodePng(): ByteArray =
    Image.makeFromBitmap(asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)?.bytes ?: error("Görsel PNG'ye çevrilemedi")

/** Masaüstünde (sadece testler) paylaşım menüsü yok: görsel ve metin dosya klasörüne yazılır. */
actual fun PlatformContext.shareImage(png: ByteArray, fileName: String, text: String) {
    val directory = File(filesDirectory())
    File(directory, fileName).writeBytes(png)
    File(directory, "$fileName.txt").writeText(text, Charsets.UTF_8)
}
