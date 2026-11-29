package com.bilinmeyennumara.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.bilinmeyennumara.app.di.appModule
import com.bilinmeyennumara.app.navigation.AppNavHost
import com.bilinmeyennumara.app.notifications.NotificationCoordinator
import com.bilinmeyennumara.app.store.EconomyCoordinator
import com.bilinmeyennumara.app.story.LocalStoryImages
import com.bilinmeyennumara.app.story.StoryImages
import com.bilinmeyennumara.app.theme.BnTheme
import com.bilinmeyennumara.app.ui.design.effectiveFontScale
import com.bilinmeyennumara.app.ui.effects.EffectsPolicy
import com.bilinmeyennumara.app.ui.effects.LocalEffects
import com.bilinmeyennumara.app.ui.effects.LocalHaptics
import com.bilinmeyennumara.data.AppSettings
import com.bilinmeyennumara.data.SettingsRepository
import com.bilinmeyennumara.platform.AudioPlayer
import com.bilinmeyennumara.platform.Haptics
import com.bilinmeyennumara.platform.PlatformContext
import org.koin.compose.KoinApplication
import org.koin.compose.koinInject
import org.koin.dsl.koinConfiguration

/**
 * Uygulamanın kökü: bağımlılıklar (Koin) → tema → ekranlar.
 * @param platformContext platform kabuğunun bağlamı (Android: applicationContext); kayıt dosyasının yerini verir
 * @param showDeveloperTools geliştirme sürümünde true (platform kabuğu söyler): tasarım önizlemesi gibi araçlar görünür.
 */
@Composable
fun App(platformContext: PlatformContext, showDeveloperTools: Boolean = false) {
    KoinApplication(configuration = koinConfiguration { modules(appModule(platformContext, showDeveloperTools)) }) {
        val settings by koinInject<SettingsRepository>().settings.collectAsState(AppSettings())
        // Bildirim planı (F1): uygulama açık kaldıkça kayıt ve ayarlarla güncel.
        val notifications = koinInject<NotificationCoordinator>()
        LaunchedEffect(notifications) { notifications.run() }
        // Cüzdan (H1, F5, H4): kurulum hediyesi, satın almaların cüzdana yazılması, Kulüp haftalık bonusu.
        val economy = koinInject<EconomyCoordinator>()
        LaunchedEffect(economy) { economy.run() }
        val density = LocalDensity.current
        val haptics = koinInject<Haptics>()
        // Ses (F2): uygulama arka plana geçince durur, dönünce sürer.
        val audio = koinInject<AudioPlayer>()
        LifecycleEventEffect(Lifecycle.Event.ON_STOP) { audio.pause() }
        LifecycleEventEffect(Lifecycle.Event.ON_START) { audio.resume() }
        CompositionLocalProvider(
            // Hikâye görselleri (I2): gömülü WebP'ler; görseli olmayan yüzey yer tutucusunu çizer.
            LocalStoryImages provides koinInject<StoryImages>(),
            LocalEffects provides EffectsPolicy(reduce = settings.reduceEffects, vibration = settings.vibration),
            LocalHaptics provides haptics,
            // Yazı boyutu ayarı sistemin yazı boyutunun üstüne uygulanır; toplam ölçek sınırlı (E9 §4).
            LocalDensity provides Density(density.density, effectiveFontScale(density.fontScale, settings.textSize.scale)),
        ) {
            BnTheme(highContrast = settings.highContrast) {
                AppNavHost(developerTools = showDeveloperTools)
            }
        }
    }
}
