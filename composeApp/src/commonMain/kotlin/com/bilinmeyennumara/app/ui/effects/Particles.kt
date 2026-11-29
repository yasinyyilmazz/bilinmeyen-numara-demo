package com.bilinmeyennumara.app.ui.effects

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

/*
 * Yağmur ve toz parçacıkları (E5). Parçacıkların yeri sırasından ve zamandan hesaplanır: parçacık başına nesne ya da durum
 * tutulmaz, her kare sadece çizim yenilenir. "Efektleri azalt" açıkken hiç çizilmez (çağıran karar verir).
 */

/** Bir yağmur çizgisi: başı ve sonu, ekran oranı (0..1). */
data class Streak(val start: Offset, val end: Offset)

/** [index]. yağmur damlasının [timeMillis] anındaki yeri. Damlalar hafif eğik düşer, alttan çıkınca üstten girer. */
fun rainStreak(index: Int, timeMillis: Long): Streak {
    val x0 = fraction(index, RAIN_X_SALT)
    val speed = RAIN_MIN_SPEED + fraction(index, RAIN_SPEED_SALT) * RAIN_SPEED_SPAN
    val y = (fraction(index, RAIN_Y_SALT) + timeMillis * speed / MILLIS_PER_SECOND) % 1f
    val x = (x0 + y * RAIN_SLANT) % 1f
    val length = RAIN_MIN_LENGTH + fraction(index, RAIN_LENGTH_SALT) * RAIN_LENGTH_SPAN
    return Streak(Offset(x, y), Offset(x + length * RAIN_SLANT, y + length))
}

/** Bir toz zerresi: yeri (0..1) ve görünürlüğü (0..1). Yavaşça süzülür, yanıp söner gibi parlar. */
data class Mote(val position: Offset, val alpha: Float)

fun dustMote(index: Int, timeMillis: Long): Mote {
    val t = timeMillis / MILLIS_PER_SECOND
    val x = (fraction(index, DUST_X_SALT) + t * DUST_DRIFT * (fraction(index, DUST_DIR_SALT) - HALF)).mod(1f)
    val y = (fraction(index, DUST_Y_SALT) - t * DUST_RISE * fraction(index, DUST_RISE_SALT)).mod(1f)
    val phase = fraction(index, DUST_PHASE_SALT) * FULL_TURN
    val alpha = (kotlin.math.sin(t * DUST_TWINKLE + phase) + 1f) / 2f
    return Mote(Offset(x, y), alpha)
}

/** Yağmur katmanı (sahnenin ortam sesi yağmursa). */
@Composable
fun RainLayer(modifier: Modifier = Modifier, color: Color = Color.White) {
    val time = rememberFrameTime()
    Canvas(modifier = modifier) {
        val now = time.value
        val stroke = 1.dp.toPx()
        repeat(RAIN_COUNT) { i ->
            val s = rainStreak(i, now)
            drawLine(
                color = color.copy(alpha = RAIN_ALPHA),
                start = Offset(s.start.x * size.width, s.start.y * size.height),
                end = Offset(s.end.x * size.width, s.end.y * size.height),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** Toz katmanı (telefon anındaki odada, lambanın ışığında). */
@Composable
fun DustLayer(modifier: Modifier = Modifier, color: Color = Color.White, brightness: State<Float>? = null) {
    val time = rememberFrameTime()
    Canvas(modifier = modifier) {
        val now = time.value
        val light = brightness?.value ?: 1f
        val radius = 1.2.dp.toPx()
        repeat(DUST_COUNT) { i ->
            val m = dustMote(i, now)
            drawCircle(
                color.copy(alpha = m.alpha * DUST_ALPHA * light),
                radius = radius,
                center = Offset(
                    m.position.x * size.width,
                    m.position.y * size.height,
                ),
            )
        }
    }
}

/** Her karede güncellenen zaman (ms). Değer sadece çizimde okunur: yeniden oluşturma olmaz. Katman ekrandan çıkınca durur. */
@Composable
private fun rememberFrameTime(): State<Long> = produceState(0L) {
    val start = withFrameMillis { it }
    while (true) withFrameMillis { value = it - start }
}

/** [index] ve [salt]'tan 0..1 arası sabit bir sayı (parçacığın kalıcı özellikleri için). */
private fun fraction(index: Int, salt: Int): Float {
    var h = index * HASH_PRIME_A + salt * HASH_PRIME_B
    h = h xor (h ushr HASH_SHIFT_A)
    h *= HASH_PRIME_C
    h = h xor (h ushr HASH_SHIFT_B)
    return (h and HASH_MASK).toFloat() / HASH_MASK
}

private const val MILLIS_PER_SECOND = 1_000f
private const val HALF = 0.5f
private const val FULL_TURN = 6.2832f

private const val RAIN_COUNT = 110
private const val RAIN_ALPHA = 0.22f
private const val RAIN_MIN_SPEED = 0.9f
private const val RAIN_SPEED_SPAN = 0.6f
private const val RAIN_SLANT = 0.12f
private const val RAIN_MIN_LENGTH = 0.025f
private const val RAIN_LENGTH_SPAN = 0.03f
private const val RAIN_X_SALT = 11
private const val RAIN_Y_SALT = 23
private const val RAIN_SPEED_SALT = 37
private const val RAIN_LENGTH_SALT = 41

private const val DUST_COUNT = 45
private const val DUST_ALPHA = 0.5f
private const val DUST_DRIFT = 0.02f
private const val DUST_RISE = 0.012f
private const val DUST_TWINKLE = 0.9f
private const val DUST_X_SALT = 53
private const val DUST_Y_SALT = 59
private const val DUST_DIR_SALT = 61
private const val DUST_RISE_SALT = 67
private const val DUST_PHASE_SALT = 71

private const val HASH_PRIME_A = 73_856_093
private const val HASH_PRIME_B = 19_349_663
private const val HASH_PRIME_C = 83_492_791
private const val HASH_SHIFT_A = 13
private const val HASH_SHIFT_B = 16
private const val HASH_MASK = 0xFFFFFF
