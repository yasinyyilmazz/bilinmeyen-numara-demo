package com.bilinmeyennumara.app.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import com.bilinmeyennumara.app.dev.DeveloperActions
import com.bilinmeyennumara.app.game.GamePrompt
import com.bilinmeyennumara.app.store.DailyCalendar
import com.bilinmeyennumara.app.store.StoreState
import com.bilinmeyennumara.app.story.EndingCardState
import com.bilinmeyennumara.data.AppSettings
import com.bilinmeyennumara.data.TextSize
import com.bilinmeyennumara.engine.economy.EconomyRules
import com.bilinmeyennumara.engine.save.WaitCause
import com.bilinmeyennumara.platform.encodePng
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Son kartı, bekleme kartı, mağaza, günlük ödül ve ayarlar (E7) duman testleri. */
@OptIn(ExperimentalTestApi::class)
class MetaScreensSmokeTest {
    @Test
    fun endingCardIsCapturedAsAPngForTheShareSheet() = runComposeUiTest {
        var shared: Pair<ImageBitmap, String>? = null
        setScreen {
            EndingCardScreen(
                testStory,
                EndingCardState.Ready(season = 1, title = "Kutu açılır", hidden = false),
                onBack = {},
                onShare = { image, text -> shared = image to text },
            )
        }
        // Kart görseli ekran okuyucuda tek odak (E9 §3.6).
        onNodeWithContentDescription("Son kartı: Test hikâyesi, 1. sezon sonu, Kutu açılır").assertExists()
        onNodeWithText("Paylaş").performScrollTo().performClick()
        waitUntil(timeoutMillis = 5_000) { shared != null }
        val (image, text) = shared ?: error("paylaşılmadı")
        assertEquals("Bilinmeyen Numara · Test hikâyesi: «Kutu açılır» sonunu buldum. Sen hangisini bulacaksın?", text)
        // Görsel kartın kendisi (4:5) ve geçerli bir PNG'ye çevriliyor.
        assertEquals(4f / 5f, image.width.toFloat() / image.height, absoluteTolerance = 0.02f)
        val png = image.encodePng()
        assertEquals(listOf(0x89, 0x50, 0x4E, 0x47), png.take(4).map { it.toInt() and 0xFF })
    }

    @Test
    fun endingCardOfAnEndingNotFoundYet() = runComposeUiTest {
        setScreen { EndingCardScreen(testStory, EndingCardState.Unavailable, onBack = {}, onShare = { _, _ -> }) }
        onNodeWithText("Bu sonu henüz bulmadın.").assertExists()
        onNodeWithText("Paylaş").assertDoesNotExist()
    }

    @Test
    fun hiddenEndingCardSaysSo() = runComposeUiTest {
        setScreen {
            EndingCardScreen(testStory, EndingCardState.Ready(1, "Gizli: sayaç", hidden = true), onBack = {}, onShare = { _, _ -> })
        }
        onNodeWithContentDescription("Son kartı: Test hikâyesi, 1. sezon sonu · gizli son, Gizli: sayaç").assertExists()
    }

    @Test
    fun waitCardOffersKeysAdAndClub() = runComposeUiTest {
        val now = Instant.fromEpochMilliseconds(1_000_000)
        val clock = object : Clock {
            override fun now(): Instant = now
        }
        val opened = mutableListOf<String>()
        val prompt =
            GamePrompt.Wait(
                untilEpochMillis = now.toEpochMilliseconds() + 45.minutes.inWholeMilliseconds,
                totalMillis = 60.minutes.inWholeMilliseconds,
                notification = "Selin 47 dakika sonra yazacak",
                cause = WaitCause.SCRIPT,
            )
        val callbacks =
            PanelCallbacks(
                onAction = { opened += "eylem" },
                onOpenEvidence = {},
                onOpenStore = { opened += "magaza" },
                onOpenEndingCard = { _, _ -> },
                onAnswerNotifications = {},
                onOpenInbox = {},
            )
        setScreen {
            WaitPanel(
                prompt,
                developerTools = false,
                offer = WaitOffer(keys = 0, rules = EconomyRules()),
                callbacks = callbacks,
                clock = clock,
            )
        }
        onNodeWithText("Beklemek ücretsiz. İstersen hemen devam et:").assertExists()
        // 45 dakika kaldı: 30 dakika ile 2 saat arası, 2 anahtar.
        onNodeWithText("Atla · 2 anahtar").performClick()
        onNodeWithText("Anahtar al").assertExists()
        onNodeWithText("Reklam izle").performClick()
        onNodeWithText("Beklemeyi 30 dakika kısaltır. Yakında.").assertExists()
        onNodeWithText("Numara Kulübü").performClick()
        onNodeWithText("Beklemeyi atla (geliştirici)").assertDoesNotExist()
        assertEquals(listOf("magaza", "magaza"), opened)
    }

    @Test
    fun storeListsProductsAndBuysOnlyWithAPrice() = runComposeUiTest {
        val bought = mutableListOf<String>()
        var state by mutableStateOf(StoreState(keys = 3, prices = emptyMap(), clubActive = false))
        setScreen { StoreScreen(state, onBack = {}, onBuy = { bought += it }, onRestore = { bought += "geri_yukle" }) }
        onNodeWithText("Satın alma henüz açık değil; fiyatlar mağazadan gelecek.").assertExists()
        onNodeWithContentDescription("Bir avuç anahtar, 10 anahtar, —").performClick()
        state = state.copy(prices = mapOf("anahtar_10" to "₺34,99", "kulup_aylik" to "₺99,99"), clubActive = true)
        onNodeWithContentDescription("Bir avuç anahtar, 10 anahtar, ₺34,99").performClick()
        onNodeWithContentDescription("Aylık, Her ay yenilenir, ₺99,99").performScrollTo().performClick()
        onNodeWithText("Kulüp üyesisin.").performScrollTo()
        onNodeWithText("Satın alımları geri yükle").performScrollTo().performClick()
        assertEquals(listOf("anahtar_10", "kulup_aylik", "geri_yukle"), bought)
    }

