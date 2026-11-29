package com.bilinmeyennumara.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bilinmeyennumara.app.inbox.AttachmentKind
import com.bilinmeyennumara.app.inbox.InboxEntry
import com.bilinmeyennumara.app.inbox.InboxPreview
import com.bilinmeyennumara.app.inbox.InboxStatus
import com.bilinmeyennumara.app.inbox.InboxTime
import com.bilinmeyennumara.app.inbox.InboxUiState
import com.bilinmeyennumara.app.inbox.InboxViewModel
import com.bilinmeyennumara.app.inbox.inboxTime
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_masked_number
import com.bilinmeyennumara.app.resources.a11y_unread
import com.bilinmeyennumara.app.resources.a11y_wait
import com.bilinmeyennumara.app.resources.action_daily_reward
import com.bilinmeyennumara.app.resources.action_endings
import com.bilinmeyennumara.app.resources.action_settings
import com.bilinmeyennumara.app.resources.action_store
import com.bilinmeyennumara.app.resources.inbox_error_unreadable
import com.bilinmeyennumara.app.resources.inbox_error_update
import com.bilinmeyennumara.app.resources.inbox_photo
import com.bilinmeyennumara.app.resources.inbox_status_episode_done
import com.bilinmeyennumara.app.resources.inbox_status_season_done
import com.bilinmeyennumara.app.resources.inbox_status_wrote
import com.bilinmeyennumara.app.resources.inbox_title
import com.bilinmeyennumara.app.resources.inbox_voice
import com.bilinmeyennumara.app.resources.inbox_wait_battery
import com.bilinmeyennumara.app.resources.inbox_yesterday
import com.bilinmeyennumara.app.resources.inbox_you
import com.bilinmeyennumara.app.story.StoryCatalog
import com.bilinmeyennumara.app.story.StoryInfo
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import com.bilinmeyennumara.app.theme.StoryAccentScope
import com.bilinmeyennumara.app.ui.design.KeyCounter
import com.bilinmeyennumara.app.ui.design.UnreadBadge
import com.bilinmeyennumara.app.ui.design.WaitCounter
import com.bilinmeyennumara.app.ui.design.maskedNumberEnding
import com.bilinmeyennumara.app.ui.design.spokenRemaining
import com.bilinmeyennumara.app.ui.design.text
import com.bilinmeyennumara.app.ui.design.turkishUppercase
import com.bilinmeyennumara.engine.save.WaitCause
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * Mesaj kutusu, ana ekran (E2): üç bilinmeyen numara, gerçek kayıttan son mesaj, okunmamış rozeti, bekleme sayacı;
 * üstte anahtar sayacı. Bir numaraya dokununca sohbet açılır.
 */
@Composable
fun InboxScreen(navigation: InboxNavigation, viewModel: InboxViewModel = koinViewModel(), catalog: StoryCatalog = koinInject()) {
    val state by viewModel.state.collectAsState()
    Column(
        modifier =
        Modifier
            .fillMaxSize()
            .background(Bn.colors.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(BnSpacing.md),
        verticalArrangement = Arrangement.spacedBy(BnSpacing.md),
    ) {
        Header(keys = (state as? InboxUiState.Ready)?.keys, onOpenStore = navigation.onOpenStore)
        when (val s = state) {
            InboxUiState.Loading -> Unit
            InboxUiState.NeedsUpdate -> Notice(stringResource(Res.string.inbox_error_update))
            InboxUiState.Unreadable -> Notice(stringResource(Res.string.inbox_error_unreadable))
            is InboxUiState.Ready -> Conversations(s, catalog, onOpen = navigation.onOpenChat)
        }
        Spacer(Modifier.height(BnSpacing.sm))
        FooterLinks(navigation)
    }
}

@Composable
private fun Header(keys: Int?, onOpenStore: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val title = stringResource(Res.string.inbox_title)
        Text(
            text = title.turkishUppercase(),
            style = Bn.typography.display,
            color = Bn.colors.textPrimary,
            modifier =
            Modifier.weight(1f).semantics {
                heading()
                contentDescription = title
            },
        )
        if (keys != null) KeyCounter(count = keys, onClick = onOpenStore)
    }
}

