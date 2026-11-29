package com.bilinmeyennumara.app.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavHostController
import com.bilinmeyennumara.app.launch.LaunchDestination
import com.bilinmeyennumara.app.launch.LaunchUiState
import com.bilinmeyennumara.app.launch.LaunchViewModel
import com.bilinmeyennumara.app.ui.screens.IncomingNotification
import com.bilinmeyennumara.app.ui.screens.PhotosensitivityWarning
import org.koin.compose.viewmodel.koinViewModel

/**
 * Başlangıç rotası (E8): karar verilene kadar siyah; sonra uyarı, gelen bildirim sahnesi, doğrudan sohbet ya da mesaj
 * kutusu. Ayrılırken açılış ekranı geri yığınından çıkar; sohbet her zaman mesaj kutusunun üstünde açılır (geri tuşu
 * mesaj kutusuna döner, oyuncu kilitlenmez).
 */
@Composable
fun LaunchDestinationScreen(navController: NavHostController, viewModel: LaunchViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    var left by remember { mutableStateOf(false) }
    val leave: (String?) -> Unit = { chatStoryId ->
        // Çift dokunuş ikinci bir sohbet açmasın.
        if (!left) {
            left = true
            navController.navigate(InboxRoute) { popUpTo<LaunchRoute> { inclusive = true } }
            chatStoryId?.let { navController.navigate(GameRoute(it)) }
        }
    }
    when (val current = state) {
        LaunchUiState.Loading -> Blank()

        is LaunchUiState.Warning ->
            PhotosensitivityWarning(
                onReduce = { viewModel.answerWarning(reduceEffects = true) },
                onContinue = { viewModel.answerWarning(reduceEffects = false) },
            )

        is LaunchUiState.Go ->
            when (val destination = current.destination) {
                is LaunchDestination.Intro -> IncomingNotification(destination.preview, onOpen = { leave(destination.storyId) })

                is LaunchDestination.Chat -> {
                    Blank()
                    LaunchedEffect(destination) { leave(destination.storyId) }
                }

                LaunchDestination.Inbox -> {
                    Blank()
                    LaunchedEffect(destination) { leave(null) }
                }
            }
    }
}

@Composable
private fun Blank() {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black))
}
