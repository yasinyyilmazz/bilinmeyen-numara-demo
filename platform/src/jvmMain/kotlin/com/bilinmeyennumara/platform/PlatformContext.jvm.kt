package com.bilinmeyennumara.platform

import java.io.File

/** Masaüstü (JVM) hedefi sadece testler içindir (arayüz duman testleri, E6); uygulama Android ve iOS'ta çalışır. */
actual abstract class PlatformContext

/** Testlerin bağlamı: dosyalar [directory] klasöründe. */
class JvmPlatformContext(val directory: File) : PlatformContext()

actual fun PlatformContext.filesDirectory(): String {
    val directory = (this as? JvmPlatformContext)?.directory ?: File(System.getProperty("java.io.tmpdir"), "bilinmeyennumara")
    directory.mkdirs()
    return directory.absolutePath
}
