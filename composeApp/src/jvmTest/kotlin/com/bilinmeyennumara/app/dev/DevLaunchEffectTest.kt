package com.bilinmeyennumara.app.dev

import androidx.compose.material3.Text
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** adb'den gelen geliştirici isteği (K4): uygulanırken istek temizlense de yarıda kesilmez; ekran ondan sonra çizilir. */
@OptIn(ExperimentalTestApi::class)
class DevLaunchEffectTest {
    @Test
    fun aSlowRequestIsAppliedToTheEndBeforeTheScreenIsShown() = runComposeUiTest {
        val launch = DevLaunch(quick = true, jump = EpisodeJump("gece0312", 1, 2))
        val pending = MutableStateFlow<DevLaunch?>(launch)
        val applied = mutableListOf<DevLaunch>()
        setContent {
            // Kayda yazmak gibi zaman alan bir iş: istek alınınca akış temizlenir, iş sürerken iptal edilmemeli.
            val ready = rememberDevLaunchApplied(pending) {
                delay(300)
                applied += it
            }
            if (ready) Text("hazır")
        }
        waitUntil(timeoutMillis = 5_000) { applied.isNotEmpty() }
        onNodeWithText("hazır").assertExists()
        assertEquals(listOf(launch), applied)
        assertNull(pending.value)
    }

    @Test
    fun withoutARequestTheScreenIsShownAtOnce() = runComposeUiTest {
        val pending = MutableStateFlow<DevLaunch?>(null)
        var calls = 0
        setContent { if (rememberDevLaunchApplied(pending) { calls++ }) Text("hazır") }
        onNodeWithText("hazır").assertExists()
        assertEquals(0, calls)
    }

    @Test
    fun aLaterRequestIsAppliedToo() = runComposeUiTest {
        val pending = MutableStateFlow<DevLaunch?>(null)
        val applied = mutableListOf<DevLaunch>()
        setContent { if (rememberDevLaunchApplied(pending) { applied += it }) Text("hazır") }
        onNodeWithText("hazır").assertExists()
        val later = DevLaunch(quick = false, jump = null)
        pending.value = later
        waitUntil(timeoutMillis = 5_000) { applied.isNotEmpty() }
        assertEquals(listOf(later), applied)
    }
}
