package com.bilinmeyennumara.app.game

import com.bilinmeyennumara.data.AppSettings
import com.bilinmeyennumara.engine.play.QuietHours
import com.bilinmeyennumara.engine.play.WaitSettings
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone

/**
 * Oyun oturumu açılırken bekleme ayarları (E7): oyuncunun ayarlarından (sessiz saatler, gerçek saat modu) ve telefonun saat
 * diliminden. Ayar değişince yeni beklemeler, sohbete yeniden girildiğinde yeni ayarla başlar.
 */
fun interface WaitSettingsSource {
    suspend fun current(): WaitSettings
}

/** Başlangıç ve bitiş aynı saatse sessiz saat yok sayılır. */
fun AppSettings.waitSettings(timeZone: TimeZone): WaitSettings = WaitSettings(
    timeZone = timeZone,
    quietHours =
    if (quietHours && quietStartHour != quietEndHour) {
        QuietHours(LocalTime(quietStartHour, 0), LocalTime(quietEndHour, 0))
    } else {
        null
    },
    realTimeMode = realTimeMode,
)
