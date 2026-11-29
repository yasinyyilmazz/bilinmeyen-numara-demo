package com.bilinmeyennumara.app.inbox

import com.bilinmeyennumara.app.story.BuiltInStoryCatalog
import com.bilinmeyennumara.data.KeyWallet
import com.bilinmeyennumara.data.SaveRepository
import com.bilinmeyennumara.engine.save.PendingWait
import com.bilinmeyennumara.engine.save.PlayerSave
import com.bilinmeyennumara.engine.save.Position
import com.bilinmeyennumara.engine.save.StoryProgress
import com.bilinmeyennumara.engine.save.UnsupportedSaveVersionException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Clock
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class InboxViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    private class FakeSaves(initial: PlayerSave) : SaveRepository {
        val state = MutableStateFlow(initial)
        override val save: Flow<PlayerSave> = state

        override suspend fun update(transform: (PlayerSave) -> PlayerSave): PlayerSave {
            state.update(transform)
            return state.value
        }
    }

    private class FailingSaves(private val error: Throwable) : SaveRepository {
        override val save: Flow<PlayerSave> = flow { throw error }

        override suspend fun update(transform: (PlayerSave) -> PlayerSave): PlayerSave = throw error
    }

    private class Wallet(keys: Int) : KeyWallet {
        override val balance: Flow<Int> = flowOf(keys)
    }

    /** Test zamanlayıcısıyla ilerleyen saat. */
    private inner class TestClock(private val start: Long) : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(start + dispatcher.scheduler.currentTime)
    }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val now = 1_800_000_000_000L

    @Test
    fun showsEveryStoryFromTheRealSaveAndKeys() = runTest(dispatcher) {
        val saves = FakeSaves(PlayerSave.empty())
        val vm = InboxViewModel(saves, BuiltInStoryCatalog(), Wallet(12), TestClock(now))
        backgroundScope.launch { vm.state.collect {} }
        runCurrent()
        val ready = assertIs<InboxUiState.Ready>(vm.state.value)
        assertEquals(listOf("gece0312", "kayipsinyal", "ayla1998"), ready.entries.map { it.storyId })
        assertEquals(12, ready.keys)
        assertEquals(listOf(1, 1, 1), ready.entries.map { it.unread })
    }

    @Test
    fun countdownTicksAndTheWaitEndsWithoutANewSave() = runTest(dispatcher) {
        val waiting = StoryProgress(position = Position(1, 1, 3), pendingWait = PendingWait(now + 2_000, "Selin yazacak", now - 1_000))
        val saves = FakeSaves(PlayerSave.empty().withProgress("gece0312", waiting))
        val vm = InboxViewModel(saves, BuiltInStoryCatalog(), Wallet(0), TestClock(now))
        backgroundScope.launch { vm.state.collect {} }
        runCurrent()
        fun gece() = (vm.state.value as InboxUiState.Ready).entries.first().status
        assertEquals(2_000, (gece() as InboxStatus.Waiting).remainingMillis)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(1_000, (gece() as InboxStatus.Waiting).remainingMillis)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(InboxStatus.Wrote, gece())
    }

    @Test
    fun newSaveIsShownImmediately() = runTest(dispatcher) {
        val saves = FakeSaves(PlayerSave.empty())
        val vm = InboxViewModel(saves, BuiltInStoryCatalog(), Wallet(0), TestClock(now))
        backgroundScope.launch { vm.state.collect {} }
        runCurrent()
        saves.update { it.withProgress("ayla1998", StoryProgress(position = Position(1, 1, 0))) }
        runCurrent()
        assertEquals(InboxStatus.Ongoing, (vm.state.value as InboxUiState.Ready).entries.last().status)
    }

    @Test
    fun saveFromANewerVersionAsksForAnUpdate() = runTest(dispatcher) {
        val vm = InboxViewModel(FailingSaves(UnsupportedSaveVersionException(2, 1)), BuiltInStoryCatalog(), Wallet(0), TestClock(now))
        assertEquals(InboxUiState.NeedsUpdate, vm.state.first { it != InboxUiState.Loading })
    }

    @Test
    fun unreadableSaveIsReported() = runTest(dispatcher) {
        val vm = InboxViewModel(FailingSaves(IllegalStateException("bozuk")), BuiltInStoryCatalog(), Wallet(0), TestClock(now))
        assertEquals(InboxUiState.Unreadable, vm.state.first { it != InboxUiState.Loading })
    }
}
