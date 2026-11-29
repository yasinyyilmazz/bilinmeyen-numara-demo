package com.bilinmeyennumara.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.action_back
import com.bilinmeyennumara.app.resources.preview_choice_1
import com.bilinmeyennumara.app.resources.preview_choice_2
import com.bilinmeyennumara.app.resources.preview_choice_3
import com.bilinmeyennumara.app.resources.preview_light_off
import com.bilinmeyennumara.app.resources.preview_light_on
import com.bilinmeyennumara.app.resources.preview_message_1
import com.bilinmeyennumara.app.resources.preview_message_2
import com.bilinmeyennumara.app.resources.preview_message_player
import com.bilinmeyennumara.app.resources.preview_phone_enter
import com.bilinmeyennumara.app.resources.preview_phone_exit
import com.bilinmeyennumara.app.resources.preview_photo_caption
import com.bilinmeyennumara.app.resources.preview_section_accent
import com.bilinmeyennumara.app.resources.preview_section_badges
import com.bilinmeyennumara.app.resources.preview_section_choices
import com.bilinmeyennumara.app.resources.preview_section_colors
import com.bilinmeyennumara.app.resources.preview_section_counters
import com.bilinmeyennumara.app.resources.preview_section_messages
import com.bilinmeyennumara.app.resources.preview_section_phone
import com.bilinmeyennumara.app.resources.preview_section_type
import com.bilinmeyennumara.app.resources.preview_speaker
import com.bilinmeyennumara.app.resources.preview_tag_hidden
import com.bilinmeyennumara.app.resources.preview_tag_new
import com.bilinmeyennumara.app.resources.preview_tag_soon
import com.bilinmeyennumara.app.resources.preview_title
import com.bilinmeyennumara.app.resources.preview_type_sample
import com.bilinmeyennumara.app.resources.preview_voice_transcript
import com.bilinmeyennumara.app.resources.preview_wait_label
import com.bilinmeyennumara.app.resources.preview_wait_long_label
import com.bilinmeyennumara.app.resources.story_ayla1998_title
import com.bilinmeyennumara.app.resources.story_gece0312_title
import com.bilinmeyennumara.app.resources.story_kayipsinyal_title
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import com.bilinmeyennumara.app.theme.StoryAccent
import com.bilinmeyennumara.app.theme.StoryAccentScope
import com.bilinmeyennumara.app.theme.StoryAccents
import com.bilinmeyennumara.app.ui.components.NavButton
import com.bilinmeyennumara.app.ui.design.BubbleSide
import com.bilinmeyennumara.app.ui.design.ChoiceCard
import com.bilinmeyennumara.app.ui.design.DotBadge
import com.bilinmeyennumara.app.ui.design.KeyCounter
import com.bilinmeyennumara.app.ui.design.PhotoMessage
import com.bilinmeyennumara.app.ui.design.TagBadge
import com.bilinmeyennumara.app.ui.design.TextMessage
import com.bilinmeyennumara.app.ui.design.TypingIndicator
import com.bilinmeyennumara.app.ui.design.UnreadBadge
import com.bilinmeyennumara.app.ui.design.VoiceMessage
import com.bilinmeyennumara.app.ui.design.VoiceState
import com.bilinmeyennumara.app.ui.design.WaitCounter
import com.bilinmeyennumara.app.ui.design.turkishUppercase
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Tasarım önizleme (E1 kabul kriteri): bütün token'lar ve bileşenler tek ekranda, seçilen hikâyenin vurgu rengiyle.
 * Sadece geliştirme sürümünde Ayarlar'dan açılır; oyuncu görmez.
 */
