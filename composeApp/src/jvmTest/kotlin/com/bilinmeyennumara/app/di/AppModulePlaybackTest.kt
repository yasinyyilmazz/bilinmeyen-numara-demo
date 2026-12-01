package com.bilinmeyennumara.app.di

import com.bilinmeyennumara.app.game.PlaybackMode
import com.bilinmeyennumara.app.game.QuickMode
import com.bilinmeyennumara.platform.JvmPlatformContext
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/** K4: hızlı test modu yalnız geliştirme sürümünde; yayın sürümü her zaman normal hızda oynatır. */
class AppModulePlaybackTest {
    private fun withKoin(developerTools: Boolean, block: (Koin) -> Unit) {
        val context = JvmPlatformContext(createTempDirectory("bn-koin").toFile())
        val app = koinApplication { modules(appModule(context, developerTools)) }
        try {
            block(app.koin)
        } finally {
            app.close()
        }
    }

    @Test
    fun releaseBuildPlaysAtNormalSpeedEvenIfTheSwitchIsOn() = withKoin(developerTools = false) { koin ->
        koin.get<QuickMode>().set(true)
        assertSame(PlaybackMode.Normal, koin.get<PlaybackMode>())
    }

    @Test
    fun developerBuildFollowsTheQuickModeSwitch() = withKoin(developerTools = true) { koin ->
        val mode = koin.get<PlaybackMode>()
        assertEquals(940, mode.typingMillis(940))
        koin.get<QuickMode>().set(true)
        assertEquals(94, mode.typingMillis(940))
    }
}
