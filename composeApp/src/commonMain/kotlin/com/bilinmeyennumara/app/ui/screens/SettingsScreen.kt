package com.bilinmeyennumara.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.bilinmeyennumara.app.dev.DeveloperActions
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_hour_earlier
import com.bilinmeyennumara.app.resources.a11y_hour_later
import com.bilinmeyennumara.app.resources.action_design_preview
import com.bilinmeyennumara.app.resources.action_dev_jump
import com.bilinmeyennumara.app.resources.action_dev_reset
import com.bilinmeyennumara.app.resources.action_dev_sample
import com.bilinmeyennumara.app.resources.dev_quick_mode
import com.bilinmeyennumara.app.resources.dev_quick_mode_hint
import com.bilinmeyennumara.app.resources.settings_account_note
import com.bilinmeyennumara.app.resources.settings_high_contrast
import com.bilinmeyennumara.app.resources.settings_high_contrast_hint
import com.bilinmeyennumara.app.resources.settings_music
import com.bilinmeyennumara.app.resources.settings_music_hint
import com.bilinmeyennumara.app.resources.settings_notifications
import com.bilinmeyennumara.app.resources.settings_notifications_hint
import com.bilinmeyennumara.app.resources.settings_privacy_note
import com.bilinmeyennumara.app.resources.settings_privacy_options
import com.bilinmeyennumara.app.resources.settings_quiet_end
import com.bilinmeyennumara.app.resources.settings_quiet_hours
import com.bilinmeyennumara.app.resources.settings_quiet_hours_hint
import com.bilinmeyennumara.app.resources.settings_quiet_start
import com.bilinmeyennumara.app.resources.settings_real_time
import com.bilinmeyennumara.app.resources.settings_real_time_hint
import com.bilinmeyennumara.app.resources.settings_reduce_effects
import com.bilinmeyennumara.app.resources.settings_reduce_effects_hint
import com.bilinmeyennumara.app.resources.settings_section_account
import com.bilinmeyennumara.app.resources.settings_section_developer
import com.bilinmeyennumara.app.resources.settings_section_display
import com.bilinmeyennumara.app.resources.settings_section_notifications
import com.bilinmeyennumara.app.resources.settings_section_privacy
import com.bilinmeyennumara.app.resources.settings_section_sound
import com.bilinmeyennumara.app.resources.settings_sounds
import com.bilinmeyennumara.app.resources.settings_sounds_hint
import com.bilinmeyennumara.app.resources.settings_text_large
import com.bilinmeyennumara.app.resources.settings_text_largest
import com.bilinmeyennumara.app.resources.settings_text_normal
import com.bilinmeyennumara.app.resources.settings_text_size
import com.bilinmeyennumara.app.resources.settings_text_small
import com.bilinmeyennumara.app.resources.settings_title
import com.bilinmeyennumara.app.resources.settings_vibration
import com.bilinmeyennumara.app.resources.settings_vibration_hint
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import com.bilinmeyennumara.app.ui.components.InfoNote
import com.bilinmeyennumara.app.ui.components.NavButton
import com.bilinmeyennumara.app.ui.components.ScreenScaffold
import com.bilinmeyennumara.app.ui.components.SectionLabel
import com.bilinmeyennumara.app.ui.design.SettingToggle
import com.bilinmeyennumara.data.AppSettings
import com.bilinmeyennumara.data.TextSize
import com.bilinmeyennumara.platform.rememberNotificationPermission
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Ayarlar (E7): bildirimler, gece sessiz saatleri, gerçek saat modu, ses ve titreşim, yazı boyutu, efektleri azalt,
 * hesap ve yedekleme, gizlilik. [onChange] ayarı değiştiren dönüşümü alır (DataStore'a yazılır).
 *
 * @param developer sadece geliştirme sürümünde verilir
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
    onBack: () -> Unit,
    developer: DeveloperActions? = null,
    extras: SettingsExtras = SettingsExtras(),
) {
    ScreenScaffold(title = stringResource(Res.string.settings_title), onBack = onBack) {
        NotificationSettings(settings, onChange, extras.onPermission)
        SectionLabel(stringResource(Res.string.settings_section_sound))
        Toggle(Res.string.settings_music, Res.string.settings_music_hint, settings.music) { v -> onChange { it.copy(music = v) } }
        Toggle(Res.string.settings_sounds, Res.string.settings_sounds_hint, settings.sounds) { v -> onChange { it.copy(sounds = v) } }
        Toggle(Res.string.settings_vibration, Res.string.settings_vibration_hint, settings.vibration) { v ->
            onChange { it.copy(vibration = v) }
        }
        SectionLabel(stringResource(Res.string.settings_section_display))
        TextSizeChoice(settings.textSize) { size -> onChange { it.copy(textSize = size) } }
        Toggle(Res.string.settings_reduce_effects, Res.string.settings_reduce_effects_hint, settings.reduceEffects) { v ->
            onChange { it.copy(reduceEffects = v) }
        }
        Toggle(Res.string.settings_high_contrast, Res.string.settings_high_contrast_hint, settings.highContrast) { v ->
            onChange { it.copy(highContrast = v) }
        }
        SectionLabel(stringResource(Res.string.settings_section_account))
        InfoNote(stringResource(Res.string.settings_account_note))
        SectionLabel(stringResource(Res.string.settings_section_privacy))
        InfoNote(stringResource(Res.string.settings_privacy_note))
        // Reklam onayı (UMP, F4): yalnız oyuncunun bölgesi gerektiriyorsa.
        extras.onPrivacyOptions?.let {
            NavButton(label = stringResource(Res.string.settings_privacy_options), onClick = it, emphasized = false)
        }
        developer?.let { tools ->
            SectionLabel(stringResource(Res.string.settings_section_developer))
            NavButton(label = stringResource(Res.string.action_design_preview), onClick = tools.onDesignPreview, emphasized = false)
            NavButton(label = stringResource(Res.string.action_dev_sample), onClick = tools.onLoadSample, emphasized = false)
            NavButton(label = stringResource(Res.string.action_dev_reset), onClick = tools.onReset, emphasized = false)
            // Hızlı test modu ve bölüme atlama (K4): emülatörde bölümleri dakikalarda oynamak için.
            Toggle(Res.string.dev_quick_mode, Res.string.dev_quick_mode_hint, tools.quickMode, tools.onQuickMode)
            NavButton(label = stringResource(Res.string.action_dev_jump), onClick = tools.onJumpToEpisode, emphasized = false)
        }
    }
}

