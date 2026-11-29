package com.bilinmeyennumara.platform

import android.content.Context

actual typealias PlatformContext = Context

actual fun PlatformContext.filesDirectory(): String = filesDir.absolutePath
