package com.bilinmeyennumara.app.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import com.bilinmeyennumara.app.launch.NotificationPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** Işık hassasiyeti uyarısı ve gelen bildirim sahnesi (E8 §5.1, §5.2) duman testleri. */
@OptIn(ExperimentalTestApi::class)
class LaunchScreensSmokeTest {
    @Test
    fun warningOffersBothChoices() = runComposeUiTest {
        val answers = mutableListOf<String>()
        setScreen { PhotosensitivityWarning(onReduce = { answers += "azalt" }, onContinue = { answers += "devam" }) }
        onNodeWithText("Işık hassasiyeti uyarısı").assertExists()
        onNodeWithText("Bu oyunda yanıp sönen ışıklar", substring = true).assertExists()
        onNodeWithText("Efektleri azalt").performScrollTo().performClick()
        onNodeWithText("Devam et").performScrollTo().performClick()
        assertEquals(listOf("azalt", "devam"), answers)
    }

    @Test
    fun warningButtonsReachableWithLargestText() = runComposeUiTest {
        setScreen {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, LARGEST_FONT_SCALE)) {
                PhotosensitivityWarning(onReduce = {}, onContinue = {})
            }
        }
        onNodeWithText("Efektleri azalt").performScrollTo().assertIsDisplayed()
        onNodeWithText("Devam et").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun notificationShowsTheFirstMessageAndOpens() = runComposeUiTest {
        var opened = 0
        mainClock.autoAdvance = false
        setScreen { IncomingNotification(NotificationPreview.Text("orada mısın"), onOpen = { opened++ }) }
        mainClock.advanceTimeBy(SHOW_DELAY_MILLIS + 100)
        val card = onNodeWithContentDescription("Bildirim. Bilinmeyen Numara: orada mısın")
        card.assertExists()
        card.performClick()
        assertEquals(1, opened)
    }

    @Test
    fun hintAppearsAfterFourSeconds() = runComposeUiTest {
        mainClock.autoAdvance = false
        setScreen { IncomingNotification(NotificationPreview.Text("orada mısın"), onOpen = {}) }
        mainClock.advanceTimeBy(SHOW_DELAY_MILLIS + 100)
        onNodeWithText("Açmak için dokun").assertDoesNotExist()
        mainClock.advanceTimeBy(HINT_DELAY_MILLIS)
        onNodeWithText("Açmak için dokun").assertExists()
    }

    @Test
    fun photoPreviewSaysPhoto() = runComposeUiTest {
        mainClock.autoAdvance = false
        setScreen { IncomingNotification(NotificationPreview.Photo, onOpen = {}) }
        mainClock.advanceTimeBy(SHOW_DELAY_MILLIS + 100)
        onNodeWithContentDescription("Bildirim. Bilinmeyen Numara: Fotoğraf").assertExists()
    }

    private companion object {
        /** Ayarlardaki en büyük yazı (TextSize.LARGEST). */
        const val LARGEST_FONT_SCALE = 1.3f
    }
}
