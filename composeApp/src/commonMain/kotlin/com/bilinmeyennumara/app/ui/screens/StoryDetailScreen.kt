package com.bilinmeyennumara.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.action_archive
import com.bilinmeyennumara.app.resources.action_continue
import com.bilinmeyennumara.app.resources.action_play
import com.bilinmeyennumara.app.resources.story_card_current
import com.bilinmeyennumara.app.resources.story_card_done
import com.bilinmeyennumara.app.resources.story_card_endings
import com.bilinmeyennumara.app.resources.story_card_locked
import com.bilinmeyennumara.app.resources.story_card_next_episode
import com.bilinmeyennumara.app.resources.story_card_next_season
import com.bilinmeyennumara.app.resources.story_card_no_episodes
import com.bilinmeyennumara.app.story.EpisodeRow
import com.bilinmeyennumara.app.story.EpisodeStatus
import com.bilinmeyennumara.app.story.ImageFolder
import com.bilinmeyennumara.app.story.SeasonRow
import com.bilinmeyennumara.app.story.StoryCard
import com.bilinmeyennumara.app.story.StoryCardActions
import com.bilinmeyennumara.app.story.StoryInfo
import com.bilinmeyennumara.app.story.Upcoming
import com.bilinmeyennumara.app.story.rememberStoryImage
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import com.bilinmeyennumara.app.ui.components.BackLink
import com.bilinmeyennumara.app.ui.components.InfoNote
import com.bilinmeyennumara.app.ui.components.NavButton
import com.bilinmeyennumara.app.ui.components.ScreenColumn
import com.bilinmeyennumara.app.ui.design.turkishUppercase
import org.jetbrains.compose.resources.stringResource

/**
 * Hikâye kartı (E6): kapak (görsel I2'de), sezonlar ve bölümler, toplanan sonlar, "Yeni sezon yakında" bilgisi.
 * Açılmamış bölümlerin adı görünmez; Arşiv düğmesi hikâyede galeri öğesi varsa çıkar.
 *
 * @param card yüklenirken null
 */
@Composable
fun StoryDetailScreen(story: StoryInfo, card: StoryCard?, actions: StoryCardActions) {
    ScreenColumn {
        BackLink(actions.onBack)
        Cover(story)
        Text(text = stringResource(story.tagline), style = Bn.typography.body, color = Bn.colors.textSecondary)
        if (card != null) {
            NavButton(
                label = stringResource(if (card.started) Res.string.action_continue else Res.string.action_play),
                onClick = actions.onPlay,
                emphasized = true,
            )
            if (card.hasArchive) {
                NavButton(
                    label = stringResource(Res.string.action_archive),
                    onClick = actions.onArchive,
                    emphasized = false,
                )
            }
            if (card.seasons.isEmpty()) InfoNote(stringResource(Res.string.story_card_no_episodes))
            card.seasons.forEach { SeasonBlock(it, actions.onOpenEnding) }
            card.upcoming?.let { upcoming ->
                Text(
                    text =
                    stringResource(
                        if (upcoming == Upcoming.SEASON) Res.string.story_card_next_season else Res.string.story_card_next_episode,
                    ).turkishUppercase(),
                    style = Bn.typography.overline,
                    color = Bn.accent.accent,
                    modifier = Modifier.fillMaxWidth().padding(vertical = BnSpacing.sm),
                )
            }
        }
    }
}

/** Kapak: görsel (I2) gelene kadar hikâyenin renginden geçiş, numara ve başlık. */
@Composable
private fun Cover(story: StoryInfo) {
    val cover = rememberStoryImage(ImageFolder.IMAGE, ImageFolder.COVER_ID, story.id)
    // Kapak görseli (I2) varsa başlık sol altta, alta doğru koyulaşan perdenin üstünde okunur.
    val background =
        if (cover != null) {
            Brush.verticalGradient(0f to Color.Transparent, COVER_SCRIM_START to Color.Transparent, 1f to Bn.colors.background)
        } else {
            Brush.verticalGradient(listOf(Bn.accent.accentMuted, Bn.colors.surface, Bn.colors.background))
        }
    Box(
        modifier =
        Modifier
            .fillMaxWidth()
            .aspectRatio(COVER_ASPECT)
            .clip(RoundedCornerShape(BnSpacing.cardRadius))
            .then(
                if (cover != null) {
                    Modifier.drawBehind { drawImage(cover, dstSize = IntSize(size.width.toInt(), size.height.toInt())) }
                } else {
                    Modifier
                },
            ).background(background)
            .padding(BnSpacing.md),
        contentAlignment = Alignment.BottomStart,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(BnSpacing.xs)) {
            Text(text = stringResource(story.maskedNumber), style = Bn.typography.overline, color = Bn.colors.textSecondary)
            Text(text = stringResource(story.title), style = Bn.typography.display, color = Bn.colors.textPrimary)
        }
    }
}

@Composable
private fun SeasonBlock(season: SeasonRow, onOpenEnding: (season: Int, endingId: String) -> Unit) {
    Column(
        modifier =
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BnSpacing.cardRadius))
            .background(Bn.colors.surface)
            .padding(BnSpacing.md)
            .testTag("sezon-${season.season}"),
        verticalArrangement = Arrangement.spacedBy(BnSpacing.xs),
    ) {
        SeasonLabel(season.season)
        season.episodes.forEach { EpisodeLine(it) }
        if (season.endings.isNotEmpty()) {
            Text(
                text = stringResource(Res.string.story_card_endings, season.endings.count { it.obtained }, season.endings.size),
                style = Bn.typography.label,
                color = Bn.colors.textSecondary,
                modifier = Modifier.padding(top = BnSpacing.sm),
            )
            season.endings.forEach { row -> EndingItem(row, onOpen = { onOpenEnding(row.season, row.id) }) }
        }
    }
}

@Composable
private fun EpisodeLine(row: EpisodeRow) {
    val locked = row.status == EpisodeStatus.LOCKED
    Row(
        // Satır tek odak: "01, Ayak sesleri, bitti" ya da "02, Henüz açılmadı".
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BnSpacing.sm),
    ) {
        Text(
            text = row.episode.toString().padStart(2, '0'),
            style = Bn.typography.numeric,
            color = Bn.colors.textMuted,
            modifier = Modifier.width(24.dp),
        )
        Text(
            text = row.title ?: stringResource(Res.string.story_card_locked),
            style = Bn.typography.body,
            color = if (locked) Bn.colors.textMuted else Bn.colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        when (row.status) {
            EpisodeStatus.DONE -> Text(
                stringResource(Res.string.story_card_done),
                style = Bn.typography.caption,
                color = Bn.colors.textSecondary,
            )

            EpisodeStatus.CURRENT -> Text(
                stringResource(Res.string.story_card_current),
                style = Bn.typography.caption,
                color = Bn.accent.accent,
            )

            EpisodeStatus.LOCKED -> Unit
        }
    }
}

private const val COVER_ASPECT = 16f / 10f
private const val COVER_SCRIM_START = 0.45f
