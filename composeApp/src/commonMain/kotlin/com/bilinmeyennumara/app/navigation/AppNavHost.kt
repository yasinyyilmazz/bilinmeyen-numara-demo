package com.bilinmeyennumara.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.bilinmeyennumara.app.analytics.GameAnalytics
import com.bilinmeyennumara.app.analytics.GameEvent
import com.bilinmeyennumara.app.dev.DeveloperTools
import com.bilinmeyennumara.app.dev.rememberDevLaunchApplied
import com.bilinmeyennumara.app.game.QuickMode
import com.bilinmeyennumara.app.story.LocalStoryId
import com.bilinmeyennumara.app.story.StoryCatalog
import com.bilinmeyennumara.app.story.StoryInfo
import com.bilinmeyennumara.app.theme.StoryAccentScope
import com.bilinmeyennumara.app.ui.screens.DesignPreviewScreen
import com.bilinmeyennumara.app.ui.screens.GameNavigation
import com.bilinmeyennumara.app.ui.screens.GameScreen
import com.bilinmeyennumara.app.ui.screens.InboxNavigation
import com.bilinmeyennumara.app.ui.screens.InboxScreen
import com.bilinmeyennumara.platform.LaunchRequests
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/** @param developerTools geliştirme sürümünde true: Ayarlar'da tasarım önizlemesi görünür. */
@Composable
fun AppNavHost(
    navController: NavHostController = rememberNavController(),
    catalog: StoryCatalog = koinInject(),
    developerTools: Boolean = false,
) {
    // Geliştirme sürümü (K4): adb'den gelen istek uygulanmadan gezinme çizilmez (açılış ekranı zaten siyah).
    if (developerTools && !rememberDevLaunchGate(navController, catalog)) return
    val back: () -> Unit = { navController.popBackStack() }
    OpenRequestedStory(navController, catalog)

    NavHost(navController = navController, startDestination = LaunchRoute) {
        composable<LaunchRoute> { LaunchDestinationScreen(navController) }
        composable<InboxRoute> {
            InboxScreen(
                navigation =
                InboxNavigation(
                    onOpenChat = { id -> navController.navigate(GameRoute(id)) },
                    onOpenStore = { navController.navigate(StoreRoute) },
                    onOpenDailyReward = { navController.navigate(DailyRewardRoute) },
                    onOpenEndings = { navController.navigate(EndingsRoute) },
                    onOpenSettings = { navController.navigate(SettingsRoute) },
                ),
            )
        }
        composable<StoryRoute> { entry ->
            WithStory(catalog, entry.toRoute<StoryRoute>().storyId, onMissing = back) { story ->
                StoryCardDestination(story, navController)
            }
        }
        composable<GameRoute> { entry ->
            WithStory(catalog, entry.toRoute<GameRoute>().storyId, onMissing = back) { story ->
                GameScreen(
                    story = story,
                    navigation =
                    GameNavigation(
                        onBack = back,
                        onOpenStoryCard = { navController.navigate(StoryRoute(story.id)) },
                        onOpenStore = { navController.navigate(StoreRoute) },
                        onOpenEndingCard = { season, endingId -> navController.navigate(EndingCardRoute(story.id, season, endingId)) },
                        // Sohbet her zaman mesaj kutusunun üstünde açılır (E8); yoksa yeniden açılır.
                        onOpenInbox = {
                            if (!navController.popBackStack<InboxRoute>(inclusive = false)) navController.navigate(InboxRoute)
                        },
                    ),
                    developerTools = developerTools,
                )
            }
        }
        composable<ArchiveRoute> { entry ->
            WithStory(catalog, entry.toRoute<ArchiveRoute>().storyId, onMissing = back) { story ->
                ArchiveDestination(story, onBack = back)
            }
        }
        composable<EndingCardRoute> { entry ->
            val route = entry.toRoute<EndingCardRoute>()
            WithStory(catalog, route.storyId, onMissing = back) { story -> EndingCardDestination(story, route, onBack = back) }
        }
        composable<EndingsRoute> { EndingsDestination(navController) }
        composable<StoreRoute> { StoreDestination(onBack = back) }
        composable<DailyRewardRoute> { DailyRewardDestination(onBack = back) }
        composable<SettingsRoute> { SettingsDestination(developerTools, navController) }
        composable<DesignPreviewRoute> { DesignPreviewScreen(onBack = back) }
        composable<JumpToEpisodeRoute> { JumpToEpisodeDestination(onBack = back, onOpenChat = navController::openChatOverInbox) }
    }
}

