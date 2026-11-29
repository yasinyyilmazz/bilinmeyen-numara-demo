package com.bilinmeyennumara.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** Masaüstü hedefi sadece arayüz duman testleri için: bildirim yok. */
@Composable
actual fun rememberNotificationPermission(): NotificationPermission = remember { NotificationPermission { false } }
