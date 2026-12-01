package com.bilinmeyennumara.app.game

import com.bilinmeyennumara.app.analytics.GameAnalytics
import com.bilinmeyennumara.content.EpisodeSource
import com.bilinmeyennumara.data.SaveRepository
import kotlin.time.Clock

/**
 * Oyun oturumunun kullandığı servisler: kayıt, bölümler, bekleme ayarları (oyuncunun ayarlarından, E7), saat;
 * "ilk 10 dakika"nın kuralları (bildirim izni sorusu, E8); ekonomi (atlama yolları, sezon ödülleri, H1–H2); ölçüm (F6);
 * oynatma hızı (yalnız geliştirme sürümünde hızlı test modu, K4).
 */
@Suppress("LongParameterList") // Servislerin taşıyıcısı: Koin kurar, oturum yalnız okur.
class GameServices(
    val saves: SaveRepository,
    val episodes: EpisodeSource,
    val waitSettings: WaitSettingsSource,
    val clock: Clock,
    val onboarding: OnboardingRules,
    val economy: GameEconomy,
    val analytics: GameAnalytics = GameAnalytics.None,
    val playback: PlaybackMode = PlaybackMode.Normal,
)
