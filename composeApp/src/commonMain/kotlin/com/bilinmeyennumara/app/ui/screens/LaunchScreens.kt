package com.bilinmeyennumara.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.bilinmeyennumara.app.launch.NotificationPreview
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_intro_notification
import com.bilinmeyennumara.app.resources.intro_hint
import com.bilinmeyennumara.app.resources.intro_now
import com.bilinmeyennumara.app.resources.intro_photo
import com.bilinmeyennumara.app.resources.intro_sender
import com.bilinmeyennumara.app.resources.intro_voice
import com.bilinmeyennumara.app.resources.warning_body
import com.bilinmeyennumara.app.resources.warning_continue
import com.bilinmeyennumara.app.resources.warning_reduce
import com.bilinmeyennumara.app.resources.warning_title
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import com.bilinmeyennumara.app.ui.components.ScreenColumn
import com.bilinmeyennumara.app.ui.design.ChoiceCard
import com.bilinmeyennumara.app.ui.effects.LocalEffects
import com.bilinmeyennumara.app.ui.effects.rememberGameHaptics
import com.bilinmeyennumara.platform.HapticPattern
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/**
 * Işık hassasiyeti uyarısı (E8 §5.1): sadece ilk açılışta. Hiçbir efekt ve animasyon yok; büyük yazıda kaydırılır.
 * İki seçenek eşit: "Efektleri azalt" ayarı açar, "Devam et" değiştirmez.
 */
@Composable
fun PhotosensitivityWarning(onReduce: () -> Unit, onContinue: () -> Unit) {
    ScreenColumn {
        Spacer(modifier = Modifier.height(BnSpacing.xl))
        Text(
            text = stringResource(Res.string.warning_title),
            style = Bn.typography.display,
            color = Bn.colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Text(text = stringResource(Res.string.warning_body), style = Bn.typography.body, color = Bn.colors.textPrimary)
        ChoiceCard(text = stringResource(Res.string.warning_reduce), onClick = onReduce)
        ChoiceCard(text = stringResource(Res.string.warning_continue), onClick = onContinue)
    }
}

/**
 * Gelen bildirim sahnesi (E8 §5.2): siyah ekran; [SHOW_DELAY_MILLIS] sonra titreşim (ayar açıksa) ve üstten bildirim
 * kartı. Kart tek düğmedir; dokununca [onOpen]. [HINT_DELAY_MILLIS] dokunulmazsa "Açmak için dokun" belirir.
 * "Efektleri azalt" açıksa kart kaymadan, anında görünür.
 */
@Composable
fun IncomingNotification(preview: NotificationPreview, onOpen: () -> Unit) {
    val effects = LocalEffects.current
    val haptics = rememberGameHaptics()
    var shown by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SHOW_DELAY_MILLIS)
        haptics.play(HapticPattern.EFFECT)
        shown = true
        delay(HINT_DELAY_MILLIS)
        hint = true
    }
    Box(modifier = Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding().padding(BnSpacing.md)) {
        AnimatedVisibility(
            visible = shown,
            enter = if (effects.reduce) EnterTransition.None else slideInVertically { -it } + fadeIn(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(BnSpacing.md), horizontalAlignment = Alignment.CenterHorizontally) {
                NotificationCard(preview, onOpen)
                if (hint) {
                    Text(text = stringResource(Res.string.intro_hint), style = Bn.typography.caption, color = Bn.colors.textMuted)
                }
            }
        }
    }
}

/** Uygulamanın kendi tasarımında bildirim kartı (gerçek sistem bildirimi F1'de). Ekran okuyucu tek cümle okur. */
@Composable
private fun NotificationCard(preview: NotificationPreview, onOpen: () -> Unit) {
    val sender = stringResource(Res.string.intro_sender)
    val body =
        when (preview) {
            is NotificationPreview.Text -> preview.text
            NotificationPreview.Photo -> stringResource(Res.string.intro_photo)
            NotificationPreview.Voice -> stringResource(Res.string.intro_voice)
        }
    val description = stringResource(Res.string.a11y_intro_notification, sender, body)
    Column(
        modifier =
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BnSpacing.cardRadius))
            .background(Bn.colors.card)
            .clickable(role = Role.Button, onClick = onOpen)
            .clearAndSetSemantics {
                contentDescription = description
                liveRegion = LiveRegionMode.Polite
                role = Role.Button
                onClick {
                    onOpen()
                    true
                }
            }.padding(BnSpacing.md),
        verticalArrangement = Arrangement.spacedBy(BnSpacing.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = sender, style = Bn.typography.label, color = Bn.colors.textPrimary, modifier = Modifier.weight(1f))
            Text(text = stringResource(Res.string.intro_now), style = Bn.typography.caption, color = Bn.colors.textSecondary)
        }
        Text(text = body, style = Bn.typography.body, color = Bn.colors.textPrimary)
    }
}

/** Siyah ekrandan sonra bildirimin gelişi. */
internal const val SHOW_DELAY_MILLIS = 1_200L

/** Bildirim göründükten sonra, dokunulmazsa ipucunun belirmesi. */
internal const val HINT_DELAY_MILLIS = 4_000L
