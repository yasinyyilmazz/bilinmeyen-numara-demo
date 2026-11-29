package com.bilinmeyennumara.app.ui.design

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_photo
import com.bilinmeyennumara.app.resources.a11y_typing
import com.bilinmeyennumara.app.resources.a11y_voice_pause
import com.bilinmeyennumara.app.resources.a11y_voice_play
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import org.jetbrains.compose.resources.stringResource

/** Balonun kimden geldiği: karakter (sola yaslı) ya da oyuncu, "Sen" (sağa yaslı). */
enum class BubbleSide { INCOMING, OUTGOING }

/**
 * Mesaj balonu (E1). Sahne modunda illüstrasyonun üstünde süzülür: karakterin balonu koyu ve yarı saydam,
 * oyuncunun balonu hikâyenin vurgu renginde. Konuşanın tarafındaki üst köşe sivridir (kuyruk yerine).
 * Hiçbir gerçek mesajlaşma uygulamasının görünümünü taklit etmez (rapor, telif).
 */
@Composable
fun MessageBubble(side: BubbleSide, modifier: Modifier = Modifier, speaker: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val incoming = side == BubbleSide.INCOMING
    val radius = BnSpacing.bubbleRadius
    val tail = BnSpacing.bubbleTailRadius
    val shape =
        if (incoming) {
            RoundedCornerShape(topStart = tail, topEnd = radius, bottomEnd = radius, bottomStart = radius)
        } else {
            RoundedCornerShape(topStart = radius, topEnd = tail, bottomEnd = radius, bottomStart = radius)
        }
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = if (incoming) Arrangement.Start else Arrangement.End) {
        Column(
            modifier =
            Modifier
                .widthIn(max = BnSpacing.bubbleMaxWidth)
                .clip(shape)
                .background(if (incoming) Bn.colors.bubbleIncoming else Bn.accent.container)
                .border(1.dp, if (incoming) Bn.colors.divider else Bn.accent.accentMuted, shape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (incoming && speaker != null) {
                // Büyük harfli ad harf harf okunmasın; konuşan satırın okunuşunda zaten var (E9 §3.1).
                Text(
                    text = speaker.turkishUppercase(),
                    style = Bn.typography.overline,
                    color = Bn.accent.accent,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
            content()
        }
    }
}

/** Metin mesajı. */
@Composable
fun TextMessage(text: String, side: BubbleSide, modifier: Modifier = Modifier, speaker: String? = null) {
    MessageBubble(side = side, modifier = modifier, speaker = speaker) {
        Text(text = text, style = Bn.typography.message, color = Bn.colors.textPrimary)
    }
}

/**
 * Fotoğraf eki. [image] paketten yüklenene kadar çerçeveli boş bir alan görünür. Dokununca büyük görüntüleyici
 * ya da delil ekranı açılır (E3, E6). [caption] fotoğrafın altındaki yazıdır, boş olabilir.
 */
@Composable
fun PhotoMessage(caption: String?, onOpen: () -> Unit, modifier: Modifier = Modifier, speaker: String? = null, image: Painter? = null) {
    val photoDescription = stringResource(Res.string.a11y_photo)
    MessageBubble(side = BubbleSide.INCOMING, modifier = modifier, speaker = speaker) {
        Box(
            modifier =
            Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.verticalGradient(listOf(Bn.colors.surfaceRaised, Bn.colors.surface)))
                .clickable(role = Role.Image, onClick = onOpen)
                .semantics { contentDescription = caption ?: photoDescription },
            contentAlignment = Alignment.Center,
        ) {
            if (image != null) {
                Image(painter = image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                PhotoGlyph(color = Bn.colors.textMuted, modifier = Modifier.size(40.dp))
            }
        }
        if (!caption.isNullOrEmpty()) {
            Text(text = caption, style = Bn.typography.message, color = Bn.colors.textPrimary)
        }
    }
}

/** Sesli mesajın oynatma durumu. [progress] 0–1 arası. */
data class VoiceState(val durationMillis: Long, val playing: Boolean = false, val progress: Float = 0f)

/**
 * Sesli mesaj: oynat/durdur, dalga çubukları, süre ve yazılı hâli. Yazılı hâli formatta zorunludur (erişilebilirlik)
 * ve her zaman görünür.
 */
@Composable
fun VoiceMessage(transcript: String, state: VoiceState, onToggle: () -> Unit, modifier: Modifier = Modifier, speaker: String? = null) {
    val toggleDescription = stringResource(if (state.playing) Res.string.a11y_voice_pause else Res.string.a11y_voice_play)
    // Balonun okunuşunu çağıran verir (E9 §3.2: "Kerem, sesli mesaj, 2 saniye: …"); süre ve yazılı hâl ayrıca okunmaz.
    // Oynat/durdur düğmesi ayrı odak kalır.
    val hidden = Modifier.clearAndSetSemantics {}
    MessageBubble(side = BubbleSide.INCOMING, modifier = modifier, speaker = speaker) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier =
                Modifier
                    .size(BnSpacing.minTouch)
                    .clip(CircleShape)
                    .background(Bn.accent.accent)
                    .clickable(role = Role.Button, onClick = onToggle)
                    .semantics { contentDescription = toggleDescription },
                contentAlignment = Alignment.Center,
            ) {
                PlayPauseGlyph(playing = state.playing, color = Bn.accent.onAccent, modifier = Modifier.size(16.dp))
            }
            Waveform(seed = transcript, progress = state.progress, modifier = Modifier.weight(1f).height(32.dp))
            Text(
                text = formatCountdown(state.durationMillis),
                style = Bn.typography.numeric,
                color = Bn.colors.textSecondary,
                modifier = hidden,
            )
        }
        Text(text = transcript, style = Bn.typography.caption, color = Bn.colors.textSecondary, modifier = hidden)
    }
}

