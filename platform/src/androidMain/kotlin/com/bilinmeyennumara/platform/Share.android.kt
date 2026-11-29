package com.bilinmeyennumara.platform

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File

actual fun ImageBitmap.encodePng(): ByteArray = ByteArrayOutputStream().use { out ->
    asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, out)
    out.toByteArray()
}

/**
 * Görsel önbellekteki `paylasim/` klasörüne yazılır ve FileProvider (`<paket>.paylasim`, androidApp manifest'i) ile
 * sadece seçilen uygulamaya okuma izniyle verilir. Aynı dosya adı her paylaşımda üzerine yazılır.
 */
actual fun PlatformContext.shareImage(png: ByteArray, fileName: String, text: String) {
    val directory = File(cacheDir, SHARE_DIRECTORY).apply { mkdirs() }
    val file = File(directory, fileName).apply { writeBytes(png) }
    val uri = FileProvider.getUriForFile(this, packageName + SHARE_AUTHORITY_SUFFIX, file)
    val send =
        Intent(Intent.ACTION_SEND).apply {
            type = PNG_MIME_TYPE
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text)
            // Seçicinin önizlemesi ve seçilen uygulama dosyayı okuyabilsin.
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private const val PNG_QUALITY = 100
private const val PNG_MIME_TYPE = "image/png"
private const val SHARE_DIRECTORY = "paylasim"

/** androidApp/src/main/AndroidManifest.xml'deki FileProvider'ın yetkisi: `<paket adı>.paylasim`. */
private const val SHARE_AUTHORITY_SUFFIX = ".paylasim"
