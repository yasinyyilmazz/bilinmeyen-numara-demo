package com.bilinmeyennumara.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.story_testhikaye_number
import com.bilinmeyennumara.app.resources.story_testhikaye_tagline
import com.bilinmeyennumara.app.resources.story_testhikaye_title
import com.bilinmeyennumara.app.story.StoryInfo
import com.bilinmeyennumara.app.theme.BnTheme
import com.bilinmeyennumara.app.theme.StoryAccentScope
import com.bilinmeyennumara.app.theme.StoryAccents

/*
 * Arayüz duman testleri (E6): ekran gerçek temayla, masaüstünde (JVM) çizilir; temel öğeler görünür ve
 * dokunuşlar doğru eylemi verir. Ekranlar durumsuz: ViewModel yerine hazır veri verilir.
 */

/** Test hikâyesi (geliştirme sürümündeki dördüncü numara). */
internal val testStory =
    StoryInfo(
        id = "testhikaye",
        title = Res.string.story_testhikaye_title,
        tagline = Res.string.story_testhikaye_tagline,
        maskedNumber = Res.string.story_testhikaye_number,
        accent = StoryAccents.Developer,
    )

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.setScreen(content: @Composable () -> Unit) {
    setContent { BnTheme { StoryAccentScope(testStory.accent, content) } }
}

/** Yeni düğmeler bu kadar göründükten sonra dokunmaya açılır (GamePanels, SETTLE_MILLIS) ve çift dokunuş bu kadar beklenir. */
internal const val SETTLE_WAIT_MILLIS = 600L
