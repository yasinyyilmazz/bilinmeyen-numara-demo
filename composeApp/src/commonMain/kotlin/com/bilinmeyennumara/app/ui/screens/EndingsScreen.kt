package com.bilinmeyennumara.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_hidden_ending
import com.bilinmeyennumara.app.resources.endings_count
import com.bilinmeyennumara.app.resources.endings_hidden
import com.bilinmeyennumara.app.resources.endings_none_yet
import com.bilinmeyennumara.app.resources.endings_obtained
import com.bilinmeyennumara.app.resources.endings_title
import com.bilinmeyennumara.app.resources.story_card_season
import com.bilinmeyennumara.app.story.EndingRow
import com.bilinmeyennumara.app.story.StoryEndings
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import com.bilinmeyennumara.app.theme.StoryAccentScope
import com.bilinmeyennumara.app.ui.components.ScreenScaffold
import com.bilinmeyennumara.app.ui.design.turkishUppercase
import org.jetbrains.compose.resources.stringResource

/**
 * Sonlar koleksiyonu (E6): her hikâyenin sezon sonları, hikâyenin rengiyle. Alınan son adıyla görünür ve son kartını
 * (E7) açar; alınmamış gizli son "???". Sonlar, sezonun finali yayına çıkınca listelenir.
 *
 * @param collections yüklenirken null
 */
@Composable
fun EndingsScreen(
    collections: List<StoryEndings>?,
    onBack: () -> Unit,
    onOpenEnding: (storyId: String, season: Int, endingId: String) -> Unit,
) {
    ScreenScaffold(title = stringResource(Res.string.endings_title), onBack = onBack) {
        collections?.forEach { entry ->
            StoryAccentScope(entry.story.accent) {
                StoryEndingsCard(entry, onOpenEnding = { row -> onOpenEnding(entry.story.id, row.season, row.id) })
            }
        }
    }
}

@Composable
private fun StoryEndingsCard(entry: StoryEndings, onOpenEnding: (EndingRow) -> Unit) {
    Column(
        modifier =
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BnSpacing.cardRadius))
            .background(Bn.colors.surface)
            .padding(BnSpacing.md)
            .testTag("sonlar-${entry.story.id}"),
        verticalArrangement = Arrangement.spacedBy(BnSpacing.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(entry.story.title),
                style = Bn.typography.title,
                color = Bn.colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            if (entry.endings.isNotEmpty()) {
                Text(
                    text = stringResource(Res.string.endings_count, entry.obtained, entry.endings.size),
                    style = Bn.typography.numeric,
                    color = Bn.accent.accent,
                )
            }
        }
        if (entry.endings.isEmpty()) {
            Text(text = stringResource(Res.string.endings_none_yet), style = Bn.typography.caption, color = Bn.colors.textSecondary)
        } else {
            entry.endings.groupBy { it.season }.forEach { (season, rows) ->
                SeasonLabel(season)
                rows.forEach { row -> EndingItem(row, onOpen = { onOpenEnding(row) }) }
            }
        }
    }
}

@Composable
internal fun SeasonLabel(season: Int) {
    val label = stringResource(Res.string.story_card_season, season)
    Text(
        text = label.turkishUppercase(),
        style = Bn.typography.overline,
        color = Bn.colors.textMuted,
        modifier =
        Modifier.padding(top = BnSpacing.xs).semantics {
            heading()
            contentDescription = label
        },
    )
}

/** Bir son: alındıysa vurgu renginde ve dokunulabilir (son kartı), değilse soluk; gizliyse adı "???". */
@Composable
internal fun EndingItem(row: EndingRow, onOpen: () -> Unit) {
    val title = row.title ?: stringResource(Res.string.endings_hidden)
    // "???" okunmaz: "Gizli son, henüz bulunmadı" (E9 §3.6).
    val spoken = row.title ?: stringResource(Res.string.a11y_hidden_ending)
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (row.obtained) Modifier.clickable(role = Role.Button, onClick = onOpen) else Modifier)
            .padding(horizontal = BnSpacing.xs, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BnSpacing.sm),
    ) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(if (row.obtained) Bn.accent.accent else Bn.colors.divider))
        Text(
            text = title,
            style = Bn.typography.body,
            color = if (row.obtained) Bn.colors.textPrimary else Bn.colors.textMuted,
            modifier = Modifier.weight(1f).semantics { contentDescription = spoken },
        )
        if (row.obtained) {
            Text(text = stringResource(Res.string.endings_obtained), style = Bn.typography.caption, color = Bn.accent.accent)
        }
    }
}
