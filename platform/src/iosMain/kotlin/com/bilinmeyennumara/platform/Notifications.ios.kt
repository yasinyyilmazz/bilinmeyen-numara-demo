package com.bilinmeyennumara.platform

import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSCalendarUnitHour
import platform.Foundation.NSCalendarUnitMinute
import platform.Foundation.NSCalendarUnitMonth
import platform.Foundation.NSCalendarUnitSecond
import platform.Foundation.NSCalendarUnitYear
import platform.Foundation.NSDate
import platform.Foundation.NSUserDefaults
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNUserNotificationCenter

actual fun PlatformContext.notificationScheduler(): NotificationScheduler = IosNotificationScheduler

/**
 * iOS yerel bildirimleri (F1): UNUserNotificationCenter; bekleyen bildirim sınırı 64 (planlayıcı 32'de keser).
 * N1'de Mac'te derlenip doğrulanacak.
 */
private object IosNotificationScheduler : NotificationScheduler {
    private const val PREFIX = "bn-"
    private const val MILLIS_PER_SECOND = 1000.0

    override fun replaceAll(notifications: List<ScheduledNotification>) {
        val center = UNUserNotificationCenter.currentNotificationCenter()
        center.removeAllPendingNotificationRequests()
        notifications.forEach { n ->
            val content =
                UNMutableNotificationContent().apply {
                    setTitle(n.title)
                    setBody(n.body)
                    setUserInfo(mapOf(NotificationExtras.STORY_ID to n.storyId))
                }
            val date = NSDate.dateWithTimeIntervalSince1970(n.atEpochMillis / MILLIS_PER_SECOND)
            val units =
                NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay or NSCalendarUnitHour or NSCalendarUnitMinute or
                    NSCalendarUnitSecond
            val components = NSCalendar.currentCalendar.components(units, fromDate = date)
            val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(components, repeats = false)
            center.addNotificationRequest(UNNotificationRequest.requestWithIdentifier(PREFIX + n.storyId, content, trigger), null)
        }
    }

    override fun shownOn(day: String): Int = NSUserDefaults.standardUserDefaults.integerForKey("gosterilen:$day").toInt()
}
