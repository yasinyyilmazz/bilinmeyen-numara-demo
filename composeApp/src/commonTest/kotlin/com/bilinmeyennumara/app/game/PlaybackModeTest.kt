package com.bilinmeyennumara.app.game

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Oynatma hızı (K4): yayın ve varsayılan sürede değişiklik yok; geliştiricinin hızlı modunda ÷10, en az 60 ms. */
class PlaybackModeTest {
    @Test
    fun normalKeepsEveryDurationAndNeverSkipsWaits() {
        assertEquals(940, PlaybackMode.Normal.typingMillis(940))
        assertEquals(10_000, PlaybackMode.Normal.pauseMillis(10_000))
        assertFalse(PlaybackMode.Normal.autoSkipWaits)
    }

    @Test
    fun quickModeDividesByTenButNotBelowSixtyMillis() {
        val quick = QuickMode().apply { set(true) }
        val mode = QuickPlayback(quick)
        assertEquals(94, mode.typingMillis(940))
        assertEquals(1_000, mode.pauseMillis(10_000))
        // "Yazıyor…" bir an da olsa görünsün: kısa süreler 60 ms'nin altına inmez, zaten kısaysa uzamaz.
        assertEquals(60, mode.typingMillis(300))
        assertEquals(50, mode.typingMillis(50))
        assertEquals(0, mode.pauseMillis(0))
        assertTrue(mode.autoSkipWaits)
    }

    @Test
    fun quickPlaybackFollowsTheSwitchAtEveryCall() {
        val quick = QuickMode()
        val mode = QuickPlayback(quick)
        assertEquals(940, mode.typingMillis(940))
        assertFalse(mode.autoSkipWaits)
        quick.set(true)
        assertEquals(94, mode.typingMillis(940))
        quick.set(false)
        assertEquals(940, mode.typingMillis(940))
        assertFalse(mode.autoSkipWaits)
    }
}
