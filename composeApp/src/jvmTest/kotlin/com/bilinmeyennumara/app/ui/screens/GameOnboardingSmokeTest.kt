package com.bilinmeyennumara.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import com.bilinmeyennumara.app.game.GameAction
import com.bilinmeyennumara.app.game.GamePrompt
import com.bilinmeyennumara.app.game.GameUiState
import com.bilinmeyennumara.engine.economy.EconomyRules
import com.bilinmeyennumara.engine.save.WaitCause
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Oyun ekranında ilk 10 dakikanın parçaları (E8 §5.3–§5.6): ücretsiz atlama, etiket, bildirim sorusu, mesajlara dönüş. */
@OptIn(ExperimentalTestApi::class)
class GameOnboardingSmokeTest {
    private val now = Instant.fromEpochMilliseconds(1_000_000)
    private val clock =
        object : Clock {
            override fun now(): Instant = now
        }
    private val wait =
        GamePrompt.Wait(
            untilEpochMillis = now.toEpochMilliseconds() + 5.minutes.inWholeMilliseconds,
            totalMillis = 5.minutes.inWholeMilliseconds,
            notification = "Selin 5 dakika sonra yazacak",
            cause = WaitCause.SCRIPT,
        )

    @Composable
    private fun TestWaitPanel(offer: WaitOffer, callbacks: PanelCallbacks) =
        WaitPanel(wait, developerTools = false, offer = offer, callbacks = callbacks, clock = clock)

    /** Panelden çıkan her şey sırayla kaydedilir. */
    private class Recorder {
        val events = mutableListOf<Any>()
        val callbacks =
            PanelCallbacks(
                onAction = { events += it },
                onOpenEvidence = { events += "delil" },
                onOpenStore = { events += "magaza" },
                onOpenEndingCard = { _, _ -> events += "son_karti" },
                onAnswerNotifications = { events += "bildirim:$it" },
                onOpenInbox = { events += "mesajlar" },
            )
    }

    @Test
    fun firstFreeSkipSaysTheFirstIsFree() = runComposeUiTest {
        val recorder = Recorder()
        setScreen { TestWaitPanel(WaitOffer(freeSkipsLeft = 3), recorder.callbacks) }
        onNodeWithText("Beklemeden devam et (ilki bedava)").performClick()
        assertEquals(listOf<Any>(GameAction.FreeSkip), recorder.events)
    }

    @Test
    fun laterFreeSkipsShowWhatIsLeft() = runComposeUiTest {
        setScreen { TestWaitPanel(WaitOffer(freeSkipsLeft = 2), Recorder().callbacks) }
        onNodeWithText("Beklemeden devam et (2 ücretsiz hak)").assertExists()
        onNodeWithText("Beklemeden devam et (ilki bedava)").assertDoesNotExist()
    }

    @Test
    fun noFreeSkipButtonWhenNoneLeftOrUnknown() = runComposeUiTest {
        val offer = WaitOffer(freeSkipsLeft = 0, rules = EconomyRules())
        setScreen { TestWaitPanel(offer, Recorder().callbacks) }
        onNodeWithText("Beklemeden devam et", substring = true).assertDoesNotExist()
        onNodeWithText("Beklemek ücretsiz. İstersen hemen devam et:").assertExists()
    }

    @Test
    fun unreadableEconomyShowsNoFreeSkipButton() = runComposeUiTest {
        setScreen { TestWaitPanel(WaitOffer(freeSkipsLeft = null), Recorder().callbacks) }
        onNodeWithText("Beklemeden devam et", substring = true).assertDoesNotExist()
    }

    @Test
    fun memoryNoteNamesTheOwnerFadesAndReportsItWasShown() = runComposeUiTest {
        val shown = mutableListOf<Int>()
        mainClock.autoAdvance = false
        setScreen { TransientNote("Selin bunu hatırlayacak.", id = 1, onShown = { shown += it }) }
        mainClock.advanceTimeBy(500)
        onNodeWithText("Selin bunu hatırlayacak.").assertExists()
        mainClock.advanceTimeBy(NOTE_VISIBLE_MILLIS + 1_000)
        onNodeWithText("Selin bunu hatırlayacak.").assertDoesNotExist()
        // Gösterildi: ViewModel etiketi siler, ekran yeniden çizilince bir daha çıkmaz.
        assertEquals(listOf(1), shown)
    }

    @Test
    fun notificationQuestionAnswers() = runComposeUiTest {
        val recorder = Recorder()
        setScreen {
            BottomPanel(
                GameUiState(loading = false, prompt = GamePrompt.NotificationQuestion("Selin"), promptId = 1),
                developerTools = false,
                offer = WaitOffer(),
                callbacks = recorder.callbacks,
            )
        }
        onNodeWithText("Selin yazınca haber verelim mi?").assertExists()
        mainClock.advanceTimeBy(SETTLE_WAIT_MILLIS)
        onNodeWithText("Evet, haber ver").performClick()
        onNodeWithText("Şimdi değil").performClick()
        assertEquals(listOf<Any>("bildirim:true", "bildirim:false"), recorder.events)
    }

    @Test
    fun episodeEndOffersTheInbox() = runComposeUiTest {
        val recorder = Recorder()
        setScreen {
            BottomPanel(
                GameUiState(loading = false, prompt = GamePrompt.EpisodeEnd(endingId = null, hasNext = false), promptId = 1),
                developerTools = false,
                offer = WaitOffer(),
                callbacks = recorder.callbacks,
            )
        }
        mainClock.advanceTimeBy(SETTLE_WAIT_MILLIS)
        onNodeWithText("Mesajlara git").performClick()
        assertEquals(listOf<Any>("mesajlar"), recorder.events)
    }
}
