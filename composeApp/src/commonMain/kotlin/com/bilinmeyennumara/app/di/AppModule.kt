package com.bilinmeyennumara.app.di

import com.bilinmeyennumara.app.analytics.GameAnalytics
import com.bilinmeyennumara.app.analytics.GameEvent
import com.bilinmeyennumara.app.audio.AudioFiles
import com.bilinmeyennumara.app.audio.BundledAudioFiles
import com.bilinmeyennumara.app.audio.GameAudio
import com.bilinmeyennumara.app.dev.DeveloperTools
import com.bilinmeyennumara.app.game.GameEconomy
import com.bilinmeyennumara.app.game.GameServices
import com.bilinmeyennumara.app.game.GameViewModel
import com.bilinmeyennumara.app.game.OnboardingRules
import com.bilinmeyennumara.app.game.PlaybackMode
import com.bilinmeyennumara.app.game.QuickMode
import com.bilinmeyennumara.app.game.QuickPlayback
import com.bilinmeyennumara.app.game.Today
import com.bilinmeyennumara.app.game.WaitSettingsSource
import com.bilinmeyennumara.app.game.waitSettings
import com.bilinmeyennumara.app.inbox.InboxViewModel
import com.bilinmeyennumara.app.launch.LaunchViewModel
import com.bilinmeyennumara.app.notifications.NotificationCoordinator
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.review.ReviewPolicy
import com.bilinmeyennumara.app.store.DailyRewards
import com.bilinmeyennumara.app.store.EconomyCoordinator
import com.bilinmeyennumara.app.store.EconomyDailyRewards
import com.bilinmeyennumara.app.store.EconomyKeyWallet
import com.bilinmeyennumara.app.store.ImageSharer
import com.bilinmeyennumara.app.store.Purchases
import com.bilinmeyennumara.app.store.StoreCatalog
import com.bilinmeyennumara.app.store.StorePurchases
import com.bilinmeyennumara.app.story.ArchiveViewModel
import com.bilinmeyennumara.app.story.BuiltInStoryCatalog
import com.bilinmeyennumara.app.story.BundledStoryImages
import com.bilinmeyennumara.app.story.EndingCardViewModel
import com.bilinmeyennumara.app.story.EndingsViewModel
import com.bilinmeyennumara.app.story.StoryCardViewModel
import com.bilinmeyennumara.app.story.StoryCatalog
import com.bilinmeyennumara.app.story.StoryImages
import com.bilinmeyennumara.app.ui.effects.TiltSource
import com.bilinmeyennumara.content.BundledEpisodeSource
import com.bilinmeyennumara.content.EpisodeSource
import com.bilinmeyennumara.data.EconomyRepository
import com.bilinmeyennumara.data.EconomyStorage
import com.bilinmeyennumara.data.KeyWallet
import com.bilinmeyennumara.data.SaveRepository
import com.bilinmeyennumara.data.SaveStorage
import com.bilinmeyennumara.data.SettingsRepository
import com.bilinmeyennumara.data.SettingsStorage
import com.bilinmeyennumara.engine.economy.EconomyRules
import com.bilinmeyennumara.platform.AdConsent
import com.bilinmeyennumara.platform.AudioPlayer
import com.bilinmeyennumara.platform.Haptics
import com.bilinmeyennumara.platform.NotificationScheduler
import com.bilinmeyennumara.platform.PlatformContext
import com.bilinmeyennumara.platform.RewardedAds
import com.bilinmeyennumara.platform.StoreBilling
import com.bilinmeyennumara.platform.adConsent
import com.bilinmeyennumara.platform.analytics
import com.bilinmeyennumara.platform.audioPlayer
import com.bilinmeyennumara.platform.crashReporter
import com.bilinmeyennumara.platform.filesDirectory
import com.bilinmeyennumara.platform.haptics
import com.bilinmeyennumara.platform.notificationScheduler
import com.bilinmeyennumara.platform.rewardedAds
import com.bilinmeyennumara.platform.shareImage
import com.bilinmeyennumara.platform.storeBilling
import com.bilinmeyennumara.platform.storeReview
import com.bilinmeyennumara.platform.tilt
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.MissingResourceException
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import kotlin.time.Clock

/**
 * Uygulama genelindeki bağımlılıklar. Yeni servisler (içerik indirme, ekonomi, bildirim) ilgili adımlarda buraya eklenir.
 * @param developerTools geliştirme sürümünde true: test hikâyesi mesaj kutusunda görünür, hızlı test modu (K4) kullanılabilir
 */
