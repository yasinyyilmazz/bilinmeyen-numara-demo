package com.bilinmeyennumara.app.game

import com.bilinmeyennumara.platform.NotificationPermission
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Bildirim izni sorusunun cevabı (E8 §5.5). "Evet": önce telefonun izin penceresi, sonra sonucu gönderir; "Şimdi değil":
 * hemen gönderir. Pencere açıkken gelen ikinci "Evet" yok sayılır: yoksa ilk istek "izin yok" sayılıp yanlış cevap
 * kaydedilirdi. Cevap, düğmeye basıldığı andaki soruya ([promptId]) gider.
 */
internal class NotificationAnswerer(
    private val scope: CoroutineScope,
    private val permission: NotificationPermission,
    private val send: (promptId: Int, enabled: Boolean) -> Unit,
) {
    private var requesting = false

    fun answer(promptId: Int, wantsNotifications: Boolean) {
        if (!wantsNotifications) {
            send(promptId, false)
            return
        }
        if (requesting) return
        requesting = true
        scope.launch {
            try {
                send(promptId, permission.request())
            } finally {
                requesting = false
            }
        }
    }
}
