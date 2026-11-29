package com.bilinmeyennumara.app.ui.effects

import com.bilinmeyennumara.engine.model.EffectKind
import com.bilinmeyennumara.platform.Tilt
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** E5 kabul kriteri: "efektleri azalt" açıkken hiçbir efekt çalışmıyor (titreşim hariç, senaryo formatı). */
class EffectsTest {
    @Test
    fun reducedEffectsAllowOnlyVibration() {
        val reduced = EffectsPolicy(reduce = true)
        assertEquals(listOf(EffectKind.VIBRATION), EffectKind.entries.filter { reduced.allows(it) })
        assertFalse(reduced.particles)
        assertFalse(reduced.parallax)
        assertFalse(reduced.lightFlicker)
        val full = EffectsPolicy(reduce = false)
        assertEquals(EffectKind.entries.toList(), EffectKind.entries.filter { full.allows(it) })
        assertTrue(full.particles && full.parallax && full.lightFlicker)
        // Titreşimin kendi ayarı var (E7).
        assertFalse(EffectsPolicy(reduce = false, vibration = false).allows(EffectKind.VIBRATION))
        assertTrue(EffectsPolicy(reduce = false, vibration = false).allows(EffectKind.SHAKE))
    }

    @Test
    fun shakeSwingsAndSettles() {
        assertEquals(0f, shakeOffset(0f, 10f), absoluteTolerance = 1e-4f)
        assertEquals(0f, shakeOffset(1f, 10f), absoluteTolerance = 1e-4f)
        val samples = (1 until 100).map { shakeOffset(it / 100f, 10f) }
        assertTrue(samples.all { abs(it) <= 10f })
        assertTrue(samples.any { it > 3f } && samples.any { it < -3f }, "iki yöne sallanmalı")
        // Sönümlenir: sonlara doğru salınım küçülür.
        assertTrue(samples.takeLast(10).maxOf { abs(it) } < samples.take(30).maxOf { abs(it) })
    }

    @Test
    fun glitchFramesAreStableAndInsideTheScreen() {
        assertEquals(glitchFrame(4), glitchFrame(4))
        assertNotEquals(glitchFrame(4), glitchFrame(5))
        (0 until 20).map(::glitchFrame).forEach { frame ->
            assertTrue(frame.jitter in -1f..1f)
            frame.bars.forEach { bar ->
                assertTrue(bar.top in 0f..1f && bar.height in 0f..0.1f && bar.shift in -1f..1f && bar.tone in 0..2, bar.toString())
            }
        }
    }

    @Test
    fun rainFallsAndWraps() {
        val a = rainStreak(7, 0)
        val later = rainStreak(7, 100)
        assertEquals(a, rainStreak(7, 0))
        assertTrue(later.start.y > a.start.y || later.start.y < 0.2f, "aşağı iner (ya da alttan çıkıp üstten girer)")
        assertTrue(a.end.y > a.start.y && a.end.x > a.start.x, "hafif eğik")
        (0 until 50).forEach { i ->
            val s = rainStreak(i, 123_456)
            assertTrue(s.start.x in 0f..1f && s.start.y in 0f..1f)
        }
    }

    @Test
    fun dustDriftsAndTwinkles() {
        (0 until 45).forEach { i ->
            val m = dustMote(i, 98_765)
            assertTrue(m.position.x in 0f..1f && m.position.y in 0f..1f && m.alpha in 0f..1f, m.toString())
        }
        assertNotEquals(dustMote(3, 0).position, dustMote(3, 10_000).position)
    }

    @Test
    fun parallaxFollowsTiltAndSettlesBackToCenter() {
        val filter = ParallaxFilter()
        repeat(5) { filter.update(Tilt(0f, 0.6f)) } // telefon elde, sabit
        val tilted = (1..10).map { filter.update(Tilt(0.3f, 0.6f)) }.last()
        assertTrue(tilted.x > 0.3f, "sağa eğilince arka plan kayar: $tilted")
        assertEquals(0f, tilted.y, absoluteTolerance = 0.05f)
        // Aynı açıda tutulmaya devam edince yavaşça ortaya döner.
        val settled = (1..400).map { filter.update(Tilt(0.3f, 0.6f)) }.last()
        assertTrue(abs(settled.x) < 0.05f, "ortaya dönmeli: $settled")
        // Çok sert eğimde kırpılır.
        val extreme = (1..30).map { filter.update(Tilt(-1f, 0.6f)) }.last()
        assertTrue(extreme.x >= -1f && extreme.x < -0.5f, extreme.toString())
    }
}
