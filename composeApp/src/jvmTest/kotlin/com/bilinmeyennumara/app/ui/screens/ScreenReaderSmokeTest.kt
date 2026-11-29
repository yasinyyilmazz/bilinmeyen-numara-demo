package com.bilinmeyennumara.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.bilinmeyennumara.app.inbox.InboxEntry
import com.bilinmeyennumara.app.inbox.InboxStatus
import com.bilinmeyennumara.app.launch.NotificationPreview
import com.bilinmeyennumara.app.story.EndingRow
import com.bilinmeyennumara.app.story.GalleryItem
import com.bilinmeyennumara.app.ui.components.ScreenScaffold
import com.bilinmeyennumara.app.ui.components.SectionLabel
import com.bilinmeyennumara.app.ui.design.ChoiceCard
import com.bilinmeyennumara.app.ui.design.WaitCounter
import com.bilinmeyennumara.engine.model.Attachment
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.HistoryEntry
import kotlin.test.Test
import kotlin.test.assertEquals

/** Ekran okuyucu okunuşları (E9 §3): tek odak, başlık, durum; büyük yazı (§4). */
@OptIn(ExperimentalTestApi::class)
class ScreenReaderSmokeTest {
    private val ref = EpisodeRef(1, 1)

    private fun message(text: String, attachment: Attachment? = null, speaker: String = "Selin") =
        HistoryEntry.Message(ref, 0, speaker, text, attachment)

    @Test
    fun textMessageReadsAsOne() = runComposeUiTest {
        setScreen { HistoryItem(message("orada mısın"), showSpeaker = true, onOpenPhoto = {}) }
        onNodeWithContentDescription("Selin: orada mısın").assertExists()
        // Büyük harfli ad ayrı odak değil (harf harf okunmaz).
        onNodeWithText("SELİN").assertDoesNotExist()
    }

    @Test
    fun playerMessageReadsAsSen() = runComposeUiTest {
        setScreen { HistoryItem(message("buradayım", speaker = "Sen"), showSpeaker = true, onOpenPhoto = {}) }
        onNodeWithContentDescription("Sen: buradayım").assertExists()
    }

    @Test
    fun photoMessageReadsTheDescription() = runComposeUiTest {
        setScreen {
            HistoryItem(
                message("bak", Attachment.Photo("kapi")),
                showSpeaker = true,
                onOpenPhoto = {},
                descriptions = mapOf("kapi" to "Aralık kapının altından ışık"),
            )
        }
        onNodeWithContentDescription("Selin, fotoğraf: Aralık kapının altından ışık. bak").assertHasClickAction()
    }

    /** İnceleme odağı 3: betimlemesi olmayan taslak görsel çökmez. */
    @Test
    fun photoWithoutDescriptionSaysPhoto() = runComposeUiTest {
        setScreen { HistoryItem(message("bak", Attachment.Photo("kapi")), showSpeaker = true, onOpenPhoto = {}) }
        onNodeWithContentDescription("Selin, fotoğraf. bak").assertExists()
    }

    @Test
    fun voiceMessageReadsSpeakerDurationTranscript() = runComposeUiTest {
        val voice = message("beni duyuyor musun", Attachment.Voice("kerem_01"), speaker = "Kerem")
        setScreen { HistoryItem(voice, showSpeaker = true, onOpenPhoto = {}) }
        onNodeWithContentDescription("Kerem, sesli mesaj, 2 saniye: beni duyuyor musun").assertExists()
        // Oynat düğmesi ayrı odak.
        onNodeWithContentDescription("Sesli mesajı oynat").assertHasClickAction()
    }

