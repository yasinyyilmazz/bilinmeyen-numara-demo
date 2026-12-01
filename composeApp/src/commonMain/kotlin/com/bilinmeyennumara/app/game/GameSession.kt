package com.bilinmeyennumara.app.game

import com.bilinmeyennumara.app.analytics.GameEvent
import com.bilinmeyennumara.app.story.indexOrNull
import com.bilinmeyennumara.app.ui.effects.EffectPulse
import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.play.EpisodePlayer
import com.bilinmeyennumara.engine.play.PlayEvent
import com.bilinmeyennumara.engine.play.WaitTimer
import com.bilinmeyennumara.engine.play.replayed
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.SkipMethod
import com.bilinmeyennumara.engine.save.StoryProgress
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Clock

/**
 * Bir sohbetin oynatılması (E3). Motoru adım adım ilerletir, karakterin mesajından önce "yazıyor…" süresini bekler,
 * her adımı hemen kayda yazar; seçim, bekleme, delil ve bölüm sonunda oyuncuyu bekler.
 *
 * Uygulama ne zaman kapanırsa kapansın kayıttan aynı yerden devam edilir: "yazıyor…" sırasında kapanırsa o mesaj
 * yeniden yazılır (motor deterministik). Ekrandan bağımsızdır; testte sanal zamanla çalışır.
 */
