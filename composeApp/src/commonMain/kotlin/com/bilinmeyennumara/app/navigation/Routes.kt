package com.bilinmeyennumara.app.navigation

import kotlinx.serialization.Serializable

/*
 * Uygulamanın ekranları (rapor: "Görsel tasarım ve ekranlar" → Ekran listesi).
 * Rotalar tip güvenlidir; parametreler sadece kimliklerdir, nesne taşınmaz.
 * İlk açılış (E8): başlangıç rotası LaunchRoute karar verir (uyarı, gelen bildirim, doğrudan sohbet ya da mesaj kutusu)
 * ve geri yığınından çıkar. Hangi hikâyenin açılacağı içerikten gelir, koda yazılmaz.
 * Delil ve fotoğraf görüntüleyici rota değil, oyun ekranının üstünde tam ekran (oyunun ViewModel'i orada).
 */

/** Açılış (E8): karar verilene kadar siyah ekran. */
@Serializable
data object LaunchRoute

@Serializable
data object InboxRoute

@Serializable
data class StoryRoute(val storyId: String)

@Serializable
data class GameRoute(val storyId: String)

@Serializable
data class ArchiveRoute(val storyId: String)

@Serializable
data object EndingsRoute

@Serializable
data class EndingCardRoute(val storyId: String, val season: Int, val endingId: String)

@Serializable
data object StoreRoute

@Serializable
data object DailyRewardRoute

@Serializable
data object SettingsRoute

/** Tasarım önizleme (E1): bütün bileşenler tek ekranda. Sadece geliştirme sürümünde Ayarlar'dan açılır. */
@Serializable
data object DesignPreviewRoute

/** Geliştiricinin "Bölüme git" ekranı (K4). Sadece geliştirme sürümünde Ayarlar'dan açılır. */
@Serializable
data object JumpToEpisodeRoute