    @Test
    fun episodeLabelIsAHeading() = runComposeUiTest {
        setScreen { EpisodeLabel(season = 1, episode = 2) }
        onNodeWithContentDescription("1. Sezon, 2. Bölüm").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    fun waitCounterReadsMinutes() = runComposeUiTest {
        setScreen { WaitCounter(label = "Selin yazacak", remainingMillis = 4 * 60_000L + 59_000, totalMillis = 300_000) }
        onNodeWithContentDescription("Selin yazacak. Kalan süre 5 dakika").assertExists()
    }

    @Test
    fun disabledChoiceSaysDisabled() = runComposeUiTest {
        setScreen { ChoiceCard(text = "Polisi ara.", onClick = {}, enabled = false) }
        onNodeWithText("Polisi ara.").assertIsNotEnabled()
    }

    /** İnceleme odağı 5: en büyük yazıda "Geri" ve şarj görünür; numara gizli okunur. */
    @Test
    fun topBarKeepsBackAndBatteryAtLargestText() = runComposeUiTest {
        setScreen {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                TopBar(testStory, battery = 30, onBack = {}, onOpenStoryCard = {})
            }
        }
        onNodeWithText("Geri").assertIsDisplayed()
        onNodeWithContentDescription("Şarj yüzde 30").assertIsDisplayed()
        onNodeWithContentDescription("Gizli numara, 00 ile bitiyor").assertExists()
    }

    // --- Görev 7: diğer ekranlar ---

    @Test
    fun screenTitlesAreHeadings() = runComposeUiTest {
        setScreen {
            ScreenScaffold(title = "Ayarlar", onBack = {}) {
                SectionLabel("Bildirimler")
            }
        }
        val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        onNodeWithText("Ayarlar").assert(heading)
        onNodeWithContentDescription("Bildirimler").assert(heading)
    }

    @Test
    fun inboxCardReadsAsOneWithMaskedNumber() = runComposeUiTest {
        var opened = 0
        val entry = InboxEntry("testhikaye", InboxStatus.New, preview = null, lastActivityMillis = null)
        setScreen { ConversationRow(testStory, entry, time = null, onClick = { opened++ }) }
        val spoken = "Test hikâyesi. Gizli numara, 00 ile bitiyor. 1 okunmamış mesaj. Bütün komutlar, baştan sona."
        val card = onNodeWithContentDescription(spoken)
        card.performClick()
        assertEquals(1, opened)
    }

    /** İnceleme odağı 5: en büyük yazıda dört alt bağlantı dar ekranda alt satıra geçer, hepsi görünür ve dokunulur. */
    @Test
    fun inboxFooterWrapsAtLargestText() = runComposeUiTest {
        val opened = mutableListOf<String>()
        val navigation =
            InboxNavigation(
                onOpenChat = {},
                onOpenStore = { opened += "magaza" },
                onOpenDailyReward = { opened += "odul" },
                onOpenEndings = { opened += "sonlar" },
                onOpenSettings = { opened += "ayarlar" },
            )
        setScreen {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                Box(modifier = Modifier.width(320.dp)) { FooterLinks(navigation) }
            }
        }
        listOf("Günlük ödül", "Sonlar", "Mağaza", "Ayarlar").forEach { onNodeWithText(it).assertIsDisplayed().performClick() }
        assertEquals(listOf("odul", "sonlar", "magaza", "ayarlar"), opened)
    }

    @Test
    fun hiddenEndingReadsAsNotFound() = runComposeUiTest {
        setScreen { EndingItem(EndingRow(1, "gizli", title = null, obtained = false), onOpen = {}) }
        onNodeWithContentDescription("Gizli son, henüz bulunmadı").assertExists()
    }

    @Test
    fun archiveItemsReadTheirDescriptions() = runComposeUiTest {
        setScreen { ArchiveScreen(testStory, listOf(GalleryItem("haber", "ilk", description = "Gazete küpürü")), onBack = {}) }
        onNodeWithContentDescription("Gazete küpürü").assertHasClickAction()
    }

    @Test
    fun introCardIsALiveRegion() = runComposeUiTest {
        mainClock.autoAdvance = false
        setScreen { IncomingNotification(NotificationPreview.Text("orada mısın"), onOpen = {}) }
        mainClock.advanceTimeBy(SHOW_DELAY_MILLIS + 100)
        onNodeWithContentDescription("Bildirim. Bilinmeyen Numara: orada mısın")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }
}
