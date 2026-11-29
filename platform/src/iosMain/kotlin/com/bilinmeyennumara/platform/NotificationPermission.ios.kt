package com.bilinmeyennumara.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.CompletableDeferred
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNUserNotificationCenter

/** Sistem penceresi yalnızca ilk istekte açılır; sonrakilerde iOS kayıtlı cevabı hemen döner. N1'de Mac'te doğrulanacak. */
@Composable
actual fun rememberNotificationPermission(): NotificationPermission = remember {
    NotificationPermission {
        val answer = CompletableDeferred<Boolean>()
        UNUserNotificationCenter.currentNotificationCenter().requestAuthorizationWithOptions(
            UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge,
        ) { granted, _ -> answer.complete(granted) }
        answer.await()
    }
}
