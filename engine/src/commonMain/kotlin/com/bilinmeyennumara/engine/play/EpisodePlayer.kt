package com.bilinmeyennumara.engine.play

import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.EffectKind
import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.HistoryEntry
import com.bilinmeyennumara.engine.save.Position
import com.bilinmeyennumara.engine.save.ReplayPoint
import com.bilinmeyennumara.engine.save.Stage
import com.bilinmeyennumara.engine.save.StoryProgress
import com.bilinmeyennumara.engine.save.WaitCause
import kotlin.time.Duration.Companion.seconds

/**
 * Bir bölümü oynatır (D2). Saf ve deterministiktir: saat, ağ ya da ekran bilmez; aynı girdiye hep aynı sonucu verir.
 *
 * Kullanım:
 * ```
 * var progress = player.begin(progress)
 * while (true) {
 *     val step = player.next(progress, now)   // olayı göster, ilerlemeyi kaydet
 *     progress = step.progress
 *     if (step.event is AwaitChoice) progress = player.choose(progress, secilen, now)
 *     if (step.event is EpisodeEnded) break
 * }
 * ```
 *
 * İlerlemedeki [Position.nodeIndex] her zaman işlenecek sıradaki düğümdür. Seçim beklerken ilerlemez:
 * `next()` aynı seçimi tekrar döndürür (uygulama kapanıp açılınca seçim ekranı geri gelir).
 *
 * Görünmeyen adımlar (@git, @eger, @bayrak, @guven) içeride işlenir; seçeneklerin koşulları ve etkileri uygulanır (D3).
 * `@bekle` gerçek zamanlıdır: bekleme bitene kadar `next()` [PlayEvent.Waiting] döndürür, bitince devam eder (D4, [WaitTimer]).
 * `@son` sezonu bitirir ve alınan sonu kaydeder (D5); sıradaki bölümü [StoryProgress.nextEpisode] söyler.
 * Özel mekanikler (D6) olay olarak yayınlanır, ekran çizer: `@delil` cevap bekler ([answerEvidence]),
 * `@sarj` şarjı değiştirir ve 0'a düşünce bölümün kalanını sabaha erteler, `@galeri` Arşiv durumunu kaydeder.
 */
class EpisodePlayer(private val episode: CompiledEpisode, private val waits: WaitTimer, private val typing: TypingModel = TypingModel()) {
    private val ref = EpisodeRef(episode.season, episode.episode)
    private val nodes = episode.nodes

    /**
     * Bölümü baştan başlatır. Sezonun ilk bölümü şarj başlangıcı veriyorsa (`@ozellik sarj baslangic=`) şarj ona ayarlanır.
     * Başlangıç durumu yeniden oynama için saklanır (H5).
     */
    fun begin(progress: StoryProgress): StoryProgress {
        val started =
            progress.copy(
                position = Position(episode.season, episode.episode, 0),
                battery = episode.features.battery?.start ?: progress.battery,
            )
        return started.copy(
            replayPoint =
            ReplayPoint(
                season = episode.season,
                episode = episode.episode,
                flags = started.flags,
                trust = started.trust,
                battery = started.battery,
                gallery = started.gallery,
                stage = started.stage,
                choices = started.choices,
            ),
        )
    }

    fun next(progress: StoryProgress, nowMillis: Long): Step {
        var index = currentIndex(progress)
        // Şarj beklemesi bir düğüme bağlı değildir: sürerken akış durur, bitince kaldığı yerden devam eder.
        val batteryWait = progress.pendingWait?.takeIf { it.cause == WaitCause.BATTERY }
        if (batteryWait != null && !waits.isOver(batteryWait, nowMillis)) return Step(waits.event(batteryWait, nowMillis), progress, null)
        var current = if (batteryWait != null) progress.copy(pendingWait = null) else progress
        var steps = 0
        while (true) {
            val node = nodes.getOrNull(index) ?: error("Bölüm kapanmadan bitti (düğüm $index)")
            val (nextIndex, updated) = invisibleStep(node, index, current, nowMillis) ?: return play(node, index, current, nowMillis)
            index = nextIndex
            current = updated
            steps++
            check(steps <= nodes.size * 2) { "Sonsuz döngü: ${node.line}. satır akışı sürekli aynı yere döndürüyor" }
        }
    }

