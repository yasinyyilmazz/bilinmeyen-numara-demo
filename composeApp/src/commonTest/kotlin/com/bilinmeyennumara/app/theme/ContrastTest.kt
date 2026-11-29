package com.bilinmeyennumara.app.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Renk kontrastı (E9 §5): WCAG 2.2 oranı. Yarı saydam yüzeyler (kart, balon, oyuncu balonu) arkalarındaki zeminle
 * birleştirilerek ölçülür. Yeni bir renk eşiği bozarsa `check` kırılır.
 */
class ContrastTest {
    private fun channel(c: Float): Double = if (c <= 0.03928f) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

    private fun luminance(c: Color): Double = 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)

    /** [top] rengi [bottom] zeminin üstünde (alfa birleştirme). */
    private fun over(top: Color, bottom: Color): Color = Color(
        red = top.red * top.alpha + bottom.red * (1 - top.alpha),
        green = top.green * top.alpha + bottom.green * (1 - top.alpha),
        blue = top.blue * top.alpha + bottom.blue * (1 - top.alpha),
    )

    private fun ratio(fg: Color, bg: Color): Double {
        val (a, b) = listOf(luminance(fg), luminance(bg)).sortedDescending()
        return (a + 0.05) / (b + 0.05)
    }

    /** Metnin üstünde durabileceği bütün zeminler. */
    private fun surfaces(p: BnColors): Map<String, Color> = mapOf(
        "background" to p.background,
        "surface" to p.surface,
        "surfaceRaised" to p.surfaceRaised,
        "card" to over(p.card, p.background),
        "bubbleIncoming" to over(p.bubbleIncoming, p.background),
    )

    private fun assertAtLeast(minimum: Double, texts: Map<String, Color>, palette: BnColors, paletteName: String) {
        val failures =
            texts.flatMap { (textName, text) ->
                surfaces(palette).mapNotNull { (surfaceName, surface) ->
                    val r = ratio(text, surface)
                    "$paletteName $textName / $surfaceName = ${(r * 100).toInt() / 100.0}".takeIf { r < minimum }
                }
            }
        assertTrue(failures.isEmpty(), "En az $minimum:1 olmalı: $failures")
    }

    @Test
    fun defaultPaletteMeetsAa() {
        val p = DarkColors
        val texts =
            mapOf(
                "textPrimary" to p.textPrimary,
                "textSecondary" to p.textSecondary,
                "textMuted" to p.textMuted,
                "danger" to p.danger,
            )
        assertAtLeast(AA, texts, p, "varsayılan")
    }

    @Test
    fun disabledTextIsAtLeast3() {
        assertAtLeast(UI, mapOf("textDisabled" to DarkColors.textDisabled), DarkColors, "varsayılan")
        assertAtLeast(UI, mapOf("textDisabled" to HighContrastColors.textDisabled), HighContrastColors, "yüksek kontrast")
    }

    @Test
    fun highContrastPaletteMeetsAaa() {
        val p = HighContrastColors
        val texts = mapOf("textPrimary" to p.textPrimary, "textSecondary" to p.textSecondary, "textMuted" to p.textMuted)
        assertAtLeast(AAA, texts, p, "yüksek kontrast")
        assertAtLeast(AA, mapOf("danger" to p.danger), p, "yüksek kontrast")
    }

    @Test
    fun storyAccentsReadOnCards() {
        val accents =
            mapOf(
                "Gece0312" to StoryAccents.Gece0312,
                "KayipSinyal" to StoryAccents.KayipSinyal,
                "Ayla1998" to StoryAccents.Ayla1998,
                "Developer" to StoryAccents.Developer,
                "Neutral" to StoryAccents.Neutral,
            )
        val palettes = listOf(Triple("varsayılan", DarkColors, false), Triple("yüksek kontrast", HighContrastColors, true))
        for ((paletteName, palette, highContrast) in palettes) {
            accents.forEach { (name, base) ->
                val accent = if (highContrast) base.highContrast() else base
                assertAtLeast(AA, mapOf("$name accent" to accent.accent), palette, paletteName)
                val onAccent = ratio(accent.onAccent, accent.accent)
                assertTrue(onAccent >= AA, "$paletteName $name onAccent/accent = $onAccent")
                val playerBubble = over(accent.container, palette.background)
                val playerText = ratio(palette.textPrimary, playerBubble)
                assertTrue(playerText >= AA, "$paletteName $name oyuncu balonu = $playerText")
            }
        }
    }

    private companion object {
        /** Normal metin (WCAG 2.2 AA). */
        const val AA = 4.5

        /** Yüksek kontrast hedefi (AAA). */
        const val AAA = 7.0

        /** Devre dışı metin ve arayüz sınırları. */
        const val UI = 3.0
    }
}
