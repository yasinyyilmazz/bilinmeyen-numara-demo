package com.bilinmeyennumara.app.ui.effects

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bilinmeyennumara.platform.Tilt
import kotlinx.coroutines.flow.Flow
import org.koin.compose.koinInject

/** Telefonun eğim kaynağı (platform köprüsü: platform/ `tilt()`); testte ve önizlemede sahtesi verilebilir. */
fun interface TiltSource {
    fun tilt(): Flow<Tilt>
}

/** Arka planın kayma yönü ve miktarı (−1..1). */
data class ParallaxOffset(val x: Float, val y: Float) {
    companion object {
        val Zero = ParallaxOffset(0f, 0f)
    }
}

/**
 * Eğimi arka plan kaymasına çevirir (E5, parallax). Oyuncunun telefonu tutuş açısı yavaşça izlenir (taban), arka plan bu
 * tabana göre kayar: telefon eğildikçe kayar, aynı açıda tutulunca yavaşça ortaya döner. Titreme süzülür, ±1'de kırpılır.
 */
class ParallaxFilter(
    private val baselineRate: Float = BASELINE_RATE,
    private val smoothing: Float = SMOOTHING,
    private val fullTilt: Float = FULL_TILT,
) {
    private var base: Tilt? = null
    private var current = ParallaxOffset.Zero

    fun update(tilt: Tilt): ParallaxOffset {
        val previous = base ?: tilt
        val nextBase = Tilt(previous.x + (tilt.x - previous.x) * baselineRate, previous.y + (tilt.y - previous.y) * baselineRate)
        base = nextBase
        val targetX = ((tilt.x - nextBase.x) / fullTilt).coerceIn(-1f, 1f)
        val targetY = ((tilt.y - nextBase.y) / fullTilt).coerceIn(-1f, 1f)
        current = ParallaxOffset(current.x + (targetX - current.x) * smoothing, current.y + (targetY - current.y) * smoothing)
        return current
    }

    private companion object {
        const val BASELINE_RATE = 0.02f
        const val SMOOTHING = 0.2f

        /** Bu kadar eğim (yerçekimi oranı) tam kayma verir. */
        const val FULL_TILT = 0.35f
    }
}

/** Eğime göre arka plan kayması. [enabled] false ise (efektleri azalt) sensör hiç açılmaz, kayma sıfırdır. */
@Composable
fun rememberParallax(enabled: Boolean): State<ParallaxOffset> {
    val source = koinInject<TiltSource>()
    val state = remember { mutableStateOf(ParallaxOffset.Zero) }
    LaunchedEffect(enabled, source) {
        state.value = ParallaxOffset.Zero
        if (enabled) {
            val filter = ParallaxFilter()
            source.tilt().collect { state.value = filter.update(it) }
        }
    }
    return state
}

/**
 * Arka plan katmanını eğime göre kaydırır. Kenarlar görünmesin diye katman biraz büyütülür. Değer sadece çizim katmanında
 * okunur: sensör her değer verdiğinde ekran yeniden oluşturulmaz.
 */
fun Modifier.parallax(offset: State<ParallaxOffset>, shift: Dp = PARALLAX_SHIFT): Modifier = graphicsLayer {
    val px = shift.toPx()
    scaleX = PARALLAX_SCALE
    scaleY = PARALLAX_SCALE
    translationX = -offset.value.x * px
    translationY = -offset.value.y * px
}

private val PARALLAX_SHIFT = 12.dp
private const val PARALLAX_SCALE = 1.06f
