package com.bilinmeyennumara.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_ending_card
import com.bilinmeyennumara.app.resources.action_share
import com.bilinmeyennumara.app.resources.app_name
import com.bilinmeyennumara.app.resources.ending_card_hidden
import com.bilinmeyennumara.app.resources.ending_card_line
import com.bilinmeyennumara.app.resources.ending_card_season_end
import com.bilinmeyennumara.app.resources.ending_card_title
import com.bilinmeyennumara.app.resources.ending_card_unavailable
import com.bilinmeyennumara.app.resources.ending_share_text
import com.bilinmeyennumara.app.story.EndingCardState
import com.bilinmeyennumara.app.story.StoryInfo
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import com.bilinmeyennumara.app.ui.components.InfoNote
import com.bilinmeyennumara.app.ui.components.NavButton
import com.bilinmeyennumara.app.ui.components.ScreenScaffold
import com.bilinmeyennumara.app.ui.design.turkishUppercase
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Son kartının görselinin test etiketi. */
const val ENDING_CARD_TAG: String = "son-karti"

/**
 * Son kartı (E7): sezon sonunda paylaşılabilir görsel (rapor: "Selin'i kurtardım. Sen?"). Kart ekranda çizildiği gibi
 * yakalanır ([onShare] görseli ve paylaşım metnini alır); görsel I2'de gelene kadar hikâyenin renginden kurulur.
 */
@Composable
fun EndingCardScreen(story: StoryInfo, state: EndingCardState, onBack: () -> Unit, onShare: (image: ImageBitmap, text: String) -> Unit) {
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    ScreenScaffold(title = stringResource(Res.string.ending_card_title), overline = stringResource(story.title), onBack = onBack) {
        when (state) {
            EndingCardState.Loading -> Unit

            EndingCardState.Unavailable -> InfoNote(stringResource(Res.string.ending_card_unavailable))

            is EndingCardState.Ready -> {
                val shareText = stringResource(Res.string.ending_share_text, stringResource(story.title), state.title)
                EndingCardArt(
                    story = story,
                    ending = state,
                    // Köşeler ekranda yuvarlak; yakalanan görsel dikdörtgen (paylaşılan görselde saydam köşe kalmasın).
                    modifier =
                    Modifier
                        .clip(RoundedCornerShape(BnSpacing.cardRadius))
                        .drawWithContent {
                            layer.record { this@drawWithContent.drawContent() }
                            drawLayer(layer)
                        }.testTag(ENDING_CARD_TAG),
                )
                NavButton(
                    label = stringResource(Res.string.action_share),
                    onClick = { scope.launch { onShare(layer.toImageBitmap(), shareText) } },
                    emphasized = true,
                )
            }
        }
    }
}

@Composable
private fun EndingCardArt(story: StoryInfo, ending: EndingCardState.Ready, modifier: Modifier) {
    val label = stringResource(if (ending.hidden) Res.string.ending_card_hidden else Res.string.ending_card_season_end, ending.season)
    // Kart görseli tek odak (E9 §3.6): "Son kartı: Test hikâyesi, 1. sezon sonu, Kaçış".
    val spoken = stringResource(Res.string.a11y_ending_card, stringResource(story.title), label, ending.title)
    Column(
        modifier =
        modifier
            .clearAndSetSemantics { contentDescription = spoken }
            .fillMaxWidth()
            .aspectRatio(CARD_ASPECT)
            .background(Brush.verticalGradient(listOf(Bn.accent.container, Bn.colors.surface, Bn.colors.background)))
            .border(1.dp, Bn.accent.accentMuted)
            .padding(BnSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(BnSpacing.xs),
    ) {
        Text(text = stringResource(story.maskedNumber), style = Bn.typography.overline, color = Bn.colors.textSecondary)
        Text(text = stringResource(story.title), style = Bn.typography.title, color = Bn.colors.textPrimary)
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.width(BnSpacing.xl).height(2.dp).background(Bn.accent.accent))
        Text(
            text = label.turkishUppercase(),
            style = Bn.typography.overline,
            color = Bn.accent.accent,
            modifier = Modifier.padding(top = BnSpacing.sm),
        )
        Text(text = ending.title, style = Bn.typography.display, color = Bn.colors.textPrimary)
        Text(
            text = stringResource(Res.string.ending_card_line),
            style = Bn.typography.body,
            color = Bn.colors.textSecondary,
            modifier = Modifier.padding(top = BnSpacing.sm),
        )
        Spacer(Modifier.weight(1f))
        Text(text = stringResource(Res.string.app_name).turkishUppercase(), style = Bn.typography.overline, color = Bn.colors.textMuted)
    }
}

/** Paylaşılan görselin oranı (4:5, sosyal ağlarda dikey gönderi). */
private const val CARD_ASPECT = 4f / 5f