    /**
     * Oyuncuya görünmeyen adımlar: akışı ya da durumu değiştirir, olay üretmez.
     * Görünür bir düğümse null döner. Bitmiş bekleme de görünmez bir adımdır: silinir ve akış devam eder.
     * Süresi dolmuş `@gecikme`'li seçim de öyle: akış gecikme etiketine geçer.
     */
    private fun invisibleStep(node: Node, index: Int, progress: StoryProgress, nowMillis: Long): Pair<Int, StoryProgress>? = when (node) {
        is Node.Goto -> episode.indexOf(node.target) to progress

        is Node.Branch -> (if (node.condition.isTrue(progress, episode.season)) episode.indexOf(node.target) else index + 1) to progress

        is Node.SetFlag -> index + 1 to progress.withFlag(node.name, node.value)

        is Node.TrustChange -> index + 1 to progress.withTrustDelta(node.delta)

        is Node.Wait -> progress.pendingWait?.takeIf { waits.isOver(it, nowMillis) }?.let { index + 1 to progress.copy(pendingWait = null) }

        is Node.ChoiceGroup ->
            node.timeout
                ?.takeIf { progress.choiceDeadlineEpochMillis?.let { deadline -> nowMillis >= deadline } == true }
                ?.let { episode.indexOf(it.target) to progress.copy(choiceDeadlineEpochMillis = null) }

        else -> null
    }

    /** Delil cevabı: oyuncu doğru bölgeyi bulduysa etikete gider; yanlış yere dokunduysa ya da vazgeçtiyse alttan devam eder. */
    fun answerEvidence(progress: StoryProgress, found: Boolean): StoryProgress {
        val index = currentIndex(progress)
        val evidence = nodes[index] as? Node.Evidence ?: error("Şu an delil beklenmiyor")
        return progress.copy(position = positionAt(if (found) episode.indexOf(evidence.target) else index + 1))
    }

    /** Oyuncunun seçimini işler: etkileri uygular, geçmişe yazar, seçimi kaydeder, seçeneğin hedefine geçer. */
    fun choose(progress: StoryProgress, optionIndex: Int, nowMillis: Long): StoryProgress {
        val index = currentIndex(progress)
        val group = nodes[index] as? Node.ChoiceGroup ?: error("Şu an seçim beklenmiyor")
        val option = group.options.getOrNull(optionIndex) ?: throw IllegalArgumentException("Geçersiz seçenek: $optionIndex")
        require(option.condition?.isTrue(progress, episode.season) != false) { "Seçenek $optionIndex şu an gizli; seçilemez" }
        return progress.applying(option.effects).copy(
            position = positionAt(episode.indexOf(option.target)),
            history = progress.history + HistoryEntry.Choice(ref, nowMillis, group.id, optionIndex, option.text),
            choices = progress.choices + (StoryProgress.choiceKey(ref, group.id) to optionIndex),
            choiceDeadlineEpochMillis = null,
        )
    }

    private fun play(node: Node, index: Int, progress: StoryProgress, nowMillis: Long): Step {
        val advanced = progress.copy(position = positionAt(index + 1))
        node.presentationEvent()?.let { return Step(it, advanced.copy(stage = progress.stage.after(node)), index) }
        return when (node) {
            is Node.Message -> showMessage(node, index, advanced, nowMillis)

            is Node.ChoiceGroup -> {
                val deadline = node.deadlineFor(progress, nowMillis)
                val waiting = progress.copy(position = positionAt(index), choiceDeadlineEpochMillis = deadline)
                Step(node.visibleTo(progress, episode.season, deadline), waiting, index)
            }

            is Node.Wait -> {
                // Bitiş anı ilk gelişte hesaplanır, sonra değişmez.
                val wait = progress.pendingWait ?: waits.start(node, nowMillis)
                Step(waits.event(wait, nowMillis), progress.copy(position = positionAt(index), pendingWait = wait), index)
            }

            is Node.Evidence ->
                Step(PlayEvent.AwaitEvidence(node.photoId, node.regionId, node.region), progress.copy(position = positionAt(index)), index)

            is Node.BatteryChange ->
                advanced.withBatteryDelta(node.delta, waits, nowMillis).let {
                    Step(PlayEvent.BatteryChanged(it.battery ?: 0, node.delta), it, index)
                }

            is Node.GalleryChange ->
                Step(PlayEvent.GalleryChanged(node.itemId, node.stateId), advanced.withGalleryState(node.itemId, node.stateId), index)

            is Node.EndEpisode -> finish(PlayEvent.EpisodeEnded, index, progress)

            is Node.EndSeason ->
                finish(PlayEvent.SeasonEnded(node.endingId), index, progress.withEnding(episode.season, node.endingId, nowMillis))

            // Sunum düğümleri yukarıda, görünmeyen adımlar next() içinde işlenir.
            else -> error("${node::class.simpleName} burada oynatılamaz: ${node.line}. satır")
        }
    }

