package com.bilinmeyennumara.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.action_back
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import com.bilinmeyennumara.app.ui.design.turkishUppercase
import org.jetbrains.compose.resources.stringResource

/** Alt ekranların zemini: güvenli alan boşlukları ve kaydırılabilir içerik. */
@Composable
fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier =
        Modifier
            .fillMaxSize()
            .background(Bn.colors.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(BnSpacing.md),
        verticalArrangement = Arrangement.spacedBy(BnSpacing.md),
        content = content,
    )
}

/** Alt ekranların ortak iskeleti: geri düğmesi, başlık ([overline] varsa üstünde, ör. hikâyenin adı), içerik. */
@Composable
fun ScreenScaffold(title: String, onBack: () -> Unit, overline: String? = null, content: @Composable ColumnScope.() -> Unit) {
    ScreenColumn {
        BackLink(onBack)
        Column(verticalArrangement = Arrangement.spacedBy(BnSpacing.xs)) {
            overline?.let { Text(text = it.turkishUppercase(), style = Bn.typography.overline, color = Bn.accent.accent) }
            Text(text = title, style = Bn.typography.display, color = Bn.colors.textPrimary, modifier = Modifier.semantics { heading() })
        }
        content()
    }
}

@Composable
fun BackLink(onBack: () -> Unit) {
    Text(
        text = stringResource(Res.string.action_back),
        style = Bn.typography.label,
        color = Bn.colors.textSecondary,
        maxLines = 1,
        modifier =
        Modifier
            .heightIn(min = BnSpacing.minTouch)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onBack)
            .wrapContentHeight()
            .padding(horizontal = BnSpacing.sm, vertical = 12.dp),
    )
}

/** Kartın içinde tek satırlık bilgi notu (boş liste, "yakında"). */
@Composable
fun InfoNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = Bn.typography.body,
        color = Bn.colors.textSecondary,
        modifier =
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BnSpacing.cardRadius))
            .background(Bn.colors.surface)
            .padding(BnSpacing.md),
    )
}

/** Ekranın ana ya da ikincil düğmesi: [emphasized] ise hikâyenin vurgu rengiyle dolu. [enabled] false iken sönük. */
@Composable
fun NavButton(label: String, onClick: () -> Unit, emphasized: Boolean, enabled: Boolean = true) {
    val shape = RoundedCornerShape(BnSpacing.cardRadius)
    val background =
        when {
            !enabled -> Bn.colors.surface
            emphasized -> Bn.accent.accent
            else -> Bn.colors.surfaceRaised
        }
    Text(
        text = label,
        style = Bn.typography.label,
        color =
        when {
            !enabled -> Bn.colors.textDisabled
            emphasized -> Bn.accent.onAccent
            else -> Bn.colors.textSecondary
        },
        modifier =
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = BnSpacing.md, vertical = BnSpacing.md),
    )
}

/** Uzun ekranlarda bölüm başlığı (ör. Ayarlar'da "Bildirimler"). */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    // Ekran okuyucuda başlık; büyük harfle değil, okunur biçimde (E9 §3.1).
    Text(
        text = text.turkishUppercase(),
        style = Bn.typography.overline,
        color = Bn.colors.textMuted,
        modifier =
        modifier.padding(top = BnSpacing.sm).semantics {
            heading()
            contentDescription = text
        },
    )
}
