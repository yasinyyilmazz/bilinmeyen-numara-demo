package com.bilinmeyennumara.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.toRoute
import com.bilinmeyennumara.app.story.ArchiveViewModel
import com.bilinmeyennumara.app.story.EndingsViewModel
import com.bilinmeyennumara.app.story.StoryCardActions
import com.bilinmeyennumara.app.story.StoryCardViewModel
import com.bilinmeyennumara.app.story.StoryInfo
import com.bilinmeyennumara.app.ui.screens.ArchiveScreen
import com.bilinmeyennumara.app.ui.screens.EndingsScreen
import com.bilinmeyennumara.app.ui.screens.StoryDetailScreen
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/*
 * Hikâye kartı, Arşiv ve sonlar koleksiyonu (E6) rotaları: ViewModel'i bağlar, ekranlar durumsuzdur (duman testleri).
 */

@Composable
internal fun StoryCardDestination(story: StoryInfo, navController: NavHostController) {
    val viewModel = koinViewModel<StoryCardViewModel>(key = "kart-${story.id}") { parametersOf(story.id) }
    val card by viewModel.state.collectAsState()
    StoryDetailScreen(
        story = story,
        card = card,
        actions =
        StoryCardActions(
            onBack = { navController.popBackStack() },
            onPlay = { navController.openChat(story.id) },
            onArchive = { navController.navigate(ArchiveRoute(story.id)) },
            onOpenEnding = { season, endingId -> navController.navigate(EndingCardRoute(story.id, season, endingId)) },
        ),
    )
}

@Composable
internal fun ArchiveDestination(story: StoryInfo, onBack: () -> Unit) {
    val viewModel = koinViewModel<ArchiveViewModel>(key = "arsiv-${story.id}") { parametersOf(story.id) }
    val items by viewModel.state.collectAsState()
    ArchiveScreen(story = story, items = items, onBack = onBack)
}

@Composable
internal fun EndingsDestination(navController: NavHostController) {
    val viewModel = koinViewModel<EndingsViewModel>()
    val collections by viewModel.state.collectAsState()
    EndingsScreen(
        collections = collections,
        onBack = { navController.popBackStack() },
        onOpenEnding = { storyId, season, endingId -> navController.navigate(EndingCardRoute(storyId, season, endingId)) },
    )
}

/** Hikâye kartı sohbetten açıldıysa sohbete geri döner (ikinci bir sohbet ekranı açılmaz); değilse sohbeti açar. */
private fun NavHostController.openChat(storyId: String) {
    val previous = previousBackStackEntry
    if (previous?.destination?.hasRoute<GameRoute>() == true && previous.toRoute<GameRoute>().storyId == storyId) {
        popBackStack()
    } else {
        navigate(GameRoute(storyId))
    }
}