@Composable
private fun NotificationSettings(
    settings: AppSettings,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
    onPermission: (granted: Boolean) -> Unit,
) {
    SectionLabel(stringResource(Res.string.settings_section_notifications))
    // Açılınca telefonun izni istenir (F1); izin verilmezse ayar kapalı kalır.
    val permission = rememberNotificationPermission()
    val scope = rememberCoroutineScope()
    Toggle(Res.string.settings_notifications, Res.string.settings_notifications_hint, settings.notifications) { v ->
        if (v) {
            scope.launch {
                val granted = permission.request()
                onPermission(granted)
                onChange { it.copy(notifications = granted) }
            }
        } else {
            onChange { it.copy(notifications = false) }
        }
    }
    Toggle(Res.string.settings_quiet_hours, Res.string.settings_quiet_hours_hint, settings.quietHours) { v ->
        onChange { it.copy(quietHours = v) }
    }
    if (settings.quietHours) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BnSpacing.sm)) {
            HourStepper(stringResource(Res.string.settings_quiet_start), settings.quietStartHour, Modifier.weight(1f)) { h ->
                onChange { it.copy(quietStartHour = h) }
            }
            HourStepper(stringResource(Res.string.settings_quiet_end), settings.quietEndHour, Modifier.weight(1f)) { h ->
                onChange { it.copy(quietEndHour = h) }
            }
        }
    }
    Toggle(Res.string.settings_real_time, Res.string.settings_real_time_hint, settings.realTimeMode) { v ->
        onChange { it.copy(realTimeMode = v) }
    }
}

@Composable
private fun Toggle(title: StringResource, hint: StringResource, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    SettingToggle(title = stringResource(title), hint = stringResource(hint), checked = checked, onCheckedChange = onCheckedChange)
}

/** Saat seçici: bir saat geri / ileri (gece yarısında döner). */
@Composable
private fun HourStepper(label: String, hour: Int, modifier: Modifier, onChange: (Int) -> Unit) {
    val time = hour.toString().padStart(2, '0') + ".00"
    Column(
        modifier =
        modifier
            .clip(RoundedCornerShape(BnSpacing.cardRadius))
            .background(Bn.colors.surface)
            .padding(BnSpacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = label, style = Bn.typography.caption, color = Bn.colors.textSecondary)
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepButton("‹", stringResource(Res.string.a11y_hour_earlier, label)) { onChange((hour - 1).mod(HOURS)) }
            Text(
                text = time,
                style = Bn.typography.numeric,
                color = Bn.colors.textPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).semantics { contentDescription = "$label $time" },
            )
            StepButton("›", stringResource(Res.string.a11y_hour_later, label)) { onChange((hour + 1).mod(HOURS)) }
        }
    }
}

@Composable
private fun StepButton(symbol: String, description: String, onClick: () -> Unit) {
    Text(
        text = symbol,
        style = Bn.typography.title,
        color = Bn.accent.accent,
        textAlign = TextAlign.Center,
        modifier =
        Modifier
            .size(BnSpacing.minTouch)
            .clip(RoundedCornerShape(BnSpacing.sm))
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description }
            .padding(top = BnSpacing.sm),
    )
}

@Composable
private fun TextSizeChoice(selected: TextSize, onSelect: (TextSize) -> Unit) {
    Text(text = stringResource(Res.string.settings_text_size), style = Bn.typography.label, color = Bn.colors.textPrimary)
    Row(modifier = Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(BnSpacing.xs)) {
        TextSize.entries.forEach { size ->
            val active = size == selected
            Text(
                text = stringResource(size.label()),
                style = Bn.typography.caption,
                color = if (active) Bn.accent.onAccent else Bn.colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier =
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(BnSpacing.sm))
                    .background(if (active) Bn.accent.accent else Bn.colors.surface)
                    .selectable(selected = active, role = Role.RadioButton, onClick = { onSelect(size) })
                    .padding(vertical = BnSpacing.md),
            )
        }
    }
}

private fun TextSize.label(): StringResource = when (this) {
    TextSize.SMALL -> Res.string.settings_text_small
    TextSize.NORMAL -> Res.string.settings_text_normal
    TextSize.LARGE -> Res.string.settings_text_large
    TextSize.LARGEST -> Res.string.settings_text_largest
}

private const val HOURS = 24

/**
 * Ayarlar'ın platforma bağlı ek eylemleri: reklam onayının gizlilik seçenekleri (F4; yalnız gerekiyorsa) ve bildirim izninin
 * sonucu (F6 ölçümü).
 */
data class SettingsExtras(val onPrivacyOptions: (() -> Unit)? = null, val onPermission: (granted: Boolean) -> Unit = {})
