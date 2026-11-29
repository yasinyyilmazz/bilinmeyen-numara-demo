package com.bilinmeyennumara.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bilinmeyennumara.app.game.GameAction
import com.bilinmeyennumara.app.game.GameFailure
import com.bilinmeyennumara.app.game.GamePrompt
import com.bilinmeyennumara.app.game.GameUiState
import com.bilinmeyennumara.app.game.GameViewModel
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_battery
import com.bilinmeyennumara.app.resources.action_back
import com.bilinmeyennumara.app.resources.action_ending_card
import com.bilinmeyennumara.app.resources.action_evidence
import com.bilinmeyennumara.app.resources.action_go_inbox
import com.bilinmeyennumara.app.resources.game_coming_soon
import com.bilinmeyennumara.app.resources.game_dev_skip_wait
import com.bilinmeyennumara.app.resources.game_ending
import com.bilinmeyennumara.app.resources.game_episode_end
import com.bilinmeyennumara.app.resources.game_episode_label
import com.bilinmeyennumara.app.resources.game_error_broken
import com.bilinmeyennumara.app.resources.game_error_update
import com.bilinmeyennumara.app.resources.game_evidence_found
import com.bilinmeyennumara.app.resources.game_evidence_missed
import com.bilinmeyennumara.app.resources.game_evidence_prompt
import com.bilinmeyennumara.app.resources.game_next_episode
import com.bilinmeyennumara.app.resources.game_next_soon
import com.bilinmeyennumara.app.resources.game_replay
import com.bilinmeyennumara.app.resources.game_replay_buy
import com.bilinmeyennumara.app.resources.game_season_end_named
import com.bilinmeyennumara.app.resources.inbox_wait_battery
import com.bilinmeyennumara.app.resources.notify_no
import com.bilinmeyennumara.app.resources.notify_question
import com.bilinmeyennumara.app.resources.notify_yes
import com.bilinmeyennumara.app.story.StoryInfo
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import com.bilinmeyennumara.app.ui.design.ChoiceCard
import com.bilinmeyennumara.app.ui.design.TypingIndicator
import com.bilinmeyennumara.app.ui.design.WaitCounter
import com.bilinmeyennumara.app.ui.design.turkishUppercase
import com.bilinmeyennumara.engine.save.HistoryEntry
import com.bilinmeyennumara.engine.save.Stage
import com.bilinmeyennumara.engine.save.WaitCause
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Clock

/** Ekranın altı: oyuncudan beklenen (seçim, bekleme, delil, bölüm sonu) ya da hata. */
@Composable
internal fun BottomPanel(state: GameUiState, developerTools: Boolean, offer: WaitOffer, callbacks: PanelCallbacks) {
    val prompt = state.prompt
    val failure = state.failure
    AnimatedVisibility(visible = prompt != null || failure != null, enter = fadeIn() + slideInVertically { it / 2 }) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(BnSpacing.md),
            verticalArrangement = Arrangement.spacedBy(BnSpacing.sm),
        ) {
            when {
                failure != null ->
                    Note(
                        stringResource(
                            if (failure ==
                                GameFailure.NEEDS_UPDATE
                            ) {
                                Res.string.game_error_update
                            } else {
                                Res.string.game_error_broken
                            },
                        ),
                    )

                prompt != null -> PromptPanel(prompt, developerTools, offer, callbacks)
            }
        }
    }
}