/**
 * adb ile verilen geliştirici isteğini (K4) uygular: hızlı mod, bölüme atlama, sonra sohbet isteği ([LaunchRequests.openStory]:
 * açılış ekranı ya da [OpenRequestedStory] sohbeti bildirimle aynı yoldan açar). İlk istek uygulanana kadar false döner.
 * Uygulama açıkken gelen atlamada önce mesaj kutusuna dönülür ki açık sohbet atlanan kaydın üstüne yazmasın; yine de kesin
 * sonuç için `am start -S` (uygulamayı yeniden başlatır) önerilir. Katalogda olmayan hikâyeye atlanmaz (kayda dokunulmaz).
 */
@Composable
private fun rememberDevLaunchGate(navController: NavHostController, catalog: StoryCatalog): Boolean {
    val tools = koinInject<DeveloperTools>()
    val quick = koinInject<QuickMode>()
    return rememberDevLaunchApplied { launch ->
        launch.quick?.let(quick::set)
        val jump = launch.jump?.takeIf { catalog.find(it.storyId) != null }
        if (jump != null) {
            // Gezinme çizildiyse (uygulama açıkken gelen istek) önce mesaj kutusuna dönülür.
            if (navController.currentDestination != null) navController.popBackStack<InboxRoute>(inclusive = false)
            if (tools.jumpTo(jump)) LaunchRequests.openStory.value = jump.storyId
        }
    }
}

/** Sohbet her zaman mesaj kutusunun üstünde açılır (E8): aradaki ekranlar kapanır, mesaj kutusu yoksa açılır. */
private fun NavHostController.openChatOverInbox(storyId: String) {
    if (!popBackStack<InboxRoute>(inclusive = false)) navigate(InboxRoute)
    navigate(GameRoute(storyId))
}

/** Hikâyeyi katalogdan bulur ve ekranı o hikâyenin vurgu rengiyle çizer. Bilinmeyen kimlikte geri döner. */
@Composable
private fun WithStory(catalog: StoryCatalog, storyId: String, onMissing: () -> Unit, content: @Composable (StoryInfo) -> Unit) {
    val story = catalog.find(storyId)
    if (story == null) {
        LaunchedEffect(storyId) { onMissing() }
        return
    }
    // Hikâyenin rengi ve görselleri (I2) bu ekranların altındaki her bileşene.
    CompositionLocalProvider(LocalStoryId provides story.id) {
        StoryAccentScope(story.accent) { content(story) }
    }
}

/**
 * Uygulama açıkken bildirime dokunuldu (F1): sohbet mesaj kutusunun üstünde açılır. Açılış ekranındayken isteği açılış
 * kendisi alır (LaunchViewModel).
 */
@Composable
private fun OpenRequestedStory(navController: NavHostController, catalog: StoryCatalog, analytics: GameAnalytics = koinInject()) {
    val requested by LaunchRequests.openStory.collectAsState()
    LaunchedEffect(requested) {
        val onLaunch = navController.currentDestination?.hasRoute<LaunchRoute>() ?: true
        if (requested == null || onLaunch) return@LaunchedEffect
        val storyId = LaunchRequests.consumeStory() ?: return@LaunchedEffect
        if (catalog.find(storyId) == null) return@LaunchedEffect
        analytics.log(GameEvent.NotificationOpened(storyId))
        if (!navController.popBackStack<InboxRoute>(inclusive = false)) navController.navigate(InboxRoute)
        navController.navigate(GameRoute(storyId))
    }
}
