package com.bilinmeyennumara.platform

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask

actual abstract class PlatformContext

/** iOS'ta uygulamanın tek bağlam nesnesi. */
object IosPlatformContext : PlatformContext()

/** iOS'ta uygulama verisi "Application Support" klasöründe tutulur (kullanıcının Dosyalar uygulamasında görünmez). */
@OptIn(ExperimentalForeignApi::class)
actual fun PlatformContext.filesDirectory(): String {
    val base = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first() as String
    NSFileManager.defaultManager.createDirectoryAtPath(base, withIntermediateDirectories = true, attributes = null, error = null)
    return base
}
