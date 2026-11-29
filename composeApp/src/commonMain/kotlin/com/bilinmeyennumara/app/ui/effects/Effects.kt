package com.bilinmeyennumara.app.ui.effects

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.bilinmeyennumara.engine.model.EffectKind
import kotlin.math.PI
import kotlin.math.sin

/**
 * Hangi efektlerin çalışacağı (E5). Rapor (erişilebilirlik): "efektleri azalt" açıkken yanıp sönen ışık ve ekran sallanması
 * kapanır. Burada daha geniş tutuldu: bozulma, sallanma, ışık titremesi, parçacıklar ve hareketli arka plan kapanır;
 * titreşim (senaryo formatı) çalışmaya devam eder.
 */
@Immutable
data class EffectsPolicy(val reduce: Boolean, val vibration: Boolean = true) {
    /**
     * Senaryodaki `@efekt` görsel ya da dokunsal olarak oynatılır mı. Işığın sönmesi yine olur, sadece titremez.
     * Titreşim "efektleri azalt"tan bağımsız, kendi ayarıyla (E7) kapanır.
     */
    fun allows(effect: EffectKind): Boolean = if (effect == EffectKind.VIBRATION) vibration else !reduce

    val particles: Boolean get() = !reduce
    val parallax: Boolean get() = !reduce
    val lightFlicker: Boolean get() = !reduce
}

/** Ayarlardan gelen efekt kuralı; uygulamanın kökünde verilir. */
val LocalEffects = staticCompositionLocalOf { EffectsPolicy(reduce = false) }

/**
 * Ekran sallanması: [progress] 0→1 boyunca sönümlenen salınım (piksel). Sonunda sıfıra döner.
 * @param amplitude en büyük kayma
 */
fun shakeOffset(progress: Float, amplitude: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return (sin(p * SHAKE_CYCLES * 2 * PI).toFloat() * amplitude * (1f - p))
}

/** Bozulmanın bir karesi: yatay kayma (−1..1) ve renkli şeritler. Aynı [step] hep aynı görünür. */
data class GlitchFrame(val jitter: Float, val bars: List<GlitchBar>)

/** Ekran yüksekliğinin oranı olarak bir şerit ve rengi (0: vurgu, 1: camgöbeği, 2: eflatun). */
data class GlitchBar(val top: Float, val height: Float, val shift: Float, val tone: Int)

/** Bozulmanın [step]. karesi (bozulma kesik kesik, kare kare değişir). */
fun glitchFrame(step: Int): GlitchFrame {
    var seed = step * GLITCH_SEED_STEP + GLITCH_SEED
    fun next(): Float {
        seed = (seed * LCG_MULTIPLIER + LCG_INCREMENT) and LCG_MASK
        return (seed ushr LCG_DROP_BITS).toFloat() / LCG_RANGE
    }
    val bars =
        List(GLITCH_BARS) {
            GlitchBar(
                top = next(),
                height = MIN_BAR + next() * BAR_SPAN,
                shift = next() * 2 - 1,
                tone = (next() * TONES).toInt().coerceAtMost(TONES - 1),
            )
        }
    return GlitchFrame(jitter = next() * 2 - 1, bars = bars)
}

private const val SHAKE_CYCLES = 7
private const val GLITCH_BARS = 6
private const val TONES = 3
private const val MIN_BAR = 0.01f
private const val BAR_SPAN = 0.05f
private const val GLITCH_SEED = 7_919L
private const val GLITCH_SEED_STEP = 104_729L

// Basit doğrusal eşlenik üreteç (bkz. ui/design/Formatting.kt); sadece görünüm için.
private const val LCG_MULTIPLIER = 1_664_525L
private const val LCG_INCREMENT = 1_013_904_223L
private const val LCG_MASK = 0xFFFFFFFFL
private const val LCG_DROP_BITS = 8
private const val LCG_RANGE = 16_777_216f