/**
 * "Yazıyor…" göstergesi: karakterin balonunda sırayla parlayan üç nokta.
 * [animate] false ise (efektleri azalt) noktalar sabit durur.
 */
@Composable
fun TypingIndicator(speaker: String, modifier: Modifier = Modifier, animate: Boolean = true) {
    val description = stringResource(Res.string.a11y_typing, speaker)
    val phase by rememberInfiniteTransition()
        .animateFloat(
            initialValue = 0f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 1_200, easing = LinearEasing), RepeatMode.Restart),
        )
    MessageBubble(side = BubbleSide.INCOMING, modifier = modifier.semantics { contentDescription = description }, speaker = speaker) {
        val dotColor = Bn.colors.textPrimary
        Canvas(modifier = Modifier.size(width = 36.dp, height = 12.dp)) {
            val r = size.height / 3
            repeat(3) { i ->
                // Her nokta sırası gelince parlar; diğerleri sönük kalır.
                val distance = if (animate) minOf(kotlin.math.abs(phase - i), 3f - kotlin.math.abs(phase - i)) else 1f
                val alpha = (1f - distance).coerceIn(0.3f, 1f)
                drawCircle(dotColor.copy(alpha = alpha), radius = r, center = Offset(r + i * (size.width - 2 * r) / 2, size.height / 2))
            }
        }
    }
}

@Composable
private fun Waveform(seed: String, progress: Float, modifier: Modifier = Modifier) {
    val played = Bn.accent.accent
    val rest = Bn.colors.textMuted
    Canvas(modifier = modifier) {
        val bars = 28
        val heights = waveformHeights(seed, bars)
        val gap = 2.dp.toPx()
        val barWidth = (size.width - gap * (bars - 1)) / bars
        heights.forEachIndexed { i, h ->
            val barHeight = size.height * h
            val color = if ((i + 0.5f) / bars <= progress) played else rest
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (barWidth + gap), (size.height - barHeight) / 2),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2),
            )
        }
    }
}

@Composable
private fun PlayPauseGlyph(playing: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        if (playing) {
            val w = size.width / 3
            drawRect(color, topLeft = Offset(0f, 0f), size = Size(w, size.height))
            drawRect(color, topLeft = Offset(size.width - w, 0f), size = Size(w, size.height))
        } else {
            val path =
                Path().apply {
                    moveTo(size.width * 0.15f, 0f)
                    lineTo(size.width, size.height / 2)
                    lineTo(size.width * 0.15f, size.height)
                    close()
                }
            drawPath(path, color)
        }
    }
}

/** Fotoğraf yer tutucusu: çerçeve, güneş ve dağ çizgisi. Görseller (I2) gelene kadar. */
@Composable
internal fun PhotoGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = 2.dp.toPx())
        drawRoundRect(color, cornerRadius = CornerRadius(4.dp.toPx()), style = stroke)
        drawCircle(color, radius = size.minDimension * 0.09f, center = Offset(size.width * 0.7f, size.height * 0.32f))
        val path =
            Path().apply {
                moveTo(size.width * 0.12f, size.height * 0.8f)
                lineTo(size.width * 0.4f, size.height * 0.45f)
                lineTo(size.width * 0.6f, size.height * 0.68f)
                lineTo(size.width * 0.72f, size.height * 0.56f)
                lineTo(size.width * 0.88f, size.height * 0.8f)
            }
        drawPath(path, color, style = stroke)
    }
}