@Composable
fun DesignPreviewScreen(onBack: () -> Unit) {
    val accents =
        listOf(
            Res.string.story_gece0312_title to StoryAccents.Gece0312,
            Res.string.story_kayipsinyal_title to StoryAccents.KayipSinyal,
            Res.string.story_ayla1998_title to StoryAccents.Ayla1998,
        )
    var selected by remember { mutableIntStateOf(0) }
    StoryAccentScope(accents[selected].second) {
        Column(
            modifier =
            Modifier
                .fillMaxSize()
                .background(Bn.colors.background)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(BnSpacing.md),
            verticalArrangement = Arrangement.spacedBy(BnSpacing.lg),
        ) {
            NavButton(label = stringResource(Res.string.action_back), onClick = onBack, emphasized = false)
            Text(
                text = stringResource(Res.string.preview_title).turkishUppercase(),
                style = Bn.typography.display,
                color = Bn.colors.textPrimary,
            )
            Section(Res.string.preview_section_accent) { AccentPicker(accents, selected, onSelect = { selected = it }) }
            Section(Res.string.preview_section_colors) { ColorSwatches() }
            Section(Res.string.preview_section_type) { TypeSamples() }
            Section(Res.string.preview_section_messages) { SceneSample() }
            Section(Res.string.preview_section_choices) { ChoiceSamples() }
            Section(Res.string.preview_section_counters) { CounterSamples() }
            Section(Res.string.preview_section_badges) { BadgeSamples() }
            Section(Res.string.preview_section_phone) { PhoneMomentSample() }
        }
    }
}

@Composable
private fun Section(title: StringResource, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(BnSpacing.sm)) {
        Text(text = stringResource(title).turkishUppercase(), style = Bn.typography.overline, color = Bn.colors.textSecondary)
        content()
    }
}

