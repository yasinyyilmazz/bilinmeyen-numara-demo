package com.bilinmeyennumara.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable

/**
 * Zamanı gelince gösterilecek bir yerel bildirim (F1). Metinler uygulama açıkken hazırlanır: alıcı, uygulama kapalıyken
 * Compose Resources'a ihtiyaç duymadan gösterir.
 *
 * @param storyId dokununca açılacak sohbet
 * @param channelName Android bildirim kanalının görünen adı ("Hikâyeler")
 */
@Serializable
data class ScheduledNotification(
    val storyId: String,
    val atEpochMillis: Long,
    val title: String,
    val body: String,
    val channelName: String,
)

/**
 * Yerel bildirim zamanlayıcısı (F1). Uygulama her açıldığında ve kayıt değiştiğinde plan baştan verilir ([replaceAll]):
 * eski planlar kaldırılır. Android: AlarmManager + alıcı; yeniden başlatmada plan yeniden kurulur. iOS: N1.
 */
interface NotificationScheduler {
    fun replaceAll(notifications: List<ScheduledNotification>)

    /** [day] (`YYYY-MM-DD`, telefonun saat dilimi) gününde gösterilmiş bildirim sayısı: günde en fazla 4 kuralı için. */
    fun shownOn(day: String): Int
}

expect fun PlatformContext.notificationScheduler(): NotificationScheduler

/**
 * Uygulamanın dışından gelen açma istekleri: bildirime dokununca açılacak sohbet (F1). Android `MainActivity` yazar,
 * açılış ve gezinme okuyup [consumeStory] ile temizler.
 */
object LaunchRequests {
    val openStory = MutableStateFlow<String?>(null)

    /** Bekleyen isteği alır ve temizler; yoksa null. */
    fun consumeStory(): String? = openStory.value.also { openStory.value = null }
}

/** Bildirim niyetindeki (intent) ek alan adları. */
object NotificationExtras {
    const val STORY_ID = "bilinmeyennumara.storyId"
}
