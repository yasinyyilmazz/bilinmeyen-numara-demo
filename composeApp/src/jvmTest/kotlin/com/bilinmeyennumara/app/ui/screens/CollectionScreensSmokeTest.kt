package com.bilinmeyennumara.app.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import com.bilinmeyennumara.app.story.EndingRow
import com.bilinmeyennumara.app.story.EpisodeRow
import com.bilinmeyennumara.app.story.EpisodeStatus
import com.bilinmeyennumara.app.story.GalleryItem
import com.bilinmeyennumara.app.story.SeasonRow
import com.bilinmeyennumara.app.story.StoryCard
import com.bilinmeyennumara.app.story.StoryCardActions
import com.bilinmeyennumara.app.story.StoryEndings
import com.bilinmeyennumara.app.story.Upcoming
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Hikâye kartı, sonlar koleksiyonu ve Arşiv (E6) duman testleri. */
@OptIn(ExperimentalTestApi::class)
class CollectionScreensSmokeTest {
    private val endings =
        listOf(
            EndingRow(1, "a", "Kutu açılır", obtained = true),
            EndingRow(1, "b", "Kaçış", obtained = false),
            EndingRow(1, "c", null, obtained = false),
        )

    private val card =
        StoryCard(
            seasons =
            listOf(
                SeasonRow(
                    1,
                    listOf(EpisodeRow(1, "Uçtan uca: ilk gece", EpisodeStatus.DONE), EpisodeRow(2, "Uçtan uca: final", EpisodeStatus.DONE)),
                    endings,
                ),
                SeasonRow(
                    2,
                    listOf(EpisodeRow(1, "Uçtan uca: yeni sezon", EpisodeStatus.CURRENT), EpisodeRow(2, null, EpisodeStatus.LOCKED)),
                    emptyList(),
                ),
            ),
            upcoming = Upcoming.EPISODE,
            started = true,
            hasArchive = true,
        )

    @Test
    fun storyCardShowsSeasonsEndingsAndWhatIsNext() = runComposeUiTest {
        val opened = mutableListOf<String>()
        setScreen {
            StoryDetailScreen(
                testStory,
                card,
                StoryCardActions(
                    onBack = {},
                    onPlay = { opened += "oyna" },
                    onArchive = { opened += "arsiv" },
                    onOpenEnding = { season, id -> opened += "son:$season:$id" },
                ),
            )
        }
        onNodeWithText("Test hikâyesi").assertExists()
        onNodeWithText("Sonlar · 1/3").performScrollTo()
        onNodeWithText("???").assertExists()
        onNodeWithText("Henüz açılmadı").performScrollTo()
        onNodeWithText("Uçtan uca: yeni sezon").assertExists()
        onNodeWithText("YENİ BÖLÜM YAKINDA").performScrollTo()
        onNodeWithText("Kutu açılır").performScrollTo().performClick()
        // Alınmamış son dokunulmaz.
        onNodeWithText("Kaçış").performScrollTo().performClick()
        onNodeWithText("Sohbete dön").performScrollTo().performClick()
        onNodeWithText("Arşiv").performScrollTo().performClick()
        assertEquals(listOf("son:1:a", "oyna", "arsiv"), opened)
    }

    @Test
    fun storyCardForANewPlayerWithoutContent() = runComposeUiTest {
        setScreen {
            StoryDetailScreen(
                testStory,
                StoryCard(emptyList(), upcoming = null, started = false, hasArchive = false),
                StoryCardActions(onBack = {}, onPlay = {}, onArchive = {}, onOpenEnding = { _, _ -> }),
            )
        }
        onNodeWithText("Sohbete gir").assertExists()
        onNodeWithText("Bu numaradan henüz bölüm yok.").assertExists()
        onNodeWithText("Arşiv").assertDoesNotExist()
    }

    @Test
    fun endingsCollectionListsEveryStory() = runComposeUiTest {
        val opened = mutableListOf<Triple<String, Int, String>>()
        val other = testStory.copy(id = "baska")
        setScreen {
            EndingsScreen(
                collections = listOf(StoryEndings(testStory, endings), StoryEndings(other, emptyList())),
                onBack = {},
                onOpenEnding = { storyId, season, endingId -> opened += Triple(storyId, season, endingId) },
            )
        }
        onNodeWithText("1/3").assertExists()
        onNodeWithText("???").assertExists()
        onNodeWithText("Sonlar sezon finaliyle açılır.").performScrollTo()
        onNodeWithTag("sonlar-baska").assertExists()
        onNodeWithText("Kutu açılır").performClick()
        onNodeWithText("Kaçış").performClick()
        assertEquals(listOf(Triple("testhikaye", 1, "a")), opened)
    }

    @Test
    fun archiveShowsItemsOrSaysItIsEmpty() = runComposeUiTest {
        var items by mutableStateOf<List<GalleryItem>?>(emptyList())
        var back = false
        setScreen { ArchiveScreen(testStory, items, onBack = { back = true }) }
        onNodeWithText("Arşiv henüz boş.").assertExists()
        items = listOf(GalleryItem("kayip_haberi", "liste_cumlesi"), GalleryItem("aile_fotografi", "uc_kisi"))
        onNodeWithTag("arsiv-kayip_haberi").assertExists()
        onNodeWithTag("arsiv-aile_fotografi").assertExists()
        onNodeWithText("Arşiv henüz boş.").assertDoesNotExist()
        onNodeWithText("Geri").performClick()
        assertTrue(back)
    }
}
