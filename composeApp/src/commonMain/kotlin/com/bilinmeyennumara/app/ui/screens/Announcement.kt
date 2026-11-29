package com.bilinmeyennumara.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bilinmeyennumara.app.game.GamePrompt
import com.bilinmeyennumara.app.game.GameUiState
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_episode_end
import com.bilinmeyennumara.app.resources.a11y_light_off
import com.bilinmeyennumara.app.resources.a11y_light_on
import com.bilinmeyennumara.app.resources.a11y_phone_moment
import com.bilinmeyennumara.app.resources.a11y_prompt_choice
import com.bilinmeyennumara.app.resources.a11y_season_end
import com.bilinmeyennumara.app.resources.a11y_wait
import com.bilinmeyennumara.app.resources.inbox_wait_battery
import com.bilinmeyennumara.app.resources.notify_question
import com.bilinmeyennumara.app.ui.design.spokenRemaining
import com.bilinmeyennumara.app.ui.design.spokenText
import com.bilinmeyennumara.app.ui.design.withoutFinalPeriod
import com.bilinmeyennumara.app.ui.effects.rememberGameHaptics
import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.save.HistoryEntry
import com.bilinmeyennumara.engine.save.Stage
import com.bilinmeyennumara.engine.save.WaitCause
import com.bilinmeyennumara.platform.HapticPattern
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject
import kotlin.time.Clock

/** Ekran okuyucuya kendiliğinden söylenecek bir değişiklik (E9 §3.2–§3.4). */
internal sealed interface Announcement {
    /** Karakterin yeni mesajı (oyuncunun kendi mesajı duyurulmaz). */
    data class NewMessage(val entry: HistoryEntry.Message) : Announcement

    /** Yeni bir soru: seçim, bekleme, bölüm sonu, bildirim izni. Delil §3.5'e göre ayrıca duyurulur. */
    data class Prompt(val prompt: GamePrompt) : Announcement

    data object PhoneMoment : Announcement

    data object LightOff : Announcement

    data object LightOn : Announcement
}

/**
 * Önceki ve şimdiki durum arasındaki duyurular (saf). İlk yüklemede ([previous] null ya da yükleniyor) hiçbir şey
 * duyurulmaz: sohbet yeniden açılınca geçmiş okunmaz, yalnız sonradan gelenler.
 */
internal fun announcementsFor(previous: GameUiState?, current: GameUiState): List<Announcement> {
    if (previous == null || previous.loading || current.loading) return emptyList()
    val prompt = current.prompt?.takeIf { current.promptId != previous.promptId && it.isAnnounced() }
    return listOfNotNull(newMessage(previous, current)) + stageChanges(previous.stage, current.stage) +
        listOfNotNull(prompt?.let { Announcement.Prompt(it) })
}

/** Karakterden yeni mesaj düştü mü (F3: kısa titreşim)? İlk yüklemede ve oyuncunun kendi mesajında hayır. */
internal fun messageArrived(previous: GameUiState?, current: GameUiState): Boolean =
    announcementsFor(previous, current).any { it is Announcement.NewMessage }

/** Karakterin yeni mesajı; oyuncunun kendi mesajı ve seçimi duyurulmaz. */
private fun newMessage(previous: GameUiState, current: GameUiState): Announcement? {
    if (current.history.size <= previous.history.size) return null
    val last = current.history.last()
    return if (last is HistoryEntry.Message && last.speaker != Engine.PLAYER_NAME) Announcement.NewMessage(last) else null
}

private fun stageChanges(before: Stage, after: Stage): List<Announcement> = listOfNotNull(
    Announcement.PhoneMoment.takeIf { before.phoneRoomId == null && after.phoneRoomId != null },
    Announcement.LightOff.takeIf { !before.lightOff && after.lightOff },
    Announcement.LightOn.takeIf { before.lightOff && !after.lightOff },
)

private fun GamePrompt.isAnnounced(): Boolean = this !is GamePrompt.Evidence && this !is GamePrompt.ComingSoon

/**
 * Görünmez, kibar (polite) canlı bölge (E9 §8): içeriği değişince ekran okuyucu okur, konuşanın sözünü kesmez.
 * `announceForAccessibility` Android 16'da kullanımdan kalktığı için bu yol kullanılır.
 */
@Composable
internal fun GameAnnouncer(state: GameUiState, modifier: Modifier = Modifier, clock: Clock = koinInject()) {
    var previous by remember { mutableStateOf<GameUiState?>(null) }
    var spoken by remember { mutableStateOf("") }
    var count by remember { mutableStateOf(0) }
    LaunchedEffect(state) {
        val announcements = announcementsFor(previous, state)
        previous = state
        if (announcements.isNotEmpty()) {
            count++
            // Aynı metin art arda gelirse de değişiklik sayılsın: görünmez bir ayırıcıyla.
            val now = clock.now().toEpochMilliseconds()
            spoken = announcements.map { it.text(state, now) }.joinToString(". ") + if (count % 2 == 0) "" else "​"
        }
    }
    Box(
        modifier =
        modifier.size(1.dp).semantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = spoken
        },
    )
}

/** Karakterden mesaj düşünce kısa titreşim (F3, rapor); Ayarlar'daki "Titreşim" kapalıysa sessiz. */
@Composable
internal fun MessageHaptics(state: GameUiState) {
    val haptics = rememberGameHaptics()
    var previous by remember { mutableStateOf<GameUiState?>(null) }
    LaunchedEffect(state) {
        if (messageArrived(previous, state)) haptics.play(HapticPattern.MESSAGE)
        previous = state
    }
}

private suspend fun Announcement.text(state: GameUiState, nowMillis: Long): String = when (this) {
    is Announcement.NewMessage -> speechOf(entry, state.descriptions).spokenText()
    is Announcement.Prompt -> promptText(prompt, nowMillis)
    Announcement.PhoneMoment -> getString(Res.string.a11y_phone_moment)
    Announcement.LightOff -> getString(Res.string.a11y_light_off)
    Announcement.LightOn -> getString(Res.string.a11y_light_on)
}

private suspend fun promptText(prompt: GamePrompt, nowMillis: Long): String = when (prompt) {
    is GamePrompt.Choice -> getString(Res.string.a11y_prompt_choice, prompt.options.size)

    is GamePrompt.Wait -> {
        val remaining = spokenRemaining((prompt.untilEpochMillis - nowMillis).coerceAtLeast(0)).spokenText()
        val label = if (prompt.cause == WaitCause.BATTERY) getString(Res.string.inbox_wait_battery) else prompt.notification
        getString(Res.string.a11y_wait, label.withoutFinalPeriod(), remaining)
    }

    is GamePrompt.EpisodeEnd ->
        prompt.endingTitle?.let { getString(Res.string.a11y_season_end, it) } ?: getString(Res.string.a11y_episode_end)

    is GamePrompt.NotificationQuestion -> getString(Res.string.notify_question, prompt.ownerName)

    is GamePrompt.Evidence, GamePrompt.ComingSoon -> ""
}
