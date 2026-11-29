package com.bilinmeyennumara.platform

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import platform.Foundation.NSData
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.create
import platform.Foundation.writeToFile
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.popoverPresentationController

actual fun ImageBitmap.encodePng(): ByteArray =
    Image.makeFromBitmap(asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)?.bytes ?: error("Görsel PNG'ye çevrilemedi")

/** Görsel geçici klasöre [fileName] adıyla yazılır ve dosya olarak paylaşılır (Dosyalar'a kaydederken adı görünsün). */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
actual fun PlatformContext.shareImage(png: ByteArray, fileName: String, text: String) {
    val data = png.usePinned { NSData.create(bytes = it.addressOf(0), length = png.size.toULong()) }
    val path = NSTemporaryDirectory() + fileName
    data.writeToFile(path, atomically = true)
    val controller = UIActivityViewController(activityItems = listOf(NSURL.fileURLWithPath(path), text), applicationActivities = null)
    val root = UIApplication.sharedApplication.keyWindow?.rootViewController ?: return
    // Açık bir pencere varsa onun üstünden sun; iPad'de menü bir görünüme bağlanmalı.
    val presenter = generateSequence(root) { it.presentedViewController }.last()
    controller.popoverPresentationController?.sourceView = presenter.view
    presenter.presentViewController(controller, animated = true, completion = null)
}
