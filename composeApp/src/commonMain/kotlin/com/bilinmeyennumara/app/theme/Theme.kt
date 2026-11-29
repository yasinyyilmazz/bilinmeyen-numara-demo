package com.bilinmeyennumara.app.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Boşluk ve köşe token'ları (8'in katları). */
object BnSpacing {
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 16.dp
    val lg: Dp = 24.dp
    val xl: Dp = 32.dp
    val bubbleRadius: Dp = 18.dp

    /** Balonun konuşana bakan köşesi (kuyruk yerine). */
    val bubbleTailRadius: Dp = 4.dp
    val cardRadius: Dp = 16.dp

    /** Dokunma alanı en az 48 dp (erişilebilirlik); seçim kartları daha büyük. */
    val minTouch: Dp = 48.dp
    val choiceMinHeight: Dp = 56.dp
    val bubbleMaxWidth: Dp = 300.dp
}

val LocalBnColors = staticCompositionLocalOf { DarkColors }
val LocalBnTypography = staticCompositionLocalOf { DefaultTypography }
val LocalStoryAccent = staticCompositionLocalOf { StoryAccents.Neutral }

/** Yüksek kontrast açık mı (E9 §5.3); bileşenler kenar kalınlığı ve zemin gibi renk dışı farkları buradan okur. */
val LocalHighContrast = staticCompositionLocalOf { false }

/**
 * Uygulamanın teması. Material bileşenleri de aynı renklerle çalışsın diye MaterialTheme'e eşlenir.
 * @param highContrast Ayarlar'daki "Yüksek kontrast" (E9): yüksek kontrast paleti ve vurguları
 */
@Composable
fun BnTheme(highContrast: Boolean = false, content: @Composable () -> Unit) {
    val colors = if (highContrast) HighContrastColors else DarkColors
    val typography = rememberBnTypography()
    val materialColors =
        darkColorScheme(
            primary = StoryAccents.Neutral.accent,
            onPrimary = StoryAccents.Neutral.onAccent,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceRaised,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.divider,
            error = colors.danger,
        )
    CompositionLocalProvider(
        LocalBnColors provides colors,
        LocalBnTypography provides typography,
        LocalHighContrast provides highContrast,
        LocalStoryAccent provides if (highContrast) StoryAccents.Neutral.highContrast() else StoryAccents.Neutral,
    ) {
        MaterialTheme(colorScheme = materialColors, content = content)
    }
}

/** Bir hikâyenin ekranlarında o hikâyenin vurgu rengini etkinleştirir (yüksek kontrastta belirginleştirilmiş hâlini). */
@Composable
fun StoryAccentScope(accent: StoryAccent, content: @Composable () -> Unit) {
    val effective = if (LocalHighContrast.current) accent.highContrast() else accent
    CompositionLocalProvider(LocalStoryAccent provides effective, content = content)
}

/** Ekranlardan token'lara kısa erişim: Bn.colors, Bn.typography, Bn.accent */
object Bn {
    val colors: BnColors
        @Composable get() = LocalBnColors.current
    val typography: BnTypography
        @Composable get() = LocalBnTypography.current
    val accent: StoryAccent
        @Composable get() = LocalStoryAccent.current
    val highContrast: Boolean
        @Composable get() = LocalHighContrast.current
}
