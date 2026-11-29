package com.bilinmeyennumara.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_daily_claimed
import com.bilinmeyennumara.app.resources.a11y_daily_day
import com.bilinmeyennumara.app.resources.a11y_daily_today
import com.bilinmeyennumara.app.resources.a11y_daily_upcoming
import com.bilinmeyennumara.app.resources.daily_claim
import com.bilinmeyennumara.app.resources.daily_claimed
import com.bilinmeyennumara.app.resources.daily_day
import com.bilinmeyennumara.app.resources.daily_reward
import com.bilinmeyennumara.app.resources.daily_reward_title
import com.bilinmeyennumara.app.resources.daily_rules
import com.bilinmeyennumara.app.resources.daily_unavailable
import com.bilinmeyennumara.app.store.DailyCalendar
import com.bilinmeyennumara.app.store.DayStatus
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import com.bilinmeyennumara.app.ui.components.InfoNote
import com.bilinmeyennumara.app.ui.components.NavButton
import com.bilinmeyennumara.app.ui.components.ScreenScaffold
import com.bilinmeyennumara.app.ui.design.turkishUppercase
import org.jetbrains.compose.resources.stringResource

/**
 * Günlük ödül (E7; seri ve telafi hakkı H3): 7 günlük takvim, 7. gün büyük ödül. [rewards] her günün anahtarı
 * (EconomyRules.dailyRewards).
 */
@Composable
fun DailyRewardScreen(calendar: DailyCalendar, rewards: List<Int>, onBack: () -> Unit, onClaim: () -> Unit) {
    ScreenScaffold(title = stringResource(Res.string.daily_reward_title), onBack = onBack) {
        Text(text = stringResource(Res.string.daily_rules), style = Bn.typography.body, color = Bn.colors.textSecondary)
        // İlk altı gün iki satırda, büyük ödül (7. gün) tek başına geniş.
        rewards.dropLast(1).chunked(ROW_DAYS).forEachIndexed { row, keys ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BnSpacing.sm)) {
                keys.forEachIndexed { i, amount ->
                    val day = row * ROW_DAYS + i + 1
                    DayCell(day, amount, calendar.status(day), Modifier.weight(1f))
                }
            }
        }
        DayCell(rewards.size, rewards.last(), calendar.status(rewards.size), Modifier.fillMaxWidth())
        when {
            calendar.claimedToday -> InfoNote(stringResource(Res.string.daily_claimed))
            calendar.claimable -> NavButton(label = stringResource(Res.string.daily_claim), onClick = onClaim, emphasized = true)
            else -> InfoNote(stringResource(Res.string.daily_unavailable))
        }
    }
}

@Composable
private fun DayCell(day: Int, keys: Int, status: DayStatus, modifier: Modifier) {
    val shape = RoundedCornerShape(BnSpacing.cardRadius)
    val statusText =
        stringResource(
            when (status) {
                DayStatus.CLAIMED -> Res.string.a11y_daily_claimed
                DayStatus.TODAY -> Res.string.a11y_daily_today
                DayStatus.UPCOMING -> Res.string.a11y_daily_upcoming
            },
        )
    val description = stringResource(Res.string.a11y_daily_day, day, keys, statusText)
    Column(
        modifier =
        modifier
            .heightIn(min = 88.dp)
            .clip(shape)
            .background(if (status == DayStatus.CLAIMED) Bn.accent.container else Bn.colors.surface)
            .border(1.dp, if (status == DayStatus.TODAY) Bn.accent.accent else Bn.colors.divider, shape)
            .testTag("gun-$day")
            .clearAndSetSemantics { contentDescription = description }
            .padding(BnSpacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(BnSpacing.xs),
    ) {
        Text(
            text = stringResource(Res.string.daily_day, day).turkishUppercase(),
            style = Bn.typography.overline,
            color = if (status == DayStatus.UPCOMING) Bn.colors.textMuted else Bn.colors.textSecondary,
        )
        Spacer(Modifier.weight(1f, fill = false))
        Text(
            text = stringResource(Res.string.daily_reward, keys),
            style = Bn.typography.title,
            color = if (status == DayStatus.UPCOMING) Bn.colors.textSecondary else Bn.accent.accent,
        )
    }
}

private const val ROW_DAYS = 3