    private fun showMessage(node: Node.Message, index: Int, progress: StoryProgress, nowMillis: Long): Step {
        val fromPlayer = node.speaker == Engine.PLAYER_NAME
        val event = PlayEvent.ShowMessage(node.speaker, node.text, node.attachment, typing.millisFor(node, fromPlayer), fromPlayer)
        val entry = HistoryEntry.Message(ref, nowMillis, node.speaker, node.text, node.attachment)
        return Step(event, progress.copy(history = progress.history + entry), index)
    }

    /** Bölüm (ya da sezon) bitti: bölüm tamamlanmış sayılır, akış bitiş düğümünde kalır. */
    private fun finish(event: PlayEvent, index: Int, progress: StoryProgress): Step =
        Step(event, progress.copy(position = positionAt(index), completedEpisodes = progress.completedEpisodes + ref), index)

    private fun currentIndex(progress: StoryProgress): Int {
        val position = progress.position ?: error("Bölüm başlatılmamış; önce begin() çağrılmalı")
        check(position.season == episode.season && position.episode == episode.episode) {
            "İlerleme başka bir bölümde: s${position.season}b${position.episode}"
        }
        return position.nodeIndex
    }

    private fun positionAt(index: Int) = Position(episode.season, episode.episode, index)
}

/** Seçim grubunun oyuncuya görünen hâli: koşulu yanlış seçenekler gizlenir, asıl sıra numaraları korunur. */
private fun Node.ChoiceGroup.visibleTo(progress: StoryProgress, season: Int, deadline: Long?): PlayEvent.AwaitChoice =
    PlayEvent.AwaitChoice(
        choiceId = id,
        options =
        options
            .mapIndexed { i, option ->
                VisibleOption(i, option.text, remembered = option.effects.isNotEmpty())
                    .takeIf { option.condition?.isTrue(progress, season) != false }
            }
            .filterNotNull(),
        deadlineEpochMillis = deadline,
    )

/** `@gecikme`'li seçimin son anı: ilk gösterildiği andan sayılır, sonra değişmez. Gecikme yoksa null. */
private fun Node.ChoiceGroup.deadlineFor(progress: StoryProgress, nowMillis: Long): Long? =
    progress.choiceDeadlineEpochMillis ?: timeout?.let { nowMillis + it.seconds.seconds.inWholeMilliseconds }

/**
 * Sunum düğümünün sahneye etkisi. Format: `@sahne`'de müzik ya da ortam verilmezse öncekiler sürer; `@sahne` telefon anını
 * bitirir ve ışığı yakar; `@muzik dur` müziği kapatır; `@efekt isik_soner` / `isik_yanar` ışığı söndürür / yakar.
 */
private fun Stage.after(node: Node): Stage = when (node) {
    is Node.Scene -> Stage(node.imageId, node.musicId ?: musicId, node.ambienceId ?: ambienceId)
    is Node.PhoneMoment -> copy(phoneRoomId = node.roomId)
    is Node.Music -> copy(musicId = node.musicId)
    is Node.VisualEffect -> lightAfter(node.effect)
    else -> this
}

private fun Stage.lightAfter(effect: EffectKind): Stage = when (effect) {
    EffectKind.LIGHT_OFF -> copy(lightOff = true)
    EffectKind.LIGHT_ON -> copy(lightOff = false)
    else -> this
}

/** Sadece gösterilip geçilen sunum düğümlerinin olayı (sahne, telefon anı, müzik, ses, efekt, duraklama); diğerleri için null. */
private fun Node.presentationEvent(): PlayEvent? = when (this) {
    is Node.Scene -> PlayEvent.SceneChanged(imageId, musicId, ambienceId)
    is Node.PhoneMoment -> PlayEvent.PhoneMomentStarted(roomId)
    is Node.Music -> PlayEvent.MusicChanged(musicId)
    is Node.Sound -> PlayEvent.PlaySound(soundId)
    is Node.VisualEffect -> PlayEvent.ShowEffect(effect)
    is Node.Pause -> PlayEvent.Pause(seconds.seconds.inWholeMilliseconds)
    else -> null
}
