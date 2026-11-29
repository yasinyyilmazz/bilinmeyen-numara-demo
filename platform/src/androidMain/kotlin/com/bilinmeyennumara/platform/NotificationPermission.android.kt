package com.bilinmeyennumara.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred

@Composable
actual fun rememberNotificationPermission(): NotificationPermission {
    val context = LocalContext.current
    val pending = remember { PendingAnswer() }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> pending.complete(granted) }
    return remember(context, launcher) {
        NotificationPermission {
            when {
                // Android 12 ve altında çalışma zamanı izni yok: telefonun bu uygulama için bildirim ayarı geçerli.
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> notificationsEnabled(context)

                hasPermission(context) -> true

                else -> pending.await { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }
        }
    }
}

private fun notificationsEnabled(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

private fun hasPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

/**
 * Açık izin penceresinin cevabı. Pencere açıkken gelen ikinci istek yeni pencere açmaz, aynı cevabı bekler
 * (aynı anda tek pencere; ilk istek "izin yok" sayılmaz).
 */
private class PendingAnswer {
    private var deferred: CompletableDeferred<Boolean>? = null

    suspend fun await(open: () -> Unit): Boolean {
        val current = deferred?.takeIf { it.isActive } ?: CompletableDeferred<Boolean>().also {
            deferred = it
            open()
        }
        return current.await()
    }

    fun complete(granted: Boolean) {
        deferred?.complete(granted)
        deferred = null
    }
}
