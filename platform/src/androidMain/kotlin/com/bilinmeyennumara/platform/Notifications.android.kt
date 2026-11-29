package com.bilinmeyennumara.platform

import android.Manifest
import android.app.ActivityManager
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId

actual fun PlatformContext.notificationScheduler(): NotificationScheduler = AndroidNotificationScheduler(applicationContext)

/**
 * AlarmManager ile yerel bildirim (F1). Kesin alarm izni istenmez (setAndAllowWhileIdle): Doze sırasında birkaç dakika
 * sapabilir. Plan cihazda saklanır; telefon yeniden başlayınca ya da uygulama güncellenince [BootReceiver] yeniden kurar.
 */
internal class AndroidNotificationScheduler(private val context: Context) : NotificationScheduler {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val alarms = context.getSystemService(AlarmManager::class.java)

    override fun replaceAll(notifications: List<ScheduledNotification>) {
        stored().forEach { cancel(it) }
        prefs.edit().putString(KEY_PLAN, json.encodeToString(LIST, notifications)).apply()
        notifications.forEach { schedule(it) }
    }

    override fun shownOn(day: String): Int = prefs.getInt(KEY_SHOWN + day, 0)

    /** Saklanan planı yeniden kurar (yeniden başlatmadan sonra); geçmiş zamanlılar atlanır. */
    fun restore(nowMillis: Long) {
        stored().filter { it.atEpochMillis > nowMillis }.forEach { schedule(it) }
    }

    fun recordShown(nowMillis: Long) {
        val key = KEY_SHOWN + dayOf(nowMillis)
        prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply()
    }

    private fun stored(): List<ScheduledNotification> =
        prefs.getString(KEY_PLAN, null)?.let { runCatching { json.decodeFromString(LIST, it) }.getOrNull() }.orEmpty()

    private fun schedule(notification: ScheduledNotification) {
        alarms?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, notification.atEpochMillis, pendingIntent(notification))
    }

    private fun cancel(notification: ScheduledNotification) {
        alarms?.cancel(pendingIntent(notification))
    }

    private fun pendingIntent(notification: ScheduledNotification): PendingIntent {
        val intent =
            Intent(context, NotificationReceiver::class.java)
                .putExtra(NotificationExtras.STORY_ID, notification.storyId)
                .putExtra(EXTRA_TITLE, notification.title)
                .putExtra(EXTRA_BODY, notification.body)
                .putExtra(EXTRA_CHANNEL, notification.channelName)
        return PendingIntent.getBroadcast(
            context,
            notification.storyId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val PREFS = "bildirimler"
        private const val KEY_PLAN = "plan"
        private const val KEY_SHOWN = "gosterilen:"
        internal const val EXTRA_TITLE = "bilinmeyennumara.title"
        internal const val EXTRA_BODY = "bilinmeyennumara.body"
        internal const val EXTRA_CHANNEL = "bilinmeyennumara.channel"
        private val json = Json { ignoreUnknownKeys = true }
        private val LIST = ListSerializer(ScheduledNotification.serializer())

        /** `YYYY-MM-DD`, telefonun saat diliminde. */
        fun dayOf(millis: Long): String = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toString()
    }
}

/**
 * Zamanı gelen bildirimi gösterir (F1). Uygulama ön plandaysa göstermez (oyuncu zaten içeride görür). Android 13 ve
 * üstünde izin yoksa göstermez. Dokununca uygulama açılır ve [NotificationExtras.STORY_ID] sohbeti açılır.
 */
class NotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val story = intent.getStringExtra(NotificationExtras.STORY_ID)
        val channel = intent.getStringExtra(AndroidNotificationScheduler.EXTRA_CHANNEL)
        val texts = if (story != null && channel != null) story to channel else null
        val service = context.getSystemService(NotificationManager::class.java)
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val targets = if (service != null && launch != null) service to launch else null
        val visible = !isInForeground() && canPost(context)
        if (texts == null || targets == null || !visible) return
        val (storyId, channelName) = texts
        val (manager, open) = targets
        manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, channelName, NotificationManager.IMPORTANCE_DEFAULT))
        open.putExtra(NotificationExtras.STORY_ID, storyId)
        open.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentTitle(intent.getStringExtra(AndroidNotificationScheduler.EXTRA_TITLE))
                .setContentText(intent.getStringExtra(AndroidNotificationScheduler.EXTRA_BODY))
                .setContentIntent(PendingIntent.getActivity(context, storyId.hashCode(), open, flags))
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .build()
        // canPost izni denetledi.
        @Suppress("MissingPermission")
        NotificationManagerCompat.from(context).notify(storyId.hashCode(), notification)
        AndroidNotificationScheduler(context.applicationContext).recordShown(System.currentTimeMillis())
    }

    private fun isInForeground(): Boolean {
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    private fun canPost(context: Context): Boolean = when {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> NotificationManagerCompat.from(context).areNotificationsEnabled()
        else -> ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    private companion object {
        const val CHANNEL_ID = "hikayeler"
    }
}

/** Telefon yeniden başlayınca ya da uygulama güncellenince saklanan bildirim planını yeniden kurar (F1). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AndroidNotificationScheduler(context.applicationContext).restore(System.currentTimeMillis())
    }
}
