package com.bilinmeyennumara.app

import androidx.compose.ui.window.ComposeUIViewController
import com.bilinmeyennumara.platform.IosPlatformContext

/** iOS giriş noktası. Xcode projesi (iosApp/) Faz 13'te (N1) Mac üzerinde eklenecek. */
@Suppress("FunctionName", "ktlint:standard:function-naming")
fun MainViewController() = ComposeUIViewController { App(platformContext = IosPlatformContext) }
