package com.bilinmeyennumara.app.notifications

import com.bilinmeyennumara.engine.play.WaitSettings
import com.bilinmeyennumara.engine.play.WaitTimer
import com.bilinmeyennumara.engine.save.PlayerSave
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * Bildirim kuralları (rapor, Riskler: oyuncu bildirimleri kapatmasın): günde en fazla [maxPerDay] bildirim; bir seferde
 * en fazla [maxScheduled] planlanır (iOS bekleyen sınırı 64; rapor: en yakınlar planlanır, açılışta yenilenir).
 */
data class NotificationRules(val maxPerDay: Int = 4, val maxScheduled: Int = 32)

/** Bir hikâyenin bildirim metni: başlık hikâyenin adı, metin "<sahip> yazdı". */
data class NotificationText(val title: String, val body: String)

/**
 * Planın bağlamı: bildirimler açık mı, bekleme ayarları (saat dilimi, sessiz saatler), bugün gösterilmiş bildirim sayısı,
 * sınırlar.
 */
data class NotificationContext(
    val enabled: Boolean,
    val waitSettings: WaitSettings,
    val shownToday: Int,
    val rules: NotificationRules = NotificationRules(),
)

/** Planlanan bildirim (F1). */
data class PlannedNotification(val storyId: String, val atEpochMillis: Long, val text: NotificationText)

/**
 * Süren her beklemenin bildirimi (F1, saf). Zaman [WaitTimer.notificationAt]: sessiz saatte sabaha kayar, gerçek saat
 * modunda saate bağlı bekleme kaymaz. Günde en fazla [NotificationRules.maxPerDay]: bugün gösterilmiş olanlar
 * ([NotificationContext.shownToday]) düşülür, fazlası planlanmaz (oyuncu uygulamayı açınca görür). Metni olmayan hikâye
 * atlanır.
 *
 * @param texts hikâye → bildirim metni (uygulama hazırlar; sahibin adı bölümden)
 */
fun planNotifications(
    save: PlayerSave,
    nowMillis: Long,
    texts: Map<String, NotificationText>,
    context: NotificationContext,
): List<PlannedNotification> {
    if (!context.enabled) return emptyList()
    val waitSettings = context.waitSettings
    val rules = context.rules
    val shownToday = context.shownToday
    val timer = WaitTimer(waitSettings)
    val today = dayOf(nowMillis, waitSettings)
    val perDay = mutableMapOf(today to shownToday)
    return save.stories
        .mapNotNull { (storyId, progress) ->
            val wait = progress.pendingWait?.takeUnless { it.isOver(nowMillis) } ?: return@mapNotNull null
            val text = texts[storyId] ?: return@mapNotNull null
            PlannedNotification(storyId, timer.notificationAt(wait), text)
        }.sortedBy { it.atEpochMillis }
        .filter { planned ->
            val day = dayOf(planned.atEpochMillis, waitSettings)
            val count = perDay[day] ?: 0
            (count < rules.maxPerDay).also { allowed -> if (allowed) perDay[day] = count + 1 }
        }.take(rules.maxScheduled)
}

private fun dayOf(millis: Long, settings: WaitSettings): LocalDate =
    Instant.fromEpochMilliseconds(millis).toLocalDateTime(settings.timeZone).date
