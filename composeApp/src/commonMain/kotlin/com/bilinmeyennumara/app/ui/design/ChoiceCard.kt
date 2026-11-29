package com.bilinmeyennumara.app.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing

/**
 * Seçim kartı (E1): sahne modunda ekranın altında duran büyük kart. Metin oyuncunun ağzındandır (en fazla 40 karakter).
 * Basılınca ya da [selected] iken vurgu rengiyle dolar; [enabled] false iken (seçim yapıldıktan sonra kalanlar) söner.
 */
@Composable
fun ChoiceCard(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, selected: Boolean = false) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val active = selected || pressed
    val shape = RoundedCornerShape(BnSpacing.cardRadius)
    Box(
        modifier =
        modifier
            .fillMaxWidth()
            .heightIn(min = BnSpacing.choiceMinHeight)
            .clip(shape)
            .background(if (active) Bn.accent.container else Bn.colors.card)
            // Yüksek kontrastta (E9 §5.3) kenar tam vurgu renginde ve kalın.
            .border(
                width = if (Bn.highContrast) 2.dp else 1.dp,
                color = if (active || Bn.highContrast) Bn.accent.accent else Bn.accent.accentMuted,
                shape = shape,
            )
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = Bn.accent.accent),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ).padding(horizontal = BnSpacing.md, vertical = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = text,
            style = Bn.typography.label,
            color = if (enabled || selected) Bn.colors.textPrimary else Bn.colors.textDisabled,
        )
    }
}

/** Bir seçim grubunun kartları (2–3 seçenek), alt alta. [onChoose] seçeneğin listedeki sırasıyla çağrılır. */
@Composable
fun ChoiceList(options: List<String>, onChoose: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(BnSpacing.sm)) {
        options.forEachIndexed { index, text -> ChoiceCard(text = text, onClick = { onChoose(index) }) }
    }
}