    @Test
    fun dailyRewardCalendar() = runComposeUiTest {
        var claimed = 0
        var calendar by mutableStateOf(DailyCalendar(today = 3, claimedToday = false, claimable = true))
        setScreen { DailyRewardScreen(calendar, rewards = EconomyRules().dailyRewards, onBack = {}, onClaim = { claimed++ }) }
        onNodeWithTag("gun-1").assertExists()
        onNodeWithContentDescription("1. gün, 1 anahtar, alındı").assertExists()
        onNodeWithContentDescription("3. gün, 2 anahtar, bugün").assertExists()
        onNodeWithContentDescription("7. gün, 5 anahtar, sırada").performScrollTo()
        onNodeWithText("Ödülü al").performScrollTo().performClick()
        assertEquals(1, claimed)
        calendar = calendar.copy(claimedToday = true, claimable = false)
        onNodeWithText("Bugünün ödülünü aldın. Yarın yine gel.").performScrollTo()
        calendar = DailyCalendar(today = 1, claimedToday = false, claimable = false)
        onNodeWithText("Günlük ödül yakında açılacak.").performScrollTo()
    }

    @Test
    fun settingsChangeTheStoredValues() = runComposeUiTest {
        var settings by mutableStateOf(AppSettings())
        setScreen { SettingsScreen(settings, onChange = { settings = it(settings) }, onBack = {}) }
        onNodeWithText("Titreşim").performScrollTo().performClick()
        onNodeWithText("Büyük").performScrollTo().performClick()
        onNodeWithContentDescription("Başlangıç bir saat geç").performScrollTo().performClick()
        onNodeWithContentDescription("Bitiş bir saat erken").performScrollTo().performClick()
        onNodeWithText("Gerçek saat modu").performScrollTo().performClick()
        assertEquals(
            AppSettings(vibration = false, textSize = TextSize.LARGE, quietStartHour = 0, quietEndHour = 8, realTimeMode = true),
            settings,
        )
        // Sessiz saatler kapanınca saat seçicileri kalkar.
        onNodeWithText("Gece sessiz saatleri").performScrollTo().performClick()
        onNodeWithContentDescription("Başlangıç bir saat geç").assertDoesNotExist()
        onNodeWithText("GELİŞTİRİCİ").assertDoesNotExist()
        assertTrue(!settings.quietHours)
    }

    /** E9 §5.3: yüksek kontrast anahtarı ayarı değiştirir. */
    @Test
    fun settingsOfferHighContrast() = runComposeUiTest {
        var settings by mutableStateOf(AppSettings())
        setScreen { SettingsScreen(settings, onChange = { settings = it(settings) }, onBack = {}) }
        onNodeWithText("Yüksek kontrast").performScrollTo().performClick()
        assertEquals(true, settings.highContrast)
    }

    /** E9: yazı boyutu seçenekleri radyo düğmesi; seçili olan ekran okuyucuya "seçili" diye bildirilir. */
    @Test
    fun textSizeChoiceAnnouncesSelection() = runComposeUiTest {
        setScreen { SettingsScreen(AppSettings(textSize = TextSize.LARGE), onChange = {}, onBack = {}) }
        onNodeWithText("Büyük").performScrollTo().assertIsSelected()
        onNodeWithText("Normal").performScrollTo().assertIsNotSelected()
    }

    @Test
    fun settingsShowDeveloperToolsOnlyWhenGiven() = runComposeUiTest {
        var opened = false
        setScreen {
            SettingsScreen(AppSettings(), onChange = {}, onBack = {}, developer = DeveloperActions({ opened = true }, {}, {}))
        }
        onNodeWithText("Tasarım önizleme").performScrollTo().performClick()
        assertTrue(opened)
        onNodeWithText("Örnek kayıt yükle").assertExists()
        onNodeWithText("Reklam izle").assertDoesNotExist()
        onNodeWithText("Ödülü al").assertDoesNotExist()
    }

    /** K4: hızlı test modu anahtarı ve "Bölüme git" yalnız geliştirici araçlarıyla. */
    @Test
    fun settingsOfferQuickModeAndJumpToEpisodeToDevelopers() = runComposeUiTest {
        var quick by mutableStateOf(false)
        var jumpOpened = false
        setScreen {
            SettingsScreen(
                AppSettings(),
                onChange = {},
                onBack = {},
                developer =
                DeveloperActions(
                    onDesignPreview = {},
                    onLoadSample = {},
                    onReset = {},
                    quickMode = quick,
                    onQuickMode = { quick = it },
                    onJumpToEpisode = { jumpOpened = true },
                ),
            )
        }
        onNodeWithText("Hızlı test modu").performScrollTo().assertIsOff().performClick()
        assertTrue(quick)
        onNodeWithText("Hızlı test modu").assertIsOn()
        onNodeWithText("Bölüme git").performScrollTo().performClick()
        assertTrue(jumpOpened)
    }

    @Test
    fun settingsHideQuickModeAndJumpToEpisodeFromPlayers() = runComposeUiTest {
        setScreen { SettingsScreen(AppSettings(), onChange = {}, onBack = {}) }
        onNodeWithText("Hızlı test modu").assertDoesNotExist()
        onNodeWithText("Bölüme git").assertDoesNotExist()
    }
}
