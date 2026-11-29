package com.bilinmeyennumara.app.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_keys
import com.bilinmeyennumara.app.resources.a11y_wait
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import org.jetbrains.compose.resources.stringResource

/**
 * Bekleme sayacı (E1): geçen süreyi gösteren halka, geri sayım ve bekleme metni ("Selin 47 dakika sonra yazacak").
 * Mesaj kutusu (E2) ve bekleme kartı (E7) kullanır. Süre motorun `Waiting` olayından gelir.
 */
@Composable
fun WaitCounter(label: String, remainingMillis: Long, totalMillis: Long, modifier: Modifier = Modifier) {
    val countdown = formatCountdown(remainingMillis)
    // Görünen sayaç saniyeli; okunuş dakika hassasiyetinde (E9 §3.3), yalnız odaklanınca.
    val description = stringResource(Res.string.a11y_wait, label.withoutFinalPeriod(), spokenRemaining(remainingMillis).text())
    val elapsed = if (totalMillis > 0) 1f - remainingMillis.coerceIn(0, totalMillis).toFloat() / totalMillis else 1f
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ProgressRing(progress = elapsed, track = Bn.colors.divider, color = Bn.accent.accent, modifier = Modifier.size(40.dp))
        Column {
            Text(text = countdown, style = Bn.typography.title, color = Bn.colors.textPrimary)
            Text(text = label, style = Bn.typography.caption, color = Bn.colors.textSecondary)
        }
    }
}

/** Anahtar sayacı: anahtar simgesi ve bakiye. [onClick] verilirse mağazayı açar. */
@Composable
fun KeyCounter(count: Int, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val description = stringResource(Res.string.a11y_keys, count)
    val clickable = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    Row(
        modifier =
        modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(50))
            .background(Bn.colors.surfaceRaised)
            .then(clickable)
            .clearAndSetSemantics { contentDescription = description }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BnSpacing.sm),
    ) {
        KeyGlyph(color = Bn.accent.accent, modifier = Modifier.size(18.dp))
        Text(text = count.toString(), style = Bn.typography.numeric, color = Bn.colors.textPrimary)
    }
}

@Composable
private fun ProgressRing(progress: Float, track: Color, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.clip(CircleShape)) {
        val stroke = 3.dp.toPx()
        val inset = stroke / 2
        val arcSize = Size(size.width - stroke, size.height - stroke)
        drawArc(
            track,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(stroke),
        )
        drawArc(
            color,
            startAngle = -90f,
            sweepAngle = 360f * progress.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}

/** Anahtar: halka baş, gövde ve iki diş. */
@Composable
private fun KeyGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.14f
        val ringRadius = size.minDimension * 0.22f
        val ringCenter = Offset(ringRadius + stroke / 2, size.height / 2)
        drawCircle(color, radius = ringRadius, center = ringCenter, style = Stroke(stroke))
        val shaftStart = ringCenter.x + ringRadius
        drawLine(color, Offset(shaftStart, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = stroke)
        drawLine(color, Offset(size.width * 0.78f, size.height / 2), Offset(size.width * 0.78f, size.height * 0.75f), strokeWidth = stroke)
        drawLine(color, Offset(size.width * 0.93f, size.height / 2), Offset(size.width * 0.93f, size.height * 0.7f), strokeWidth = stroke)
    }
}

/**
 * Okunuş kalıbı ("%1$s. Kalan süre …") cümleyi kendisi noktayla bitirir; metin zaten noktayla bitiyorsa ("Şarjı bitti.
 * Sabah yazacak.") ekran okuyucu çift nokta okumasın.
 */
internal fun String.withoutFinalPeriod(): String = trimEnd().trimEnd('.')