fun appModule(platformContext: PlatformContext, developerTools: Boolean = false): Module = module {
    single<StoryCatalog> { BuiltInStoryCatalog(includeTestStory = developerTools) }
    single<Clock> { Clock.System }
    // Süreçte tek DataStore: Koin yeniden kurulsa da aynı depo döner.
    single<SaveRepository> { SaveStorage.repository(platformContext.filesDirectory()) }
    single<SettingsRepository> { SettingsStorage.repository(platformContext.filesDirectory()) }
    single<TiltSource> { TiltSource { platformContext.tilt() } }
    // Titreşim (F3): ayar ortak tarafta (GameHaptics) uygulanır.
    single<Haptics> { platformContext.haptics() }
    // Ses (F2): tek oynatıcı; ayarlar ortak tarafta (GameAudio) uygulanır.
    single<AudioPlayer> { platformContext.audioPlayer() }
    single<AudioFiles> { BundledAudioFiles() }
    single { GameAudio(get(), get()) }
    // Ekonomi kaydı: ücretsiz atlama hakları (E8), anahtar cüzdanı (H1), reklam sayacı (F4), günlük seri (H3).
    single<EconomyRepository> { EconomyStorage.repository(platformContext.filesDirectory()) }
    single<KeyWallet> { EconomyKeyWallet(get()) }
    // Oyuncunun yerel günü: reklam sayacı, günlük ödül, Kulüp haftası.
    single<Today> { Today { get<Clock>().now().toLocalDateTime(TimeZone.currentSystemDefault()).date } }
    // Ödüllü reklam ve onay penceresi (F4), mağaza (F5).
    single<RewardedAds> { platformContext.rewardedAds() }
    single<AdConsent> { platformContext.adConsent() }
    single<StoreBilling> { platformContext.storeBilling() }
    single { EconomyCoordinator(get(), get(), get(), get(), get(), get()) }
    // Ölçüm ve çökme raporu (F6): google-services.json yoksa sessiz.
    single { GameAnalytics(platformContext.analytics(), platformContext.crashReporter()) }
    // Değerlendirme penceresi (F7).
    single { ReviewPolicy(get(), get(), platformContext.storeReview()) }
    // Yerel bildirimler (F1): plan uygulama açıkken güncel tutulur, zamanlayıcı kapalıyken yürütür.
    single<NotificationScheduler> { platformContext.notificationScheduler() }
    single { NotificationCoordinator(get(), get(), get(), get(), get(), get()) }
    // Uygulamaya gömülü bölümler; sunucudan indirme G'de.
    single<EpisodeSource> { BundledEpisodeSource(::readBundledFile) }
    // Hikâye görselleri (I2): ilk bölümlerinki gömülü; kalanı sunucudan indirme G7'de aynı arayüzle.
    single<StoryImages> { BundledStoryImages(::readBundledFile) }
    // Bekleme ayarları oyuncunun ayarlarından (sessiz saatler, gerçek saat modu) ve telefonun saat diliminden.
    single { WaitSettingsSource { get<SettingsRepository>().settings.first().waitSettings(TimeZone.currentSystemDefault()) } }
    // Ekonominin sayıları; Remote Config (G) gelince oradan.
    single { EconomyRules() }
    // Satın alma (F5, RevenueCat) ve günlük ödül serisi (H3).
    single<Purchases> {
        val analytics = get<GameAnalytics>()
        StorePurchases(get()) { id ->
            analytics.log(if (id in StoreCatalog.subscriptionIds) GameEvent.SubscriptionStart(id) else GameEvent.Purchase(id))
        }
    }
    single<DailyRewards> { EconomyDailyRewards(get(), get(), get(), get()) }
    single<ImageSharer> { ImageSharer { png, fileName, text -> platformContext.shareImage(png, fileName, text) } }
    single { DeveloperTools(get(), get()) }
    // Hızlı test modu (K4): anahtar yalnız bellekte; yayın sürümünde oynatma her zaman normal hızda.
    single { QuickMode() }
    single<PlaybackMode> { if (developerTools) QuickPlayback(get()) else PlaybackMode.Normal }
    viewModel { LaunchViewModel(get(), get(), get(), get(), get()) }
    viewModel { InboxViewModel(get(), get(), get(), get()) }
    single { OnboardingRules(get(), get()) }
    single { GameEconomy(get(), get(), get(), get()) }
    single { GameServices(get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { (storyId: String) -> GameViewModel(storyId, get()) }
    viewModel { (storyId: String) -> StoryCardViewModel(storyId, get(), get()) }
    viewModel { (storyId: String) -> ArchiveViewModel(storyId, get(), get()) }
    viewModel { EndingsViewModel(get(), get(), get()) }
    viewModel { (storyId: String, season: Int, endingId: String) -> EndingCardViewModel(storyId, season, endingId, get(), get()) }
}

/**
 * Uygulamaya gömülü dosya (`composeResources/files/...`); yoksa null. Dosyanın olmaması hata değildir:
 * bölüm henüz yayında değil demektir (BundledEpisodeSource null'ı "yakında" olarak gösterir).
 */
@Suppress("SwallowedException")
private suspend fun readBundledFile(path: String): ByteArray? = try {
    Res.readBytes("files/$path")
} catch (e: MissingResourceException) {
    null
}
