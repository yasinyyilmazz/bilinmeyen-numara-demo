package com.bilinmeyennumara.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.navigation.NavHostController
import com.bilinmeyennumara.app.analytics.GameAnalytics
import com.bilinmeyennumara.app.analytics.GameEvent
import com.bilinmeyennumara.app.dev.DeveloperActions
import com.bilinmeyennumara.app.dev.DeveloperTools
import com.bilinmeyennumara.app.dev.JumpStory
import com.bilinmeyennumara.app.game.QuickMode
import com.bilinmeyennumara.app.review.ReviewPolicy
import com.bilinmeyennumara.app.store.DailyCalendar
import com.bilinmeyennumara.app.store.DailyRewards
import com.bilinmeyennumara.app.store.ImageSharer
import com.bilinmeyennumara.app.store.Purchases
import com.bilinmeyennumara.app.store.StoreState
import com.bilinmeyennumara.app.store.starterOfferActive
import com.bilinmeyennumara.app.story.EndingCardViewModel
import com.bilinmeyennumara.app.story.StoryCatalog
import com.bilinmeyennumara.app.story.StoryInfo
import com.bilinmeyennumara.app.story.indexOrNull
import com.bilinmeyennumara.app.ui.screens.DailyRewardScreen
import com.bilinmeyennumara.app.ui.screens.EndingCardScreen
import com.bilinmeyennumara.app.ui.screens.JumpToEpisodeScreen
import com.bilinmeyennumara.app.ui.screens.SettingsExtras
import com.bilinmeyennumara.app.ui.screens.SettingsScreen
import com.bilinmeyennumara.app.ui.screens.StoreNote
import com.bilinmeyennumara.app.ui.screens.StoreScreen
import com.bilinmeyennumara.content.EpisodeSource
import com.bilinmeyennumara.data.AppSettings
import com.bilinmeyennumara.data.EconomyRepository
import com.bilinmeyennumara.data.EconomyState
import com.bilinmeyennumara.data.KeyWallet
import com.bilinmeyennumara.data.SettingsRepository
import com.bilinmeyennumara.engine.economy.EconomyRules
import com.bilinmeyennumara.platform.AdConsent
import com.bilinmeyennumara.platform.encodePng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Clock

/*
 * Mağaza, günlük ödül, ayarlar ve son kartı (E7) rotaları: servisleri bağlar, ekranlar durumsuzdur (duman testleri).
 */

@Composable
internal fun StoreDestination(onBack: () -> Unit) {
    val purchases = koinInject<Purchases>()
    // Mağaza görüldü: değerlendirme penceresi 10 dakika istenmez (F7).
    val review = koinInject<ReviewPolicy>()
    LaunchedEffect(review) { review.negativeMoment() }
    val state by rememberStoreState(purchases).collectAsState(StoreState(keys = 0, prices = emptyMap(), clubActive = false))
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf<StoreNote?>(null) }
    StoreScreen(
        state = state,
        onBack = onBack,
        onBuy = { id -> scope.launch { note = StoreNote.after(purchases.buy(id), restore = false, previous = note) } },
        onRestore = { scope.launch { note = StoreNote.after(purchases.restore(), restore = true, previous = note) } },
        note = note,
    )
}

/** Mağazanın durumu: bakiye, fiyatlar, Kulüp, başlangıç paketi (H5: kurulumdan sonraki 48 saat, alınmadıysa). */
@Composable
private fun rememberStoreState(purchases: Purchases): Flow<StoreState> {
    val wallet = koinInject<KeyWallet>()
    val economy = koinInject<EconomyRepository>()
    val rules = koinInject<EconomyRules>()
    val clock = koinInject<Clock>()
    return remember(purchases, wallet, economy) {
        val installed = economy.state.map<EconomyState, Long?> { it.installedAtMillis }.catch { emit(null) }
        val starter =
            combine(installed, purchases.purchased) { at, bought ->
                starterOfferActive(at, clock.now().toEpochMilliseconds(), bought, rules)
            }
        combine(wallet.balance, purchases.prices, purchases.clubActive, starter) { keys, prices, club, offer ->
            StoreState(keys, prices, club, starterOffer = offer)
        }
    }
}

