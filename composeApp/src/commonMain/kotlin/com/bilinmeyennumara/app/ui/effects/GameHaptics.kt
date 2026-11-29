package com.bilinmeyennumara.app.ui.effects

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.bilinmeyennumara.platform.HapticPattern
import com.bilinmeyennumara.platform.Haptics

/** Telefonun titreşimi (F3); uygulamanın kökünde verilir. Testlerde ve önizlemede titreşim yok. */
val LocalHaptics = staticCompositionLocalOf { Haptics { } }

/** Ayara bağlı titreşim (F3, rapor: ayarlardan kapatılabilir): Ayarlar'daki "Titreşim" kapalıysa hiçbir desen çalmaz. */
class GameHaptics(private val haptics: Haptics, private val enabled: Boolean) {
    fun play(pattern: HapticPattern) {
        if (enabled) haptics.play(pattern)
    }
}

@Composable
fun rememberGameHaptics(): GameHaptics {
    val haptics = LocalHaptics.current
    val enabled = LocalEffects.current.vibration
    return remember(haptics, enabled) { GameHaptics(haptics, enabled) }
}
