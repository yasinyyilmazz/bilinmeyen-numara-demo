package com.bilinmeyennumara.app.dev

import com.bilinmeyennumara.data.SaveRepository
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.PlayerSave
import com.bilinmeyennumara.engine.save.Position
import com.bilinmeyennumara.engine.save.StoryProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock

/** Geliştiricinin "Bölüme git"i ve adb açılış ek alanları (K4). */
class DeveloperToolsTest {
    private class FakeSaves(initial: PlayerSave) : SaveRepository {
        val state = MutableStateFlow(initial)
        override val save: Flow<PlayerSave> = state

        override suspend fun update(transform: (PlayerSave) -> PlayerSave): PlayerSave {
            state.update(transform)
            return state.value
        }
    }

    @Test
    fun theFirstEpisodeStartsTheStoryOver() {
        assertEquals(StoryProgress(), jumpProgress(1, 1))
    }

    @Test
    fun aLaterEpisodeIsTheNextOneAfterTheEndOfThePreviousEpisode() {
        val progress = checkNotNull(jumpProgress(1, 5))
        assertEquals(Position(1, 4, 0), progress.position)
        assertEquals((1..4).map { EpisodeRef(1, it) }.toSet(), progress.completedEpisodes)
        assertEquals(EpisodeRef(1, 5), progress.nextEpisode())
        // Geçmiş, bayraklar, güven ve şarj varsayılan.
        assertEquals(StoryProgress(position = progress.position, completedEpisodes = progress.completedEpisodes), progress)
    }

    @Test
    fun theFirstEpisodeOfALaterSeasonIsNotSupported() {
        assertNull(jumpProgress(2, 1))
        assertNull(jumpProgress(1, 0))
    }

    @Test
    fun jumpingChangesOnlyTheChosenStory() = runTest {
        val other = StoryProgress(position = Position(1, 2, 7), flags = setOf("anahtar"))
        val saves =
            FakeSaves(
                PlayerSave.empty()
                    .withProgress("gece0312", other)
                    .withProgress("kayipsinyal", StoryProgress(position = Position(1, 1, 3), trust = 2)),
            )
        val tools = DeveloperTools(saves, Clock.System)
        assertTrue(tools.jumpTo(EpisodeJump("kayipsinyal", 1, 3)))
        assertEquals(jumpProgress(1, 3), saves.state.value.progress("kayipsinyal"))
        assertEquals(other, saves.state.value.progress("gece0312"))
    }

    @Test
    fun anUnsupportedJumpLeavesTheSaveAlone() = runTest {
        val before = PlayerSave.empty().withProgress("ayla1998", StoryProgress(position = Position(1, 3, 9)))
        val saves = FakeSaves(before)
        assertFalse(DeveloperTools(saves, Clock.System).jumpTo(EpisodeJump("ayla1998", 2, 1)))
        assertEquals(before, saves.state.value)
    }

    @Test
    fun releaseBuildsReadNoExtras() {
        assertNull(DevLaunch.fromExtras(debuggable = false, quick = true, jump = "kayipsinyal:1:3"))
    }

    @Test
    fun extrasOfADeveloperBuild() {
        assertEquals(
            DevLaunch(quick = true, jump = EpisodeJump("kayipsinyal", 1, 3)),
            DevLaunch.fromExtras(debuggable = true, quick = true, jump = "kayipsinyal:1:3"),
        )
        assertEquals(DevLaunch(quick = false, jump = null), DevLaunch.fromExtras(debuggable = true, quick = false, jump = null))
        assertEquals(
            DevLaunch(quick = null, jump = EpisodeJump("gece0312", 1, 5)),
            DevLaunch.fromExtras(debuggable = true, quick = null, jump = " gece0312:1:5 "),
        )
        assertNull(DevLaunch.fromExtras(debuggable = true, quick = null, jump = null))
    }

    @Test
    fun aMalformedJumpIsIgnored() {
        listOf("x:1", "x:a:1", ":1:2", "x:0:1", "x:1:-2", "x:1:2:3", "").forEach { bad ->
            assertNull(DevLaunch.fromExtras(debuggable = true, quick = null, jump = bad), bad)
            assertEquals(DevLaunch(quick = true, jump = null), DevLaunch.fromExtras(debuggable = true, quick = true, jump = bad), bad)
        }
    }

    @Test
    fun aPendingRequestIsTakenOnce() {
        val launch = DevLaunch(quick = true, jump = null)
        DevLaunchRequests.pending.value = launch
        assertEquals(launch, DevLaunchRequests.consume())
        assertNull(DevLaunchRequests.consume())
    }
}