@Composable
internal fun DailyRewardDestination(onBack: () -> Unit) {
    val rewards = koinInject<DailyRewards>()
    val calendar by rewards.calendar.collectAsState(DailyCalendar(today = 1, claimedToday = false, claimable = false))
    val scope = rememberCoroutineScope()
    DailyRewardScreen(
        calendar = calendar,
        rewards = koinInject<EconomyRules>().dailyRewards,
        onBack = onBack,
        onClaim = { scope.launch { rewards.claim() } },
    )
}

/**
 * Ayarlar; geliştirme sürümünde geliştirici araçlarıyla (tasarım önizleme, örnek kayıt, kaydı sıfırlama, hızlı test modu,
 * bölüme git).
 */
@Composable
internal fun SettingsDestination(developerTools: Boolean, navController: NavHostController) {
    val tools = if (developerTools) koinInject<DeveloperTools>() else null
    val quick = if (developerTools) koinInject<QuickMode>() else null
    val quickOn = quick?.enabled?.collectAsState()?.value ?: false
    val repository = koinInject<SettingsRepository>()
    val settings by repository.settings.collectAsState(AppSettings())
    val scope = rememberCoroutineScope()
    val consent = koinInject<AdConsent>()
    val analytics = koinInject<GameAnalytics>()
    val privacyRequired by consent.privacyOptionsRequired.collectAsState()
    SettingsScreen(
        settings = settings,
        onChange = { change -> scope.launch { repository.update(change) } },
        onBack = { navController.popBackStack() },
        developer =
        tools?.let {
            DeveloperActions(
                onDesignPreview = { navController.navigate(DesignPreviewRoute) },
                onLoadSample = { scope.launch { it.loadSample() } },
                onReset = { scope.launch { it.reset() } },
                quickMode = quickOn,
                onQuickMode = { on -> quick?.set(on) },
                onJumpToEpisode = { navController.navigate(JumpToEpisodeRoute) },
            )
        },
        extras =
        SettingsExtras(
            onPrivacyOptions = consent::showPrivacyOptions.takeIf { privacyRequired },
            onPermission = { granted -> analytics.log(GameEvent.NotificationPermission(granted)) },
        ),
    )
}

/**
 * Geliştiricinin "Bölüme git"i (K4): hikâyeler katalogdan, bölümleri hikâye dizininden. Onaylanan bölüme atlanınca o sohbet
 * açılır ([onOpenChat]).
 */
@Composable
internal fun JumpToEpisodeDestination(onBack: () -> Unit, onOpenChat: (storyId: String) -> Unit) {
    val tools = koinInject<DeveloperTools>()
    val catalog = koinInject<StoryCatalog>()
    val episodes = koinInject<EpisodeSource>()
    val stories by produceState(emptyList<JumpStory>(), catalog, episodes) {
        value = catalog.all().map { JumpStory(it.id, it.title, episodes.indexOrNull(it.id)?.seasons.orEmpty()) }
    }
    val scope = rememberCoroutineScope()
    JumpToEpisodeScreen(
        stories = stories,
        onBack = onBack,
        onJump = { jump -> scope.launch { if (tools.jumpTo(jump)) onOpenChat(jump.storyId) } },
    )
}

/** Son kartı: kart görseli PNG'ye arka planda çevrilir, paylaşım menüsü ana iş parçacığında açılır. */
@Composable
internal fun EndingCardDestination(story: StoryInfo, route: EndingCardRoute, onBack: () -> Unit) {
    val viewModel =
        koinViewModel<EndingCardViewModel>(key = "son-${story.id}-${route.season}-${route.endingId}") {
            parametersOf(story.id, route.season, route.endingId)
        }
    val state by viewModel.state.collectAsState()
    val sharer = koinInject<ImageSharer>()
    val scope = rememberCoroutineScope()
    // Sezon finalinin son kartı: tek olumlu an; koşullar uygunsa değerlendirme penceresi (F7).
    val review = koinInject<ReviewPolicy>()
    LaunchedEffect(review) { review.seasonFinaleShown() }
    EndingCardScreen(
        story = story,
        state = state,
        onBack = onBack,
        onShare = { image, text ->
            scope.launch {
                val png = withContext(Dispatchers.Default) { image.encodePng() }
                sharer.share(png, "son-karti-${story.id}-${route.season}-${route.endingId}.png", text)
            }
        },
    )
}
