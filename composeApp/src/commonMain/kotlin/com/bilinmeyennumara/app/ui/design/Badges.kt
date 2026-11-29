package com.bilinmeyennumara.app.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_unread
import com.bilinmeyennumara.app.theme.Bn
import org.jetbrains.compose.resources.stringResource

/** Okunmamış mesaj rozeti (E1): hikâyenin vurgu renginde sayı. 0 ise hiçbir şey çizilmez; 99'dan fazlası `99+`. */
@Composable
fun UnreadBadge(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    val description = stringResource(Res.string.a11y_unread, count)
    Box(
        modifier =
        modifier
            .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
            .clip(RoundedCornerShape(50))
            .background(Bn.accent.accent)
            // Yüksek kontrastta (E9 §5.3) zeminden ayrılsın diye çerçeve.
            .then(if (Bn.highContrast) Modifier.border(2.dp, Bn.colors.textPrimary, RoundedCornerShape(50)) else Modifier)
            .clearAndSetSemantics { contentDescription = description }
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = badgeText(count),
            style = Bn.typography.numeric.copy(fontSize = 12.sp, lineHeight = 16.sp),
            color = Bn.accent.onAccent,
        )
    }
}

/** Sayısız yenilik noktası (ör. Arşiv'de değişen öğe, yeni bölüm). */
@Composable
fun DotBadge(modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(8.dp).clip(CircleShape).background(Bn.accent.accent))
}

/** Kısa durum etiketi: "YENİ", "YAKINDA", gizli son için "???". Türkçe büyük harfle yazılır. */
@Composable
fun TagBadge(text: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(6.dp)
    Text(
        text = text.turkishUppercase(),
        style = Bn.typography.overline,
        color = Bn.accent.accent,
        modifier =
        modifier
            .clip(shape)
            .background(Bn.accent.accentMuted)
            .border(1.dp, Bn.accent.accent.copy(alpha = 0.5f), shape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}
