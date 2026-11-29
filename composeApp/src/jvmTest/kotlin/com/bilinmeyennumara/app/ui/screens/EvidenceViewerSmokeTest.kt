package com.bilinmeyennumara.app.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.v2.runComposeUiTest
import com.bilinmeyennumara.app.game.GamePrompt
import com.bilinmeyennumara.app.story.ImageFolder
import com.bilinmeyennumara.app.story.LocalStoryId
import com.bilinmeyennumara.app.story.LocalStoryImages
import com.bilinmeyennumara.app.story.StoryImages
import com.bilinmeyennumara.app.ui.design.ZOOMABLE_PHOTO_TAG
import com.bilinmeyennumara.engine.model.Region
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Delil ekranı (E6): işaretle ve göster; bölge koordinatı yoksa yedek kartlar. */
@OptIn(ExperimentalTestApi::class)
class EvidenceViewerSmokeTest {
    private val region = Region(x = 0.6f, y = 0.7f, width = 0.1f, height = 0.1f)
    private val evidence = GamePrompt.Evidence("kapi_alti", "sayac", region)

    @Test
    fun markingTheDetailFindsIt() = runComposeUiTest {
        var answer: Boolean? = null
        setScreen { EvidenceViewer(evidence, onAnswer = { answer = it }, onClose = {}) }
        mainClock.advanceTimeBy(SETTLE_WAIT_MILLIS)
        // İşaretlenene kadar kart yerinde ama kapalı.
        onNodeWithText("Bunu göster").assertIsNotEnabled()
        onNodeWithTag(ZOOMABLE_PHOTO_TAG).performTouchInput { click(Offset(width * 0.65f, height * 0.75f)) }
        mainClock.advanceTimeBy(SETTLE_WAIT_MILLIS)
        onNodeWithText("Bunu göster").performClick()
        assertEquals(true, answer)
    }

    @Test
    fun markingAfterZoomingStillUsesThePhotosCoordinates() = runComposeUiTest {
        var answer: Boolean? = null
        setScreen { EvidenceViewer(evidence, onAnswer = { answer = it }, onClose = {}) }
        mainClock.advanceTimeBy(SETTLE_WAIT_MILLIS)
        // Bölgenin ortasına doğru yakınlaştır; bölge ekranda büyür ama fotoğraftaki yeri aynı kalır.
        onNodeWithTag(ZOOMABLE_PHOTO_TAG).performTouchInput {
            val target = Offset(width * 0.65f, height * 0.75f)
            pinch(target - Offset(10f, 0f), target - Offset(80f, 0f), target + Offset(10f, 0f), target + Offset(80f, 0f))
        }
        mainClock.advanceTimeBy(SETTLE_WAIT_MILLIS)
        onNodeWithTag(ZOOMABLE_PHOTO_TAG).performTouchInput { click(Offset(width * 0.65f, height * 0.75f)) }
        mainClock.advanceTimeBy(SETTLE_WAIT_MILLIS)
        onNodeWithText("Bunu göster").performClick()
        assertEquals(true, answer)
    }

    @Test
    fun markingElsewhereMisses() = runComposeUiTest {
        var answer: Boolean? = null
        setScreen { EvidenceViewer(evidence, onAnswer = { answer = it }, onClose = {}) }
        mainClock.advanceTimeBy(SETTLE_WAIT_MILLIS)
        onNodeWithTag(ZOOMABLE_PHOTO_TAG).performTouchInput { click(Offset(width * 0.2f, height * 0.2f)) }
        mainClock.advanceTimeBy(SETTLE_WAIT_MILLIS)
        onNodeWithText("Bunu göster").performClick()
        assertEquals(false, answer)
    }

    @Test
    fun givingUpAndClosing() = runComposeUiTest {
        var answer: Boolean? = null
        var closed = false
        setScreen { EvidenceViewer(evidence, onAnswer = { answer = it }, onClose = { closed = true }) }
        mainClock.advanceTimeBy(SETTLE_WAIT_MILLIS)
        onNodeWithText("Kapat").performClick()
        assertEquals(true, closed)
        assertNull(answer)
        onNodeWithText("Göremedim").performClick()
        assertEquals(false, answer)
    }

    @Test
    fun withoutCoordinatesTheFallbackCardsAnswer() = runComposeUiTest {
        var answer: Boolean? = null
        setScreen { EvidenceViewer(evidence.copy(region = null), onAnswer = { answer = it }, onClose = {}) }
        mainClock.advanceTimeBy(SETTLE_WAIT_MILLIS)
        onNodeWithText("Göremedim").assertExists()
        onNodeWithText("Bir şey buldum").performClick()
        assertEquals(true, answer)
    }

    @Test
    fun realPhotoIsShownAndMarkingStillUsesItsCoordinates() = runComposeUiTest {
        var answer: Boolean? = null
        val photo = ImageBitmap(90, 120)
        val images = StoryImages { _, folder, id -> photo.takeIf { folder == ImageFolder.IMAGE && id == "kapi_alti" } }
        setScreen {
            CompositionLocalProvider(LocalStoryImages provides images, LocalStoryId provides "testhikaye") {
                EvidenceViewer(evidence, onAnswer = { answer = it }, onClose = {})
            }
        }
        mainClock.advanceTimeBy(SETTLE_WAIT_MILLIS)
        onNodeWithTag(ZOOMABLE_PHOTO_TAG).performTouchInput { click(Offset(width * 0.65f, height * 0.75f)) }
        mainClock.advanceTimeBy(SETTLE_WAIT_MILLIS)
        onNodeWithText("Bunu göster").performClick()
        assertEquals(true, answer)
    }
}
