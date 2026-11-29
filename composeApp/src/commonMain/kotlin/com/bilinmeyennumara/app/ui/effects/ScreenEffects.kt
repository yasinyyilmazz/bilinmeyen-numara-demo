package com.bilinmeyennumara.app.ui.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.bilinmeyennumara.engine.model.EffectKind
import com.bilinmeyennumara.platform.HapticPattern

/** Senaryodaki bir `@efekt`; [id] her yeni efekt için artar (aynı efekt art arda gelse de yeniden oynar). */
data class EffectPulse(val kind: EffectKind, val id: Int)

/** Oynayan tek seferlik efektlerin ilerlemesi (0: yok, 0..1: oynuyor). */
class ScreenEffectsState(val shake: State<Float>, val glitch: State<Float>)

/**
 * Senaryodaki tek seferlik efektleri oynatır: sallanma, bozulma, titreşim. "Efektleri azalt" açıkken sadece titreşim çalışır.
 * Işığın sönüp yanması sahne durumudur ve [com.bilinmeyennumara.app.ui.screens.rememberLight] ile çizilir.
 */
@Composable
fun rememberScreenEffects(pulse: EffectPulse?): ScreenEffectsState {
    val policy = LocalEffects.current
    val haptics = rememberGameHaptics()
    val shake = remember { Animatable(0f) }
    val glitch = remember { Animatable(0f) }
    LaunchedEffect(pulse?.id) {
        val effect = pulse?.kind?.takeIf { policy.allows(it) } ?: return@LaunchedEffect
        when (effect) {
            EffectKind.SHAKE -> shake.play(SHAKE_MILLIS)
            EffectKind.GLITCH -> glitch.play(GLITCH_MILLIS)
            EffectKind.VIBRATION -> haptics.play(HapticPattern.EFFECT)
            else -> Unit
        }
    }
    return remember(shake, glitch) { ScreenEffectsState(shake.asState(), glitch.asState()) }
}

private suspend fun Animatable<Float, *>.play(millis: Int) {
    snapTo(0f)
    animateTo(1f, tween(millis, easing = LinearEasing))
    snapTo(0f)
}

/**
 * Ekranı sallar ve bozar. Değerler sadece çizim katmanında okunur. Bozulma: kesik kesik yatay kayma, renkli şeritler ve
 * tarama çizgileri; [tones] şeritlerin renkleri (vurgu, camgöbeği, eflatun).
 */
fun Modifier.screenEffects(effects: ScreenEffectsState, tones: List<Color>): Modifier = this
    .graphicsLayer {
        val g = effects.glitch.value
        val jitter = if (g > 0f && g < 1f) glitchFrame(glitchStep(g)).jitter * GLITCH_JITTER.toPx() else 0f
        translationX = shakeOffset(effects.shake.value, SHAKE_AMPLITUDE.toPx()) + jitter
    }.drawWithContent {
        drawContent()
        val g = effects.glitch.value
        if (g > 0f && g < 1f) {
            glitchFrame(glitchStep(g)).bars.forEach { bar ->
                drawRect(
                    color = tones[bar.tone % tones.size],
                    topLeft = Offset(bar.shift * size.width * BAR_SHIFT, bar.top * size.height),
                    size = Size(size.width, bar.height * size.height),
                    alpha = GLITCH_ALPHA,
                )
            }
            val line = 1.dp.toPx()
            val gap = SCANLINE_GAP.toPx()
            var y = 0f
            while (y < size.height) {
                drawRect(Color.Black, topLeft = Offset(0f, y), size = Size(size.width, line), alpha = SCANLINE_ALPHA)
                y += gap
            }
        }
    }

private fun glitchStep(progress: Float): Int = (progress * GLITCH_STEPS).toInt()

/** Bozulma şeritlerinin üç rengi: vurgu, camgöbeği, eflatun. */
fun glitchTones(accent: Color): List<Color> = listOf(accent, CYAN, MAGENTA)

private const val SHAKE_MILLIS = 520
private const val GLITCH_MILLIS = 650
private const val GLITCH_STEPS = 13
private const val GLITCH_ALPHA = 0.35f
private const val BAR_SHIFT = 0.08f
private const val SCANLINE_ALPHA = 0.12f
private val SHAKE_AMPLITUDE = 14.dp
private val GLITCH_JITTER = 10.dp
private val SCANLINE_GAP = 4.dp
private val CYAN = Color(0xFF00E5FF)
private val MAGENTA = Color(0xFFFF2BD6)
