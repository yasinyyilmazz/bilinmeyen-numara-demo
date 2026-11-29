package com.bilinmeyennumara.app.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Renk token'ları. Uygulama her zaman karanlık temada çalışır (rapor: "Görsel tasarım ve ekranlar").
 * Ekranlarda doğrudan Color(0x...) yazılmaz; her renk buradan gelir.
 *
 * Sahne modunda mesajlar tam ekran illüstrasyonun üstünde süzülür: balonlar yarı saydamdır,
 * okunabilirliği [sceneScrim] ile illüstrasyonu karartan geçiş sağlar.
 */
@Immutable
data class BnColors(
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    /** Karakterin mesaj balonu (yarı saydam). */
    val bubbleIncoming: Color,
    /** Seçim kartının zemini (yarı saydam). */
    val card: Color,
    /** İllüstrasyonun mesajların altında kalan kısmını karartan geçişin koyu ucu. */
    val sceneScrim: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    /** İkincil bilgiler (bölüm ayracı, ipucu, saat), boş dalga çubukları. Okunur: her zeminde en az 4,5:1 (E9). */
    val textMuted: Color,
    /** Yalnız devre dışı öğeler (WCAG'den muaf; yine de en az 3:1). */
    val textDisabled: Color,
    val divider: Color,
    val danger: Color,
)

/**
 * Varsayılan palet. Metin/zemin çiftleri WCAG 2.2 AA'yı karşılar (metin en az 4,5:1; yarı saydam yüzeyler arkalarındaki
 * zeminle birleşik ölçülür). ContrastTest korur (E9 §5).
 */
val DarkColors =
    BnColors(
        background = Color(0xFF0B0B0F),
        surface = Color(0xFF15151B),
        surfaceRaised = Color(0xFF1E1E26),
        bubbleIncoming = Color(0xD91A1A21),
        card = Color(0xCC15151B),
        sceneScrim = Color(0xE60B0B0F),
        textPrimary = Color(0xFFF2F2F5),
        textSecondary = Color(0xFF9A9AA3),
        textMuted = Color(0xFF8A8A94),
        textDisabled = Color(0xFF6E6E78),
        divider = Color(0xFF2A2A33),
        danger = Color(0xFFEC5A5F),
    )

/**
 * Yüksek kontrast paleti (E9 §5.3, Ayarlar'dan): balon ve kartlar opak, sahne düz koyu, ikincil ve soluk metin en az 7:1,
 * ayraçlar belirgin.
 */
val HighContrastColors =
    DarkColors.copy(
        bubbleIncoming = Color(0xFF1A1A21),
        card = Color(0xFF15151B),
        sceneScrim = Color(0xFF0B0B0F),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFCDCDD4),
        textMuted = Color(0xFFAAAAB3),
        textDisabled = Color(0xFF7A7A84),
        divider = Color(0xFF5A5A66),
    )

/**
 * Her hikâyenin vurgu rengi (rapor: Gece 03.12 sokak lambası turuncusu, Kayıp Sinyal soğuk mavi, Ayla 1998 sepya).
 * @param container oyuncunun mesaj balonu ve seçili kart: vurgunun koyu, yarı saydam hâli
 */
@Immutable
data class StoryAccent(val accent: Color, val onAccent: Color, val accentMuted: Color, val container: Color) {
    /** Yüksek kontrast (E9 §5.3): renk kimliği korunur; soluk vurgu belirginleşir, oyuncu balonu opak olur. */
    fun highContrast(): StoryAccent =
        copy(accentMuted = accent.copy(alpha = HIGH_CONTRAST_MUTED_ALPHA), container = container.copy(alpha = 1f))

    private companion object {
        const val HIGH_CONTRAST_MUTED_ALPHA = 0.4f
    }
}

object StoryAccents {
    val Gece0312 =
        StoryAccent(
            accent = Color(0xFFF2A33A),
            onAccent = Color(0xFF1A1206),
            accentMuted = Color(0x33F2A33A),
            container = Color(0xE03A2913),
        )
    val KayipSinyal =
        StoryAccent(
            accent = Color(0xFF5B9BD5),
            onAccent = Color(0xFF07121C),
            accentMuted = Color(0x335B9BD5),
            container = Color(0xE0142536),
        )
    val Ayla1998 =
        StoryAccent(
            accent = Color(0xFFC8A27A),
            onAccent = Color(0xFF1B140D),
            accentMuted = Color(0x33C8A27A),
            container = Color(0xE0322819),
        )

    /** Geliştirme sürümündeki test hikâyesi: oyuncu görmez; yeşilimsi "sinyal" rengi. */
    val Developer =
        StoryAccent(
            accent = Color(0xFF6FCF97),
            onAccent = Color(0xFF07160E),
            accentMuted = Color(0x336FCF97),
            container = Color(0xE0143322),
        )

    /** Hikâyeye bağlı olmayan ekranlarda (mesaj kutusu, mağaza, ayarlar) kullanılan nötr vurgu. */
    val Neutral =
        StoryAccent(
            accent = Color(0xFFF2F2F5),
            onAccent = Color(0xFF0B0B0F),
            accentMuted = Color(0x22F2F2F5),
            container = Color(0xE02A2A33),
        )
}
