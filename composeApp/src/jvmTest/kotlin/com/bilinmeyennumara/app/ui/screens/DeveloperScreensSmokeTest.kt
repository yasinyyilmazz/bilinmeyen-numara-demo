package com.bilinmeyennumara.app.ui.screens

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import com.bilinmeyennumara.app.dev.EpisodeJump
import com.bilinmeyennumara.app.dev.JumpStory
import com.bilinmeyennumara.engine.model.EpisodeInfo
import com.bilinmeyennumara.engine.model.SeasonInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Geliştiricinin "Bölüme git" ekranı (K4). */
@OptIn(ExperimentalTestApi::class)
class DeveloperScreensSmokeTest {
    private val stories =
        listOf(
            JumpStory(
                testStory.id,
                testStory.title,
                listOf(
                    SeasonInfo(1, listOf(EpisodeInfo(1, "Kapı"), EpisodeInfo(2, "Işık"))),
                    // Sonraki sezonun 1. bölümüne atlanamaz; 2. bölümüne atlanabilir.
                    SeasonInfo(2, listOf(EpisodeInfo(1, "Dönüş"), EpisodeInfo(2, "Kule"))),
                ),
            ),
            JumpStory("bos", testStory.title, emptyList()),
        )

    @Test
    fun episodesAreListedAndAJumpIsConfirmedFirst() = runComposeUiTest {
        val jumps = mutableListOf<EpisodeJump>()
        setScreen { JumpToEpisodeScreen(stories, onBack = {}, onJump = { jumps += it }) }
        onNodeWithText("1. sezon, 1. bölüm: Kapı").assertExists()
        onNodeWithText("2. sezon, 1. bölüm: Dönüş").assertDoesNotExist()
        onNodeWithText("Yayında bölüm yok").performScrollTo()
        // Önce onay: vazgeçilirse kayda dokunulmaz.
        onNodeWithText("1. sezon, 2. bölüm: Işık").performScrollTo().performClick()
        onNodeWithText("Test hikâyesi kaydı bu bölümün başına alınacak. Bu hikâyedeki ilerleme silinir.").assertExists()
        onNodeWithText("Vazgeç").performClick()
        assertTrue(jumps.isEmpty())
        onNodeWithText("2. sezon, 2. bölüm: Kule").performScrollTo().performClick()
        onNodeWithText("Git").performClick()
        assertEquals(listOf(EpisodeJump(testStory.id, 2, 2)), jumps)
    }
}
