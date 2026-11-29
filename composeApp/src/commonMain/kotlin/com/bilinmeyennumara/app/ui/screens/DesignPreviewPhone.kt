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

/** Telefon anı (E4): kamera geri çekilmesi, oda, ışık. Geçişin akıcılığı bu düğmelerle tekrar tekrar denenebilir. */
@Composable
internal fun PhoneMomentSample() {
    var inPhone by remember { mutableStateOf(false) }
    var lightOff by remember { mutableStateOf(false) }
    val light = rememberLight(lightOff)
    Box(modifier = Modifier.fillMaxWidth().height(560.dp).clip(RoundedCornerShape(BnSpacing.cardRadius))) {
        PhoneMomentLayout(room = if (inPhone) PhoneRoom("oda_karanlik") else null, light = light) {
            Box(modifier = Modifier.fillMaxSize().background(Bn.colors.surface)) {
                SceneSample()
            }
        }
    }
    ChoiceCard(
        text = stringResource(if (inPhone) Res.string.preview_phone_exit else Res.string.preview_phone_enter),
        onClick = { inPhone = !inPhone },
    )
    ChoiceCard(
        text = stringResource(if (lightOff) Res.string.preview_light_on else Res.string.preview_light_off),
        onClick = { lightOff = !lightOff },
    )
}