internal class GameSession(
    private val storyId: String,
    services: GameServices,
    private val actions: ReceiveChannel<GameInput>,
    private val publish: ((GameUiState) -> GameUiState) -> Unit,
) {
    private val saves = services.saves
    private val episodes = services.episodes
    private val waitSettings = services.waitSettings
    private lateinit var waits: WaitTimer
    private val clock = services.clock
    private val onboarding = services.onboarding
    private val economy = services.economy
    private val analytics = services.analytics
    private val playback = services.playback
    private var sessionStartMillis = 0L

    private lateinit var player: EpisodePlayer

    /** Oynanan bölüm (numara sahibinin adı için); bitmiş bölüm yeniden açıldıysa null. */
    private var episode: CompiledEpisode? = null
    private var progress = StoryProgress()
    private var promptId = 0

    /** Hikâyede oynanacak bir şey kalmayana kadar oynatır (sıradaki bölüm yayında değilse durur). */
    suspend fun run() {
        waits = WaitTimer(waitSettings.current())
        sessionStartMillis = clock.millis()
        progress = saves.save.first().progress(storyId)
        val index = episodes.indexOrNull(storyId)
        publish {
            it.copy(
                loading = false,
                history = progress.history,
                stage = progress.stage,
                battery = progress.battery,
                descriptions = index?.descriptions.orEmpty(),
                doors = index?.doors.orEmpty(),
            )
        }
        // Kaldığı bölümü açar; hiç başlanmadıysa ilk bölümü başlatır; bölüm bitmişse bölüm sonunu gösterir.
        val ref = progress.position?.let { EpisodeRef(it.season, it.episode) }
        var playing =
            when {
                ref == null -> load(progress.nextEpisode(), fresh = true)
                ref in progress.completedEpisodes -> endOfEpisode(progress.endingOf(ref.season), fromFlow = false)
                else -> load(ref, fresh = false)
            }
        while (playing) playing = advance()
    }

    /** Bölümü yükler. [fresh] ise baştan başlatır. Bölüm yayında değilse "yakında" gösterir ve false döner. */
    private suspend fun load(ref: EpisodeRef, fresh: Boolean): Boolean {
        val episode = episodes.episode(storyId, ref)
        if (episode == null) {
            check(fresh) { "Kayıttaki bölüm bulunamadı: s${ref.season}b${ref.episode}" }
            ask(GamePrompt.ComingSoon)
        } else {
            this.episode = episode
            player = EpisodePlayer(episode, waits)
            if (fresh && progress.position == null) analytics.log(GameEvent.StoryStart(storyId))
            if (fresh) commit(player.begin(progress))
        }
        return episode != null
    }

    /** Bir olay oynatır. Hikâyede oynanacak bir şey kalmadıysa false döner. */
    private suspend fun advance(): Boolean {
        val step = player.next(progress, clock.millis())
        return when (val event = step.event) {
            is PlayEvent.AwaitChoice -> awaitChoice(step.progress, event)

            is PlayEvent.Waiting -> awaitWait(step.progress, event)

            is PlayEvent.AwaitEvidence -> awaitEvidence(step.progress, event)

            is PlayEvent.SeasonEnded -> commit(step.progress).let { endOfEpisode(event.endingId, fromFlow = true) }

            PlayEvent.EpisodeEnded -> commit(step.progress).let { endOfEpisode(null, fromFlow = true) }

            // Mesaj, duraklama, efekt, sahne, telefon anı, müzik, ses, şarj, Arşiv: gösterilir, durum kayda geçer.
            else -> {
                present(event, publish, playback)
                commit(step.progress)
                true
            }
        }
    }

    private suspend fun awaitChoice(waiting: StoryProgress, event: PlayEvent.AwaitChoice): Boolean {
        commit(waiting)
        ask(GamePrompt.Choice(event.options, event.deadlineEpochMillis))
        val choice = actions.receiveUntil<GameAction.Choose>(promptId, event.deadlineEpochMillis, clock)
        ask(null)
        // Süre dolduysa seçim yok: motor bir sonraki adımda `@gecikme` etiketine geçer; etiket de çıkmaz.
        if (choice != null) {
            progress.position?.let {
                analytics.log(GameEvent.ChoiceMade(storyId, it.season, it.episode, event.choiceId, choice.index))
            }
            commit(player.choose(progress, choice.index, clock.millis()))
            // "X bunu hatırlayacak" (E8 §5.3): ad bölümün numara sahibinden.
            val remembered = event.options.firstOrNull { it.index == choice.index }?.remembered == true
            val owner = episode?.owner?.name
            if (remembered && owner != null) publish { it.withMemoryNote(owner) }
        }
        return true
    }

    private suspend fun awaitWait(waiting: StoryProgress, event: PlayEvent.Waiting): Boolean {
        commit(waiting)
        val total = waiting.pendingWait?.totalMillis ?: event.remainingMillis
        // Bu oturumda başlayan bekleme ölçülür; uygulama yeniden açılınca aynı bekleme yeniden sayılmaz.
        if ((waiting.pendingWait?.startedAtEpochMillis ?: 0) >= sessionStartMillis) {
            analytics.log(GameEvent.WaitStarted(storyId, total / MILLIS_PER_MINUTE))
        }
        // Geliştiricinin hızlı test modu (K4): soru gösterilmez, geliştirici atlaması (hak harcamaz) hemen uygulanır.
        val skip =
            if (playback.autoSkipWaits) {
                GameAction.SkipWait
            } else {
                ask(GamePrompt.Wait(event.untilEpochMillis, total, event.notification, event.cause))
                actions.receiveUntil<GameAction.SkipAction>(promptId, event.untilEpochMillis, clock).also { ask(null) }
            }
        // Tek an: hak düşülürken (disk yazması) bekleme biterse atlama yine o ana göre yapılır, "bitmiş bekleme" hatası olmaz.
        val now = clock.millis()
        val running = progress.pendingWait?.takeIf { !it.isOver(now) }
        if (skip != null && running != null) {
            val outcome = economy.outcome(skip, running.remainingMillis(now), now)
            when (outcome) {
                is SkipOutcome.Skip -> commit(waits.skip(progress, outcome.method, now))
                is SkipOutcome.Shorten -> commit(waits.shorten(progress, outcome.byMillis, SkipMethod.AD, now))
                null -> Unit
            }
            progress.pendingWait?.skippedBy?.takeIf { outcome != null }?.let { analytics.log(GameEvent.WaitSkipped(storyId, it)) }
        }
        // Atlanmadıysa (hak yok) ya da kısaldıysa bir sonraki adım beklemeyi yeni bir soruyla yeniden gösterir.
        return true
    }

    private suspend fun awaitEvidence(waiting: StoryProgress, event: PlayEvent.AwaitEvidence): Boolean {
        commit(waiting)
        ask(GamePrompt.Evidence(event.photoId, event.regionId, event.region))
        val answer = actions.receiveUntil<GameAction.AnswerEvidence>(promptId, until = null, clock = clock)
        ask(null)
        if (answer != null) commit(player.answerEvidence(progress, answer.found))
        return true
    }

    /**
     * Bölüm sonu kartı. Karttan önce, gerekiyorsa bildirim izni sorusu (E8 §5.5). Sezon bittiyse anahtar ödülü (H1).
     * [fromFlow] bölüm şimdi akışta bitti (yeniden açılan bitmiş bölümde ölçüm yok).
     */
    private suspend fun endOfEpisode(endingId: String?, fromFlow: Boolean): Boolean {
        if (fromFlow) progress.position?.let { analytics.log(GameEvent.EpisodeComplete(storyId, it.season, it.episode)) }
        onboarding.notificationQuestion(storyId, progress, episode)?.let { owner ->
            ask(GamePrompt.NotificationQuestion(owner))
            val answer = actions.receiveUntil<GameAction.AnswerNotification>(promptId, until = null, clock = clock)
            ask(null)
            answer?.let {
                onboarding.saveNotificationAnswer(it.enabled)
                analytics.log(GameEvent.NotificationPermission(it.enabled))
            }
        }
        val next = episodes.episode(storyId, progress.nextEpisode())
        val season = progress.position?.season ?: 1
        val title = endingId?.let { id ->
            episodes.indexOrNull(storyId)?.seasons?.firstOrNull { it.season == season }?.endings?.firstOrNull {
                it.id ==
                    id
            }
        }
        // Sezon bitti: 3 anahtar, gizli son 2 (H1); final yeniden açılsa da bir kez.
        if (endingId != null) economy.seasonFinished(storyId, season, title, clock.millis())
        if (fromFlow && endingId != null) {
            analytics.log(GameEvent.EndingUnlocked(storyId, season, endingId, hidden = title?.hidden == true))
        }
        val replayable = progress.replayable()
        ask(GamePrompt.EpisodeEnd(endingId, next != null, season, title?.title, canReplay = replayable != null))
        return awaitEnd(next, replayable)
    }

    /**
     * Bölüm sonunda oyuncunun seçimi: sıradaki bölüm (yayındaysa) ya da bitmiş bölümü 1 anahtarla yeniden oynamak (H5;
     * bakiye yetmezse bir şey olmaz). İkisi de yoksa oynatma biter. Yeniden oynanacak bölüm, uygulama yeniden açıldıysa
     * içerikten yüklenir.
     */
    private suspend fun awaitEnd(next: CompiledEpisode?, replayable: EpisodeRef?): Boolean {
        var target: CompiledEpisode? = null
        var replaying = false
        var waiting = next != null || replayable != null
        while (waiting && target == null) {
            when (actions.receiveUntil<GameAction.EndAction>(promptId, until = null, clock = clock)) {
                GameAction.NextEpisode -> target = next

                GameAction.Replay ->
                    if (replayable != null && economy.payReplay(clock.millis())) {
                        val current = episode?.takeIf { it.season == replayable.season && it.episode == replayable.episode }
                        target = checkNotNull(current ?: episodes.episode(storyId, replayable)) { "Bölüm bulunamadı: $replayable" }
                        replaying = true
                    }

                null -> waiting = false
            }
        }
        target?.let {
            ask(null)
            episode = it
            player = EpisodePlayer(it, waits)
            commit(if (replaying) progress.replayed() else player.begin(progress))
        }
        return target != null
    }

    /**
     * Oyuncuya yeni bir şey sorar (null: soru kalktı). Her sorunun yeni bir kimliği olur; ekrandaki düğmeler eylemi bu
     * kimlikle gönderir. Böylece önceki bir soruya geç gelen ya da çift dokunuş, aynı yerde beliren yeni düğmeyi tetiklemez.
     */
    private fun ask(prompt: GamePrompt?) {
        if (prompt != null) promptId++
        val id = promptId
        publish { it.copy(prompt = prompt, promptId = id) }
    }

    /** İlerlemeyi kayda yazar ve ekrana verir. */
    private suspend fun commit(next: StoryProgress) {
        progress = next
        saves.update { it.withProgress(storyId, next) }
        publish { it.copy(history = next.history, stage = next.stage, battery = next.battery, typing = null) }
    }
}

