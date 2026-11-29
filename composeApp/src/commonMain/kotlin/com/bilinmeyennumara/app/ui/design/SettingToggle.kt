package com.bilinmeyennumara.app.ui.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing

/** Ayar satırı: başlık, açıklama ve anahtar. Satırın tamamı dokunulabilir; ekran okuyucu tek bir anahtar olarak okur. */
@Composable
fun SettingToggle(title: String, hint: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier =
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BnSpacing.cardRadius))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = BnSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BnSpacing.md),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(BnSpacing.xs)) {
            Text(text = title, style = Bn.typography.label, color = Bn.colors.textPrimary)
            Text(text = hint, style = Bn.typography.caption, color = Bn.colors.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors =
            SwitchDefaults.colors(
                checkedThumbColor = Bn.accent.onAccent,
                checkedTrackColor = Bn.accent.accent,
                uncheckedThumbColor = Bn.colors.textSecondary,
                uncheckedTrackColor = Bn.colors.surfaceRaised,
                uncheckedBorderColor = Bn.colors.divider,
            ),
        )
    }
}
