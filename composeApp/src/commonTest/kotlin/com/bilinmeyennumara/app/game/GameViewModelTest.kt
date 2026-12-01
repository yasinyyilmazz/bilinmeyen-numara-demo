package com.bilinmeyennumara.app.game

import com.bilinmeyennumara.app.analytics.GameAnalytics
import com.bilinmeyennumara.app.dev.jumpProgress
import com.bilinmeyennumara.app.store.Purchases
import com.bilinmeyennumara.app.ui.effects.EffectPulse
import com.bilinmeyennumara.content.EpisodeSource
import com.bilinmeyennumara.data.AppSettings
import com.bilinmeyennumara.data.EconomyChange
import com.bilinmeyennumara.data.EconomyRepository
import com.bilinmeyennumara.data.EconomyState
import com.bilinmeyennumara.data.EconomyUnreadableException
import com.bilinmeyennumara.data.KeyReason
import com.bilinmeyennumara.data.SaveRepository
import com.bilinmeyennumara.data.SettingsRepository
import com.bilinmeyennumara.data.credit
import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.economy.EconomyRules
import com.bilinmeyennumara.engine.model.CharacterDef
import com.bilinmeyennumara.engine.model.ChoiceOption
import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.Effect
import com.bilinmeyennumara.engine.model.EffectKind
import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.StoryIndex
import com.bilinmeyennumara.engine.model.Timeout
import com.bilinmeyennumara.engine.model.WaitDuration
import com.bilinmeyennumara.engine.play.VisibleOption
import com.bilinmeyennumara.engine.play.WaitSettings
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.HistoryEntry
import com.bilinmeyennumara.engine.save.PlayerSave
import com.bilinmeyennumara.engine.save.Stage
import com.bilinmeyennumara.engine.save.StoryProgress
import com.bilinmeyennumara.engine.save.WaitCause
import com.bilinmeyennumara.platform.PurchaseOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Oyun oturumu sanal zamanla. Bölümler:
 * ```
 * s1b1: @sahne koridor · Selin: orada mısın · ? Kimsin? -> x [bayrak merak] / ? Yazma. -> x
 *       == x · @bekle 1dk · @delil kapi ipucu=iz -> buldu · Selin: göremedin · @bolum_sonu
 *       == buldu · Selin: buldun · @bolum_sonu
 * s1b2: Selin: son · @son a
 * ```
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val start = 1_800_000_000_000L

    private fun episode(number: Int, nodes: List<Node>, labels: Map<String, Int>) = CompiledEpisode(
        formatVersion = Engine.STORY_FORMAT_VERSION,
        storyId = "ornek",
        season = 1,
        episode = number,
        title = "b$number",
        characters = listOf(CharacterDef("Selin", owner = true)),
        nodes = nodes,
        labels = labels,
    )

    private val b1 =
        episode(
            1,
            listOf(
                Node.Scene(1, "koridor", musicId = "gerilim"),
                Node.Message(2, "Selin", "orada mısın"),
                Node.ChoiceGroup(
                    3,
                    "giris#1",
                    listOf(ChoiceOption("Kimsin?", "x", listOf(Effect.SetFlag("merak", true))), ChoiceOption("Yazma.", "x")),
                ),
                // 3: x
                Node.Wait(5, WaitDuration.Relative(60), "Selin yazacak"),
                Node.Evidence(6, "kapi", "iz", "buldu"),
                Node.Message(7, "Selin", "göremedin"),
                Node.EndEpisode(8),
                // 7: buldu
                Node.Message(10, "Selin", "buldun"),
                Node.EndEpisode(11),
            ),
            mapOf("giris" to 0, "x" to 3, "buldu" to 7),
        )
    private val b2 = episode(2, listOf(Node.Message(1, "Selin", "son"), Node.EndSeason(2, "a")), mapOf("giris" to 0))

    private class FakeSaves(initial: PlayerSave = PlayerSave.empty()) : SaveRepository {
        val state = MutableStateFlow(initial)
        override val save: Flow<PlayerSave> = state

        override suspend fun update(transform: (PlayerSave) -> PlayerSave): PlayerSave {
            state.update(transform)
            return state.value
        }
    }

    /** [descriptions] hikâye dizininin görsel betimlemeleri (E9); boşsa dizin yok. */
    private class Episodes(private val all: List<CompiledEpisode>, private val descriptions: Map<String, String> = emptyMap()) :
        EpisodeSource {
        override suspend fun index(storyId: String): StoryIndex? =
            if (descriptions.isEmpty()) null else StoryIndex(Engine.STORY_FORMAT_VERSION, storyId, emptyList(), descriptions)

        override suspend fun episode(storyId: String, ref: EpisodeRef): CompiledEpisode? =
            all.firstOrNull { it.storyId == storyId && it.season == ref.season && it.episode == ref.episode }
    }

    private inner class TestClock : Clock {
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

    private class FakeSettings(initial: AppSettings) : SettingsRepository {
        val state = MutableStateFlow(initial)
        override val settings: Flow<AppSettings> = state

        override suspend fun update(transform: (AppSettings) -> AppSettings): AppSettings = state.updateAndGet(transform)
    }

    /**
     * [broken]: ekonomi kaydı okunamıyor (dosyaya dokunulmaz, oyun sürmeli). [writeMillis]: kayıt yazılırken geçen süre (disk).
     * [keys]: başlangıç bakiyesi.
     */
    private class FakeEconomy(used: Int = 0, private val broken: Boolean = false, private val writeMillis: Long = 0, keys: Int = 0) :
        EconomyRepository {
        var current: EconomyState =
            EconomyState(EconomyState.CURRENT_VERSION, used).let {
                if (keys >
                    0
                ) {
                    it.credit("hediye", keys, KeyReason.INSTALL_GIFT, 0).state
                } else {
                    it
                }
            }
        val used: Int get() = current.freeSkipsUsed
        override val state: Flow<EconomyState> = flow { emit(readable().current) }

        override suspend fun <T> transact(change: (EconomyState) -> EconomyChange<T>): T {
            delay(writeMillis)
            val next = change(readable().current)
            current = next.state
            return next.result
        }

        private fun readable(): FakeEconomy = if (broken) throw EconomyUnreadableException(IllegalStateException("bozuk")) else this
    }

    /** Mevcut testlerde bildirim sorusu daha önce sorulmuş sayılır: bölüm sonları E3'teki gibi doğrudan kart gösterir. */
    @Suppress("LongParameterList") // Test kurucusu: her test yalnız değiştirdiğini verir.
    private fun viewModel(
        saves: SaveRepository,
        episodes: List<CompiledEpisode> = listOf(b1, b2),
        settings: SettingsRepository = FakeSettings(AppSettings(notificationPromptShown = true)),
        economy: EconomyRepository = FakeEconomy(),
        descriptions: Map<String, String> = emptyMap(),
        club: Boolean = false,
        analytics: GameAnalytics = GameAnalytics.None,
        playback: PlaybackMode = PlaybackMode.Normal,
    ) = GameViewModel(
        "ornek",
        GameServices(
            saves,
            Episodes(episodes, descriptions),
            { WaitSettings(TimeZone.UTC) },
            TestClock(),
            OnboardingRules(Episodes(episodes, descriptions), settings),
            GameEconomy(economy, EconomyRules(), ClubPurchases(club), { LocalDate(2026, 11, 12) }),
            analytics,
            playback,
        ),
    )

    /** Yalnız Kulüp üyeliği olan mağaza. */
    private class ClubPurchases(club: Boolean) : Purchases {
        override val prices: Flow<Map<String, String>> = flowOf(emptyMap())
        override val clubActive: Flow<Boolean> = flowOf(club)
        override val purchased: Flow<Set<String>> = flowOf(emptySet())

        override suspend fun buy(productId: String): PurchaseOutcome = PurchaseOutcome.UNAVAILABLE

        override suspend fun restore(): PurchaseOutcome = PurchaseOutcome.UNAVAILABLE
    }

    private fun GameViewModel.texts() = state.value.history.map {
        if (it is HistoryEntry.Message) it.text else (it as HistoryEntry.Choice).text
    }

    private fun TestScope.settle() = runCurrent()

    /** Ekrandaki o anki soruya verilen eylem (düğmenin yaptığı gibi). */
    private fun GameViewModel.sendNow(action: GameAction) = send(state.value.promptId, action)

    @Test
    fun aTapMeantForAnEarlierPromptIsIgnored() = runTest(dispatcher) {
        val vm = viewModel(FakeSaves())
        advanceTimeBy(1_000)
        settle()
        val choiceId = vm.state.value.promptId
        vm.send(choiceId, GameAction.Choose(1))
        settle()
        assertIs<GamePrompt.Wait>(vm.state.value.prompt)
        // Seçim kartına çift dokunuş ya da geç gelen dokunuş: bekleme sorusu değil, atlanmaz.
        vm.send(choiceId, GameAction.SkipWait)
        vm.send(choiceId, GameAction.Choose(0))
        settle()
        assertIs<GamePrompt.Wait>(vm.state.value.prompt)
        assertEquals(listOf("orada mısın", "Yazma."), vm.texts())
        vm.sendNow(GameAction.SkipWait)
        settle()
        assertEquals(GamePrompt.Evidence("kapi", "iz"), vm.state.value.prompt)
    }

    @Test
    fun messageAppearsAfterTypingAndIsSavedImmediately() = runTest(dispatcher) {
        val saves = FakeSaves()
        val vm = viewModel(saves)
        settle()
        assertEquals("Selin", vm.state.value.typing)
        assertEquals(emptyList(), vm.texts())
        assertEquals(Stage("koridor", "gerilim"), vm.state.value.stage)
        advanceTimeBy(940) // "orada mısın": 500 + 11 × 40 ms
        settle()
        assertNull(vm.state.value.typing)
        assertEquals(listOf("orada mısın"), vm.texts())
        assertEquals(listOf("orada mısın"), saves.state.value.progress("ornek").history.map { (it as HistoryEntry.Message).text })
    }

    @Test
    fun wholeEpisodeWithChoiceWaitAndEvidenceThenTheNextEpisode() = runTest(dispatcher) {
        val saves = FakeSaves()
        val vm = viewModel(saves)
        advanceTimeBy(1_000)
        settle()
        assertEquals(
            GamePrompt.Choice(
                listOf(VisibleOption(0, "Kimsin?", remembered = true), VisibleOption(1, "Yazma.")),
                deadlineEpochMillis = null,
            ),
            vm.state.value.prompt,
        )
        vm.sendNow(GameAction.Choose(0))
        settle()
        val wait = assertIs<GamePrompt.Wait>(vm.state.value.prompt)
        assertEquals(GamePrompt.Wait(wait.untilEpochMillis, 60_000, "Selin yazacak", WaitCause.SCRIPT), wait)
        assertEquals(setOf("merak"), saves.state.value.progress("ornek").flags)
        // Bekleme bitince akış kendiliğinden sürer.
        advanceTimeBy(60_000)
        settle()
        assertEquals(GamePrompt.Evidence("kapi", "iz"), vm.state.value.prompt)
        vm.sendNow(GameAction.AnswerEvidence(found = true))
        advanceTimeBy(5_000)
        settle()
        assertEquals(listOf("orada mısın", "Kimsin?", "buldun"), vm.texts())
        assertEquals(GamePrompt.EpisodeEnd(endingId = null, hasNext = true, canReplay = true), vm.state.value.prompt)
        vm.sendNow(GameAction.NextEpisode)
        advanceTimeBy(5_000)
        settle()
        assertEquals(GamePrompt.EpisodeEnd(endingId = "a", hasNext = false, canReplay = true), vm.state.value.prompt)
        assertEquals(listOf("orada mısın", "Kimsin?", "buldun", "son"), vm.texts())
        assertEquals("a", saves.state.value.progress("ornek").endingOf(1))
    }

    @Test
    fun waitCanBeSkippedAndUnexpectedActionsAreIgnored() = runTest(dispatcher) {
        val vm = viewModel(FakeSaves())
        advanceTimeBy(1_000)
        settle()
        vm.sendNow(GameAction.NextEpisode) // seçim beklenirken yok sayılır
        settle()
        assertIs<GamePrompt.Choice>(vm.state.value.prompt)
        vm.sendNow(GameAction.Choose(1))
        settle()
        assertIs<GamePrompt.Wait>(vm.state.value.prompt)
        vm.sendNow(GameAction.SkipWait)
        settle()
        assertEquals(GamePrompt.Evidence("kapi", "iz"), vm.state.value.prompt)
        vm.sendNow(GameAction.AnswerEvidence(found = false))
        advanceTimeBy(5_000)
        settle()
        assertEquals(listOf("orada mısın", "Yazma.", "göremedin"), vm.texts())
    }

    @Test
    fun quickModeShortensTypingAndSkipsWaitsWithoutAsking() = runTest(dispatcher) {
        val saves = FakeSaves()
        val vm = viewModel(saves, playback = QuickPlayback(QuickMode().apply { set(true) }))
        settle()
        // "orada mısın": 940 ms yerine 94 ms "yazıyor…".
        advanceTimeBy(93)
        settle()
        assertEquals("Selin", vm.state.value.typing)
        advanceTimeBy(1)
        settle()
        assertEquals(listOf("orada mısın"), vm.texts())
        vm.sendNow(GameAction.Choose(1))
        settle()
        // Bir dakikalık bekleme soru gösterilmeden atlanır, akış delile geçer.
        assertEquals(GamePrompt.Evidence("kapi", "iz"), vm.state.value.prompt)
        assertNull(saves.state.value.progress("ornek").pendingWait)
    }

    @Test
    fun aJumpedSaveShowsTheEndCardThenStartsTheEpisode() = runTest(dispatcher) {
        // Geliştiricinin "Bölüme git"i (K4): 2. bölüme atlanmış kayıt, önceki bölümün sonu kartından başlar.
        val saves = FakeSaves(PlayerSave.empty().withProgress("ornek", checkNotNull(jumpProgress(1, 2))))
        val vm = viewModel(saves)
        settle()
        assertEquals(GamePrompt.EpisodeEnd(endingId = null, hasNext = true), vm.state.value.prompt)
        vm.sendNow(GameAction.NextEpisode)
        advanceTimeBy(5_000)
        settle()
        assertEquals(listOf("son"), vm.texts())
        assertEquals(GamePrompt.EpisodeEnd(endingId = "a", hasNext = false, canReplay = true), vm.state.value.prompt)
    }

    @Test
    fun reopeningContinuesFromTheSave() = runTest(dispatcher) {
        val saves = FakeSaves()
        val first = viewModel(saves)
        advanceTimeBy(1_000)
        settle()
        first.sendNow(GameAction.Choose(0))
        settle()
        // Ekran kapandı, aynı kayıtla yeni ekran açıldı: bekleme sürüyor, geçmiş yerinde.
        val second = viewModel(saves)
        settle()
        assertEquals(listOf("orada mısın", "Kimsin?"), second.texts())
        assertIs<GamePrompt.Wait>(second.state.value.prompt)
    }

    @Test
    fun finishedEpisodeShowsTheEndCardWhenReopened() = runTest(dispatcher) {
        val saves = FakeSaves()
        val vm = viewModel(saves, episodes = listOf(b2.copy(episode = 1)))
        advanceTimeBy(5_000)
        settle()
        assertEquals(GamePrompt.EpisodeEnd("a", hasNext = false, canReplay = true), vm.state.value.prompt)
        val again = viewModel(saves, episodes = listOf(b2.copy(episode = 1)))
        settle()
        assertEquals(GamePrompt.EpisodeEnd("a", hasNext = false, canReplay = true), again.state.value.prompt)
        assertEquals(listOf("son"), again.texts())
    }

    @Test
    fun effectsArePulsedOnceEachAndNotSaved() = runTest(dispatcher) {
        val effects =
            episode(
                1,
                listOf(
                    Node.VisualEffect(1, EffectKind.SHAKE),
                    Node.VisualEffect(2, EffectKind.SHAKE),
                    Node.Pause(3, 1),
                    Node.VisualEffect(4, EffectKind.GLITCH),
                    Node.EndEpisode(5),
                ),
                mapOf("giris" to 0),
            )
        val saves = FakeSaves()
        val vm = viewModel(saves, episodes = listOf(effects))
        settle()
        // Aynı efekt art arda gelse de yeni bir kimlikle yeniden oynar.
        assertEquals(EffectPulse(EffectKind.SHAKE, 2), vm.state.value.effect)
        advanceTimeBy(1_500)
        settle()
        assertEquals(EffectPulse(EffectKind.GLITCH, 3), vm.state.value.effect)
        // Uygulama yeniden açılınca efekt yeniden oynamaz.
        val reopened = viewModel(saves, episodes = listOf(effects))
        settle()
        assertNull(reopened.state.value.effect)
    }

    @Test
    fun storyWithoutEpisodesIsComingSoon() = runTest(dispatcher) {
        val vm = viewModel(FakeSaves(), episodes = emptyList())
        settle()
        assertEquals(GamePrompt.ComingSoon, vm.state.value.prompt)
        assertEquals(false, vm.state.value.loading)
    }

    @Test
    fun missingEpisodeOfAStartedStoryIsBroken() = runTest(dispatcher) {
        val started = PlayerSave.empty().withProgress("ornek", StoryProgress(position = com.bilinmeyennumara.engine.save.Position(1, 3, 0)))
        val vm = viewModel(FakeSaves(started))
        settle()
        assertEquals(GameFailure.BROKEN, vm.state.value.failure)
    }

    // --- E8: "Selin bunu hatırlayacak" etiketi (§5.3) ---

    @Test
    fun effectfulChoiceShowsTheMemoryNote() = runTest(dispatcher) {
        val vm = viewModel(FakeSaves())
        advanceTimeBy(1_000)
        settle()
        vm.sendNow(GameAction.Choose(0)) // "Kimsin?" [bayrak merak]
        settle()
        assertEquals("Selin", vm.state.value.memoryNote?.name)
    }

    /** Gözden geçirme bulgusu: gösterilen etiket durumdan silinir; yeni bir etiket eski kimlikle silinmez. */
    @Test
    fun memoryNoteIsClearedOnceShown() = runTest(dispatcher) {
        val vm = viewModel(FakeSaves())
        advanceTimeBy(1_000)
        settle()
        vm.sendNow(GameAction.Choose(0))
        settle()
        val note = vm.state.value.memoryNote ?: error("etiket yok")
        vm.memoryNoteShown(note.id + 1) // başka (eski/yeni) etiket: dokunulmaz
        assertEquals(note, vm.state.value.memoryNote)
        vm.memoryNoteShown(note.id)
        assertNull(vm.state.value.memoryNote)
    }

    @Test
    fun plainChoiceShowsNoMemoryNote() = runTest(dispatcher) {
        val vm = viewModel(FakeSaves())
        advanceTimeBy(1_000)
        settle()
        vm.sendNow(GameAction.Choose(1)) // "Yazma." etkisiz
        settle()
        assertNull(vm.state.value.memoryNote)
    }

    @Test
    fun timedOutChoiceShowsNoMemoryNote() = runTest(dispatcher) {
        val timed =
            episode(
                1,
                listOf(
                    Node.ChoiceGroup(
                        1,
                        "giris#1",
                        listOf(ChoiceOption("Kimsin?", "x", listOf(Effect.SetFlag("merak", true)))),
                        Timeout(60, "x"),
                    ),
                    // 1: x
                    Node.Message(3, "Selin", "cevap vermedin"),
                    Node.EndEpisode(4),
                ),
                mapOf("giris" to 0, "x" to 1),
            )
        val vm = viewModel(FakeSaves(), episodes = listOf(timed))
        settle()
        assertIs<GamePrompt.Choice>(vm.state.value.prompt)
        advanceTimeBy(65_000)
        settle()
        assertNull(vm.state.value.memoryNote)
        assertEquals(listOf("cevap vermedin"), vm.texts())
    }

    // --- E8: ücretsiz atlama (§5.4) ---

    /** b1'i "Yazma." ile beklemeye kadar oynatır. */
    private fun TestScope.untilTheWait(vm: GameViewModel) {
        advanceTimeBy(1_000)
        settle()
        vm.sendNow(GameAction.Choose(1))
        settle()
        assertIs<GamePrompt.Wait>(vm.state.value.prompt)
    }

    @Test
    fun freeSkipEndsTheWaitAndUsesOneSkip() = runTest(dispatcher) {
        val economy = FakeEconomy()
        val vm = viewModel(FakeSaves(), economy = economy)
        untilTheWait(vm)
        vm.sendNow(GameAction.FreeSkip)
        settle()
        assertEquals(GamePrompt.Evidence("kapi", "iz"), vm.state.value.prompt)
        assertEquals(1, economy.used)
    }

    @Test
    fun freeSkipIsRefusedWhenNoneAreLeft() = runTest(dispatcher) {
        val economy = FakeEconomy(used = 3)
        val vm = viewModel(FakeSaves(), economy = economy)
        untilTheWait(vm)
        vm.sendNow(GameAction.FreeSkip)
        settle()
        assertIs<GamePrompt.Wait>(vm.state.value.prompt)
        assertEquals(3, economy.used)
    }

    @Test
    fun doubleTapOnFreeSkipUsesOneSkip() = runTest(dispatcher) {
        val economy = FakeEconomy()
        val vm = viewModel(FakeSaves(), economy = economy)
        untilTheWait(vm)
        val waitId = vm.state.value.promptId
        vm.send(waitId, GameAction.FreeSkip)
        vm.send(waitId, GameAction.FreeSkip)
        settle()
        assertEquals(GamePrompt.Evidence("kapi", "iz"), vm.state.value.prompt)
        assertEquals(1, economy.used)
    }

    /** Gözden geçirme bulgusu: süre tam biterken basılan ücretsiz atlama oyunu "bozuk" ekranına düşürmemeli. */
    @Test
    fun freeSkipStillWorksWhenTheWaitEndsWhileTheSkipIsSaved() = runTest(dispatcher) {
        val economy = FakeEconomy(writeMillis = 120_000) // bekleme 60 sn; hak yazılırken biter
        val vm = viewModel(FakeSaves(), economy = economy)
        untilTheWait(vm)
        vm.sendNow(GameAction.FreeSkip)
        advanceTimeBy(130_000)
        settle()
        assertNull(vm.state.value.failure)
        assertEquals(GamePrompt.Evidence("kapi", "iz"), vm.state.value.prompt)
    }

    @Test
    fun brokenEconomyDoesNotStopTheGame() = runTest(dispatcher) {
        val vm = viewModel(FakeSaves(), economy = FakeEconomy(broken = true))
        untilTheWait(vm)
        vm.sendNow(GameAction.FreeSkip)
        settle()
        assertIs<GamePrompt.Wait>(vm.state.value.prompt)
        assertNull(vm.state.value.failure)
    }

    // --- H2: anahtar, reklam ve Kulüp ile atlama ---

    @Test
    fun keySkipEndsTheWaitAndSpendsByRemainingTime() = runTest(dispatcher) {
        val economy = FakeEconomy(keys = 5)
        val vm = viewModel(FakeSaves(), economy = economy)
        untilTheWait(vm)
        vm.sendNow(GameAction.KeySkip)
        settle()
        assertEquals(GamePrompt.Evidence("kapi", "iz"), vm.state.value.prompt)
        // 60 sn kaldı: 30 dakikadan kısa → 1 anahtar.
        assertEquals(4, economy.current.keys)
        assertEquals(KeyReason.SKIP, economy.current.transactions.last().reason)
    }

    @Test
    fun keySkipWithoutBalanceDoesNothing() = runTest(dispatcher) {
        val economy = FakeEconomy(keys = 0)
        val vm = viewModel(FakeSaves(), economy = economy)
        untilTheWait(vm)
        vm.sendNow(GameAction.KeySkip)
        settle()
        assertIs<GamePrompt.Wait>(vm.state.value.prompt)
        assertEquals(0, economy.current.keys)
    }

    /** F4: reklam 30 dakika kısaltır; kalan süre bundan azsa bekleme biter. Günlük sayaç ekonomi kaydında. */
    @Test
    fun adEndsAShortWaitAndIsCounted() = runTest(dispatcher) {
        val economy = FakeEconomy()
        val saves = FakeSaves()
        val vm = viewModel(saves, economy = economy)
        untilTheWait(vm)
        vm.sendNow(GameAction.AdShorten)
        settle()
        assertEquals(GamePrompt.Evidence("kapi", "iz"), vm.state.value.prompt)
        assertEquals(1, economy.current.adsWatchedOn("2026-11-12"))
    }

    @Test
    fun adIsRefusedAfterTenToday() = runTest(dispatcher) {
        val economy = FakeEconomy().apply { current = current.copy(adsDay = "2026-11-12", adsWatched = 10) }
        val vm = viewModel(FakeSaves(), economy = economy)
        untilTheWait(vm)
        vm.sendNow(GameAction.AdShorten)
        settle()
        assertIs<GamePrompt.Wait>(vm.state.value.prompt)
    }

    /** H4: Kulüp üyesi sınırsız atlar; üye değilse (abonelik bittiyse) atlanmaz. */
    @Test
    fun clubSkipOnlyForMembers() = runTest(dispatcher) {
        val member = viewModel(FakeSaves(), club = true)
        untilTheWait(member)
        member.sendNow(GameAction.ClubSkip)
        settle()
        assertEquals(GamePrompt.Evidence("kapi", "iz"), member.state.value.prompt)
        val former = viewModel(FakeSaves(), club = false)
        untilTheWait(former)
        former.sendNow(GameAction.ClubSkip)
        settle()
        assertIs<GamePrompt.Wait>(former.state.value.prompt)
    }

    /** F6: oturum olayları doğru sırada ve kişisel veri olmadan atılır. */
    @Test
    fun sessionLogsStoryChoiceWaitAndSkip() = runTest(dispatcher) {
        val events = mutableListOf<Pair<String, Map<String, Any>>>()
        val vm =
            viewModel(FakeSaves(), economy = FakeEconomy(), analytics = GameAnalytics({ name, params -> events += name to params }, {}))
        untilTheWait(vm)
        vm.sendNow(GameAction.FreeSkip)
        settle()
        assertEquals(listOf("story_start", "choice_made", "wait_started", "wait_skipped"), events.map { it.first })
        assertEquals(mapOf("story_id" to "ornek", "method" to "free"), events.last().second)
        assertEquals(1L, events[2].second["minutes"])
    }

    // --- E8: bildirim izni sorusu (§5.5) ---

    private val short = episode(1, listOf(Node.Message(1, "Selin", "merhaba"), Node.EndEpisode(2)), mapOf("giris" to 0))

    @Test
    fun firstEpisodeEndAsksAboutNotificationsOnce() = runTest(dispatcher) {
        val settings = FakeSettings(AppSettings(notifications = false))
        val vm = viewModel(FakeSaves(), episodes = listOf(short, b2), settings = settings)
        advanceTimeBy(5_000)
        settle()
        assertEquals(GamePrompt.NotificationQuestion("Selin"), vm.state.value.prompt)
        vm.sendNow(GameAction.AnswerNotification(enabled = true))
        settle()
        assertEquals(true, settings.state.value.notifications)
        assertEquals(true, settings.state.value.notificationPromptShown)
        assertEquals(GamePrompt.EpisodeEnd(endingId = null, hasNext = true, canReplay = true), vm.state.value.prompt)
        vm.sendNow(GameAction.NextEpisode)
        advanceTimeBy(5_000)
        settle()
        // İkinci bölüm sonunda soru yok.
        assertEquals(GamePrompt.EpisodeEnd(endingId = "a", hasNext = false, canReplay = true), vm.state.value.prompt)
    }

    @Test
    fun notNowTurnsNotificationsOff() = runTest(dispatcher) {
        val settings = FakeSettings(AppSettings(notifications = true))
        val vm = viewModel(FakeSaves(), episodes = listOf(short), settings = settings)
        advanceTimeBy(5_000)
        settle()
        vm.sendNow(GameAction.AnswerNotification(enabled = false))
        settle()
        assertEquals(false, settings.state.value.notifications)
        assertEquals(true, settings.state.value.notificationPromptShown)
    }

    @Test
    fun unansweredQuestionReturnsWhenTheChatReopens() = runTest(dispatcher) {
        val saves = FakeSaves()
        val settings = FakeSettings(AppSettings())
        val first = viewModel(saves, episodes = listOf(short), settings = settings)
        advanceTimeBy(5_000)
        settle()
        assertEquals(GamePrompt.NotificationQuestion("Selin"), first.state.value.prompt)
        // Cevaplanmadan kapandı; bölüm kayıtta bitmiş. Sohbet yeniden açılınca soru yine gelir.
        val again = viewModel(saves, episodes = listOf(short), settings = settings)
        settle()
        assertEquals(GamePrompt.NotificationQuestion("Selin"), again.state.value.prompt)
    }

    // --- E9: ekran okuyucu ---

    /** b1'i delil sorusuna kadar oynatır ("Yazma." → bekleme atlanır → delil). */
    private fun TestScope.untilTheEvidence(vm: GameViewModel) {
        untilTheWait(vm)
        vm.sendNow(GameAction.SkipWait)
        settle()
        assertEquals(GamePrompt.Evidence("kapi", "iz"), vm.state.value.prompt)
    }

    @Test
    fun descriptionsComeFromTheIndex() = runTest(dispatcher) {
        val vm = viewModel(FakeSaves(), descriptions = mapOf("kapi/iz" to "Kapının altında ayak izi"))
        settle()
        assertEquals(mapOf("kapi/iz" to "Kapının altında ayak izi"), vm.state.value.descriptions)
    }

    /** İnceleme odağı 2: aynı soru için ikinci çağrı (yeniden çizim) ikinci cevap göndermez; akış "bulundu" dalına gider. */
    @Test
    fun screenReaderAnswersEvidenceOnce() = runTest(dispatcher) {
        val vm = viewModel(FakeSaves())
        untilTheEvidence(vm)
        val evidenceId = vm.state.value.promptId
        vm.evidenceFoundByScreenReader(evidenceId)
        vm.evidenceFoundByScreenReader(evidenceId)
        advanceTimeBy(5_000)
        settle()
        assertEquals(listOf("orada mısın", "Yazma.", "buldun"), vm.texts())
        assertEquals(1, vm.state.value.evidenceNote?.id)
    }

    @Test
    fun evidenceNoteCarriesTheRegionDescription() = runTest(dispatcher) {
        val vm = viewModel(FakeSaves(), descriptions = mapOf("kapi/iz" to "Kapının altında ayak izi"))
        untilTheEvidence(vm)
        vm.evidenceFoundByScreenReader(vm.state.value.promptId)
        settle()
        assertEquals("Kapının altında ayak izi", vm.state.value.evidenceNote?.description)
        vm.evidenceNoteShown(vm.state.value.evidenceNote?.id ?: error("not yok"))
        assertNull(vm.state.value.evidenceNote)
    }

    @Test
    fun screenReaderDoesNothingOutsideEvidence() = runTest(dispatcher) {
        val vm = viewModel(FakeSaves())
        advanceTimeBy(1_000)
        settle()
        vm.evidenceFoundByScreenReader(vm.state.value.promptId) // seçim sorusu: yok sayılır
        settle()
        assertIs<GamePrompt.Choice>(vm.state.value.prompt)
        assertNull(vm.state.value.evidenceNote)
    }
}
