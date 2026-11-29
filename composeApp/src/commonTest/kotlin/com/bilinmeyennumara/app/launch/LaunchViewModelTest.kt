package com.bilinmeyennumara.app.launch

import com.bilinmeyennumara.app.story.BuiltInStoryCatalog
import com.bilinmeyennumara.content.EpisodeSource
import com.bilinmeyennumara.data.AppSettings
import com.bilinmeyennumara.data.SaveRepository
import com.bilinmeyennumara.data.SaveUnreadableException
import com.bilinmeyennumara.data.SettingsRepository
import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.model.CharacterDef
import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.StoryIndex
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.PlayerSave
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Açılış ekranının akışı (E8 §3, §5.1): uyarı → ayar yazılır → varılacak ekran. */
@OptIn(ExperimentalCoroutinesApi::class)
class LaunchViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val testEpisode =
        CompiledEpisode(
            formatVersion = Engine.STORY_FORMAT_VERSION,
            storyId = "testhikaye",
            season = 1,
            episode = 1,
            title = "b1",
            characters = listOf(CharacterDef("Selin", owner = true)),
            nodes = listOf(Node.Message(1, "Selin", "orada mısın"), Node.EndEpisode(2)),
            labels = mapOf("giris" to 0),
        )
    private val intro = LaunchDestination.Intro("testhikaye", NotificationPreview.Text("orada mısın"))

    /** Diskten okuma hatası gibi beklenmedik bir hata. */
    private class DiskFailure : Exception("disk")

    /** [save] null: kayıt okunamıyor ([failure] ile). */
    private class FakeSaves(save: PlayerSave?, failure: Throwable = SaveUnreadableException(IllegalStateException("bozuk"))) :
        SaveRepository {
        override val save: Flow<PlayerSave> = if (save == null) flow { throw failure } else flowOf(save)

        override suspend fun update(transform: (PlayerSave) -> PlayerSave): PlayerSave = error("Açılış kayda yazmaz")
    }

    private class FakeSettings(initial: AppSettings) : SettingsRepository {
        val state = MutableStateFlow(initial)
        override val settings: Flow<AppSettings> = state

        override suspend fun update(transform: (AppSettings) -> AppSettings): AppSettings = state.updateAndGet(transform)
    }

    private inner class Episodes : EpisodeSource {
        override suspend fun index(storyId: String): StoryIndex? = null

        override suspend fun episode(storyId: String, ref: EpisodeRef): CompiledEpisode? = testEpisode.takeIf { storyId == "testhikaye" }
    }

    private fun viewModel(settings: FakeSettings, save: PlayerSave? = PlayerSave.empty(), saves: SaveRepository = FakeSaves(save)) =
        LaunchViewModel(BuiltInStoryCatalog(includeTestStory = true), saves, settings, Episodes())

    @Test
    fun newInstallAsksForTheWarningFirst() = runTest(dispatcher) {
        val vm = viewModel(FakeSettings(AppSettings()))
        runCurrent()
        assertEquals(LaunchUiState.Warning(intro), vm.state.value)
    }

    @Test
    fun reducingEffectsIsSavedBeforeMovingOn() = runTest(dispatcher) {
        val settings = FakeSettings(AppSettings())
        val vm = viewModel(settings)
        runCurrent()
        vm.answerWarning(reduceEffects = true)
        runCurrent()
        assertEquals(true, settings.state.value.reduceEffects)
        assertEquals(true, settings.state.value.photosensitivityNoticeShown)
        assertEquals(LaunchUiState.Go(intro), vm.state.value)
    }

    @Test
    fun continuingKeepsEffectsOn() = runTest(dispatcher) {
        val settings = FakeSettings(AppSettings())
        val vm = viewModel(settings)
        runCurrent()
        vm.answerWarning(reduceEffects = false)
        runCurrent()
        assertEquals(false, settings.state.value.reduceEffects)
        assertEquals(true, settings.state.value.photosensitivityNoticeShown)
    }

    @Test
    fun noticeAlreadyShownGoesStraightOn() = runTest(dispatcher) {
        val vm = viewModel(FakeSettings(AppSettings(photosensitivityNoticeShown = true)))
        runCurrent()
        assertEquals(LaunchUiState.Go(intro), vm.state.value)
    }

    @Test
    fun unreadableSaveGoesToTheInbox() = runTest(dispatcher) {
        val vm = viewModel(FakeSettings(AppSettings(photosensitivityNoticeShown = true)), save = null)
        runCurrent()
        assertEquals(LaunchUiState.Go(LaunchDestination.Inbox), vm.state.value)
    }

    /** Gözden geçirme bulgusu: beklenmedik bir okuma hatası açılışı çökertmez, mesaj kutusu açılır. */
    @Test
    fun unexpectedSaveErrorGoesToTheInbox() = runTest(dispatcher) {
        val vm = viewModel(FakeSettings(AppSettings(photosensitivityNoticeShown = true)), saves = FakeSaves(null, DiskFailure()))
        runCurrent()
        assertEquals(LaunchUiState.Go(LaunchDestination.Inbox), vm.state.value)
    }
}
