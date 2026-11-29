package com.bilinmeyennumara.platform

/** Masaüstü hedefi yalnız testler için: bildirim yok. */
actual fun PlatformContext.notificationScheduler(): NotificationScheduler = object : NotificationScheduler {
    override fun replaceAll(notifications: List<ScheduledNotification>) = Unit

    override fun shownOn(day: String): Int = 0
}