@Composable
private fun AccentPicker(accents: List<Pair<StringResource, StoryAccent>>, selected: Int, onSelect: (Int) -> Unit) {
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(BnSpacing.sm)) {
        accents.forEachIndexed { index, (name, accent) ->
            val shape = RoundedCornerShape(50)
            Text(
                text = stringResource(name),
                style = Bn.typography.label,
                maxLines = 1,
                softWrap = false,
                color = if (index == selected) accent.onAccent else accent.accent,
                modifier =
                Modifier
                    .clip(shape)
                    .background(if (index == selected) accent.accent else accent.accentMuted)
                    .clickable(role = Role.Tab) { onSelect(index) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

/** Renk token'ları; adlar koddaki token adlarıdır (geliştirici ekranı). */
@Composable
private fun ColorSwatches() {
    val swatches =
        listOf(
            "background" to Bn.colors.background,
            "surface" to Bn.colors.surface,
            "surfaceRaised" to Bn.colors.surfaceRaised,
            "bubbleIncoming" to Bn.colors.bubbleIncoming,
            "card" to Bn.colors.card,
            "textPrimary" to Bn.colors.textPrimary,
            "textSecondary" to Bn.colors.textSecondary,
            "textMuted" to Bn.colors.textMuted,
            "textDisabled" to Bn.colors.textDisabled,
            "divider" to Bn.colors.divider,
            "danger" to Bn.colors.danger,
            "accent" to Bn.accent.accent,
            "container" to Bn.accent.container,
        )
    Column(verticalArrangement = Arrangement.spacedBy(BnSpacing.sm)) {
        swatches.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(BnSpacing.sm)) {
                row.forEach { (name, color) -> Swatch(name, color, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Swatch(name: String, color: Color, modifier: Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(BnSpacing.xs)) {
        Box(
            modifier =
            Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(color)
                .border(1.dp, Bn.colors.divider, RoundedCornerShape(8.dp)),
        )
        Text(text = name, style = Bn.typography.caption, color = Bn.colors.textSecondary, maxLines = 1)
    }
}

@Composable
private fun TypeSamples() {
    val sample = stringResource(Res.string.preview_type_sample)
    Column(verticalArrangement = Arrangement.spacedBy(BnSpacing.sm)) {
        Text(
            stringResource(Res.string.story_gece0312_title).turkishUppercase(),
            style = Bn.typography.display,
            color = Bn.colors.textPrimary,
        )
        Text(stringResource(Res.string.story_kayipsinyal_title), style = Bn.typography.title, color = Bn.colors.textPrimary)
        Text(sample, style = Bn.typography.message, color = Bn.colors.textPrimary)
        Text(sample, style = Bn.typography.body, color = Bn.colors.textPrimary)
        Text(stringResource(Res.string.preview_choice_1), style = Bn.typography.label, color = Bn.colors.textPrimary)
        Text(sample, style = Bn.typography.caption, color = Bn.colors.textSecondary)
        Text(stringResource(Res.string.preview_speaker).turkishUppercase(), style = Bn.typography.overline, color = Bn.accent.accent)
        Text("0:47:12 · 12 · 99+", style = Bn.typography.numeric, color = Bn.colors.textPrimary)
    }
}

/** Sahne modu: illüstrasyonun yerine vurgu renginden bir geçiş, üstünde süzülen balonlar. */
@Composable
internal fun SceneSample() {
    val speaker = stringResource(Res.string.preview_speaker)
    val transcript = stringResource(Res.string.preview_voice_transcript)
    var voice by remember { mutableStateOf(VoiceState(durationMillis = 14_000, progress = 0.35f)) }
    var progress by remember { mutableFloatStateOf(0.35f) }
    LaunchedEffect(voice.playing) {
        while (voice.playing && progress < 1f) {
            delay(100)
            progress = (progress + 0.01f).coerceAtMost(1f)
        }
        if (progress >= 1f) {
            voice = voice.copy(playing = false)
            progress = 0f
        }
    }
    Column(
        modifier =
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BnSpacing.cardRadius))
            .background(Brush.verticalGradient(listOf(Bn.accent.accentMuted, Bn.colors.surface, Bn.colors.sceneScrim)))
            .padding(BnSpacing.md),
        verticalArrangement = Arrangement.spacedBy(BnSpacing.sm),
    ) {
        TextMessage(stringResource(Res.string.preview_message_1), BubbleSide.INCOMING, speaker = speaker)
        TextMessage(stringResource(Res.string.preview_message_2), BubbleSide.INCOMING)
        TextMessage(stringResource(Res.string.preview_message_player), BubbleSide.OUTGOING)
        PhotoMessage(caption = stringResource(Res.string.preview_photo_caption), onOpen = {}, speaker = speaker)
        VoiceMessage(
            transcript = transcript,
            state = voice.copy(progress = progress),
            onToggle = { voice = voice.copy(playing = !voice.playing) },
        )
        TypingIndicator(speaker = speaker)
    }
}

@Composable
private fun ChoiceSamples() {
    val options = listOf(Res.string.preview_choice_1, Res.string.preview_choice_2, Res.string.preview_choice_3)
    var chosen by remember { mutableStateOf<Int?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(BnSpacing.sm)) {
        options.forEachIndexed { index, text ->
            ChoiceCard(
                text = stringResource(text),
                onClick = { chosen = if (chosen == index) null else index },
                enabled = chosen == null || chosen == index,
                selected = chosen == index,
            )
        }
    }
}

@Composable
private fun CounterSamples() {
    val total = 60 * 60_000L
    var remaining by remember { mutableLongStateOf(47 * 60_000L + 12_000L) }
    LaunchedEffect(Unit) {
        while (remaining > 0) {
            delay(1_000)
            remaining -= 1_000
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(BnSpacing.md)) {
        WaitCounter(label = stringResource(Res.string.preview_wait_label), remainingMillis = remaining, totalMillis = total)
        WaitCounter(label = stringResource(Res.string.preview_wait_long_label), remainingMillis = 3_909_000, totalMillis = 4 * 3_600_000L)
        KeyCounter(count = 12, onClick = {})
    }
}

@Composable
private fun BadgeSamples() {
    Row(horizontalArrangement = Arrangement.spacedBy(BnSpacing.md), verticalAlignment = Alignment.CenterVertically) {
        UnreadBadge(count = 1)
        UnreadBadge(count = 3)
        UnreadBadge(count = 120)
        DotBadge()
        Box(modifier = Modifier.size(1.dp))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(BnSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
        TagBadge(text = stringResource(Res.string.preview_tag_new))
        TagBadge(text = stringResource(Res.string.preview_tag_soon))
        TagBadge(text = stringResource(Res.string.preview_tag_hidden))
    }
}