@Composable
private fun PromptPanel(prompt: GamePrompt, developerTools: Boolean, offer: WaitOffer, callbacks: PanelCallbacks) {
    // Yeni kartlar kısa bir süre görünmeden dokunmaya açılmaz: önceki kartın yerindeki ikinci bir dokunuş
    // istemeden yeni bir seçim yapmasın.
    val settled by rememberSettled(prompt)
    val guarded =
        PanelCallbacks(
            onAction = { if (settled) callbacks.onAction(it) },
            onOpenEvidence = { if (settled) callbacks.onOpenEvidence() },
            onOpenStore = { if (settled) callbacks.onOpenStore() },
            onOpenEndingCard = { season, id -> if (settled) callbacks.onOpenEndingCard(season, id) },
            onAnswerNotifications = { if (settled) callbacks.onAnswerNotifications(it) },
            onOpenInbox = { if (settled) callbacks.onOpenInbox() },
        )
    when (prompt) {
        is GamePrompt.Choice ->
            prompt.options.forEach { option ->
                ChoiceCard(text = option.text, onClick = { guarded.onAction(GameAction.Choose(option.index)) })
            }

        is GamePrompt.Wait -> WaitPanel(prompt, developerTools, offer, guarded)

        is GamePrompt.Evidence -> {
            Note(stringResource(Res.string.game_evidence_prompt))
            ChoiceCard(text = stringResource(Res.string.action_evidence), onClick = guarded.onOpenEvidence)
        }

        is GamePrompt.EpisodeEnd -> EpisodeEndPanel(prompt, offer, guarded)

        GamePrompt.ComingSoon -> Note(stringResource(Res.string.game_coming_soon))

        is GamePrompt.NotificationQuestion -> {
            Note(stringResource(Res.string.notify_question, prompt.ownerName))
            ChoiceCard(text = stringResource(Res.string.notify_yes), onClick = { guarded.onAnswerNotifications(true) })
            ChoiceCard(text = stringResource(Res.string.notify_no), onClick = { guarded.onAnswerNotifications(false) })
        }
    }
}

/** [key] değiştikten [SETTLE_MILLIS] sonra true: yeni düğmeler bu süre görünmeden dokunmaya açılmaz. */
@Composable
internal fun rememberSettled(key: Any?): State<Boolean> {
    val settled = remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) {
        delay(SETTLE_MILLIS)
        settled.value = true
    }
    return settled
}

/**
 * Bölüm ya da sezon sonu. Sezon sonunda sonun adı (hikâye dizininden; yoksa kimliği) ve son kartı. Bitmiş bölüm 1 anahtarla
 * yeniden oynanabilir (H5); bakiye yetmiyorsa düğme mağazayı açar.
 */
@Composable
private fun EpisodeEndPanel(prompt: GamePrompt.EpisodeEnd, offer: WaitOffer, callbacks: PanelCallbacks) {
    val endingId = prompt.endingId
    val title =
        if (endingId == null) {
            stringResource(Res.string.game_episode_end)
        } else {
            val name = prompt.endingTitle ?: stringResource(Res.string.game_ending, endingId.turkishUppercase())
            stringResource(Res.string.game_season_end_named, name)
        }
    Text(text = title.turkishUppercase(), style = Bn.typography.title, color = Bn.accent.accent)
    if (endingId != null) {
        ChoiceCard(text = stringResource(Res.string.action_ending_card), onClick = { callbacks.onOpenEndingCard(prompt.season, endingId) })
    }
    if (prompt.hasNext) {
        ChoiceCard(text = stringResource(Res.string.game_next_episode), onClick = { callbacks.onAction(GameAction.NextEpisode) })
    } else {
        Note(stringResource(Res.string.game_next_soon))
    }
    if (prompt.canReplay) {
        val cost = offer.rules.replayKeys
        if (offer.keys >= cost) {
            ChoiceCard(text = stringResource(Res.string.game_replay, cost), onClick = { callbacks.onAction(GameAction.Replay) })
        } else {
            ChoiceCard(text = stringResource(Res.string.game_replay_buy, cost), onClick = callbacks.onOpenStore)
        }
    }
    // E8 §5.6: her bölüm sonunda mesaj kutusuna dönüş; karşılamada mesaj kutusu bununla ilk kez açılır.
    ChoiceCard(text = stringResource(Res.string.action_go_inbox), onClick = callbacks.onOpenInbox)
}

@Composable
internal fun Note(text: String) {
    Text(
        text = text,
        style = Bn.typography.body,
        color = Bn.colors.textPrimary,
        modifier =
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BnSpacing.cardRadius))
            .background(Bn.colors.card)
            .padding(BnSpacing.md),
    )
}

/** Yeni bir sorunun kartları bu kadar göründükten sonra dokunmaya açılır. */
private const val SETTLE_MILLIS = 450L
