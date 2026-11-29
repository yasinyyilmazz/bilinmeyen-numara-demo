package com.bilinmeyennumara.platform

import androidx.compose.runtime.Composable

/**
 * Bildirim izni (E8 §8.1). Bildirimlerin zamanlanması ve gönderilmesi F1'de; burada sadece izin istenir.
 */
fun interface NotificationPermission {
    /**
     * Gerekiyorsa telefonun izin penceresini açar ve cevabı bekler. Bildirim gösterilebiliyorsa true döner.
     * Pencere kapatılırsa ya da oyuncu daha önce "bir daha sorma" dediyse false.
     */
    suspend fun request(): Boolean
}

/**
 * Ekranın kullanacağı izin isteyici. Android: pencere başlatıcısı bileşimde kaydedilir (API 33+ POST_NOTIFICATIONS;
 * altında telefonun bu uygulama için bildirim ayarı okunur). iOS: UNUserNotificationCenter. Masaüstü (testler): false.
 */
@Composable
expect fun rememberNotificationPermission(): NotificationPermission