private fun Clock.millis(): Long = now().toEpochMilliseconds()

private const val MILLIS_PER_MINUTE = 60_000L

/** Yeni bir "[owner] bunu hatırlayacak" etiketi; kimlik artar ki art arda iki etiket de gösterilsin. */
private fun GameUiState.withMemoryNote(owner: String): GameUiState = copy(memoryNote = MemoryNote(owner, (memoryNote?.id ?: 0) + 1))

/**
 * Kayda geçmeden önce ekranda olan: karakterin mesajından önce "yazıyor…" süresi, duraklama, tek seferlik efekt ve ses.
 * Oyuncunun mesajı ve diğer olaylar beklemeden geçer. Süreleri [playback] belirler (geliştiricinin hızlı modunda kısalır).
 */
private suspend fun present(event: PlayEvent, publish: ((GameUiState) -> GameUiState) -> Unit, playback: PlaybackMode) {
    when (event) {
        is PlayEvent.ShowMessage ->
            if (!event.fromPlayer && event.typingMillis > 0) {
                publish { it.copy(typing = event.speaker) }
                delay(playback.typingMillis(event.typingMillis))
            }

        is PlayEvent.Pause -> delay(playback.pauseMillis(event.millis))

        is PlayEvent.ShowEffect -> publish { it.copy(effect = EffectPulse(event.effect, (it.effect?.id ?: 0) + 1)) }

        is PlayEvent.PlaySound -> publish { it.copy(sound = SoundPulse(event.soundId, (it.sound?.id ?: 0) + 1)) }

        else -> Unit
    }
}

/**
 * [promptId] sorusuna verilmiş [T] türünde bir eylem gelene ya da [until] anı geçene kadar bekler; başka türdeki ya da
 * önceki sorulara verilmiş eylemler yok sayılır. Süre dolarsa null döner.
 */
private suspend inline fun <reified T : GameAction> ReceiveChannel<GameInput>.receiveUntil(promptId: Int, until: Long?, clock: Clock): T? {
    var result: T? = null
    var waiting = true
    while (waiting) {
        val left = until?.let { it - clock.millis() }
        val input =
            when {
                left == null -> receive()
                left <= 0 -> null
                else -> withTimeoutOrNull(left) { receive() }
            }
        val action = input?.action
        if (input?.promptId == promptId && action is T) result = action
        waiting = input != null && result == null
    }
    return result
}