@Composable
private fun Conversations(state: InboxUiState.Ready, catalog: StoryCatalog, onOpen: (String) -> Unit) {
    val zone = remember { TimeZone.currentSystemDefault() }
    state.entries.forEach { entry ->
        val story = catalog.find(entry.storyId) ?: return@forEach
        StoryAccentScope(story.accent) {
            ConversationRow(
                story,
                entry,
                time = entry.lastActivityMillis?.let {
                    inboxTime(it, state.nowMillis, zone)
                },
                onClick = { onOpen(story.id) },
            )
        }
    }
}

@Composable
internal fun ConversationRow(story: StoryInfo, entry: InboxEntry, time: InboxTime?, onClick: () -> Unit) {
    val shape = RoundedCornerShape(BnSpacing.cardRadius)
    // Kart tek odak (E9 §3.6): ad, gizli numara, okunmamış, durum; kare karakterler okunmaz.
    val spoken = conversationSpeech(story, entry)
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(shape)
            .background(Bn.colors.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
                onClick {
                    onClick()
                    true
                }
            },
    ) {
        Box(modifier = Modifier.width(3.dp).fillMaxHeight().background(if (entry.unread > 0) Bn.accent.accent else Bn.accent.accentMuted))
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = BnSpacing.md, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(story.maskedNumber),
                    style = Bn.typography.overline,
                    color = Bn.colors.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                if (time != null) Text(text = time.label(), style = Bn.typography.caption, color = Bn.colors.textSecondary)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(story.title),
                    style = Bn.typography.title,
                    color = Bn.colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                UnreadBadge(count = entry.unread)
            }
            StatusLine(story, entry)
        }
    }
}

@Composable
private fun StatusLine(story: StoryInfo, entry: InboxEntry) {
    when (val status = entry.status) {
        is InboxStatus.Waiting -> {
            val label = if (status.cause == WaitCause.BATTERY) stringResource(Res.string.inbox_wait_battery) else status.notification
            WaitCounter(label = label, remainingMillis = status.remainingMillis, totalMillis = status.totalMillis)
        }

        InboxStatus.New -> Line(stringResource(story.tagline), emphasized = true)

        InboxStatus.Wrote -> Line(stringResource(Res.string.inbox_status_wrote), emphasized = true)

        InboxStatus.EpisodeFinished -> Line(stringResource(Res.string.inbox_status_episode_done), emphasized = false)

        is InboxStatus.SeasonFinished -> Line(stringResource(Res.string.inbox_status_season_done), emphasized = false)

        InboxStatus.Ongoing -> entry.preview?.let { Line(it.label(), emphasized = false) }
    }
}

@Composable
private fun Line(text: String, emphasized: Boolean) {
    Text(
        text = text,
        style = Bn.typography.caption,
        color = if (emphasized) Bn.accent.accent else Bn.colors.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** "Selin: orada mısın?", "Sen: Buradayım.", "Selin: Fotoğraf". */
@Composable
internal fun InboxPreview.label(): String {
    val who = speaker ?: stringResource(Res.string.inbox_you)
    val what =
        text.ifEmpty {
            when (attachment) {
                AttachmentKind.PHOTO -> stringResource(Res.string.inbox_photo)
                AttachmentKind.VOICE -> stringResource(Res.string.inbox_voice)
                null -> ""
            }
        }
    return "$who: $what"
}

@Composable
private fun InboxTime.label(): String = when (this) {
    InboxTime.Yesterday -> stringResource(Res.string.inbox_yesterday)
    else -> toString()
}

@Composable
private fun Notice(text: String) {
    Text(
        text = text,
        style = Bn.typography.body,
        color = Bn.colors.textPrimary,
        modifier =
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BnSpacing.cardRadius))
            .background(Bn.colors.surfaceRaised)
            .padding(BnSpacing.md),
    )
}

/** Alt bağlantılar; büyük yazıda tek satıra sığmazsa alt satıra geçer (E9 §4). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FooterLinks(navigation: InboxNavigation) {
    val links =
        listOf(
            Res.string.action_daily_reward to navigation.onOpenDailyReward,
            Res.string.action_endings to navigation.onOpenEndings,
            Res.string.action_store to navigation.onOpenStore,
            Res.string.action_settings to navigation.onOpenSettings,
        )
    FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        links.forEach { (label, onClick) ->
            Text(
                text = stringResource(label),
                style = Bn.typography.label,
                color = Bn.colors.textSecondary,
                modifier =
                Modifier
                    .heightIn(min = BnSpacing.minTouch)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onClick)
                    .wrapContentHeight()
                    .padding(horizontal = BnSpacing.sm, vertical = 12.dp),
            )
        }
    }
}
