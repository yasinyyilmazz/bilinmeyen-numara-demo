package com.bilinmeyennumara.app.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.ibm_plex_mono_medium
import com.bilinmeyennumara.app.resources.ibm_plex_mono_regular
import com.bilinmeyennumara.app.resources.ibm_plex_mono_semibold
import com.bilinmeyennumara.app.resources.inter_variable
import org.jetbrains.compose.resources.Font

/**
 * Yazı token'ları (E1). Rapor: mesajlar için okunaklı bir sans-serif, başlıklar için karakterli bir yazı tipi;
 * ikisi de Türkçe destekli ve açık lisanslı.
 *
 * - Inter (değişken, SIL OFL 1.1): mesajlar, gövde metni, butonlar.
 * - IBM Plex Mono (SIL OFL 1.1): başlıklar, karakter adları, sayaçlar ve rozetler. Eşit genişlikli rakamlar
 *   geri sayımın titremesini önler; "bilinmeyen numara" havasını taşır.
 *
 * Dosyalar değiştirilmeden kullanılır (OFL); kaynakları ve lisansları lisanslar.csv'de.
 */
@Immutable
data class BnTypography(
    val display: TextStyle,
    val title: TextStyle,
    val body: TextStyle,
    val message: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
    /** Karakter adları ve küçük üst başlıklar (büyük harfle kullanılır). */
    val overline: TextStyle,
    /** Sayaçlar, anahtar sayısı, rozetler. */
    val numeric: TextStyle,
)

/** Yazı tipi aileleri verildiğinde token'lar. Testlerde ve yazı tipleri yüklenmeden önce sistem yazı tipiyle de kullanılır. */
fun bnTypography(heading: FontFamily, body: FontFamily): BnTypography = BnTypography(
    display = TextStyle(
        fontFamily = heading,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.5.sp,
    ),
    title = TextStyle(fontFamily = heading, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp),
    body = TextStyle(fontFamily = body, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    message = TextStyle(fontFamily = body, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 23.sp),
    label = TextStyle(fontFamily = body, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 21.sp),
    caption = TextStyle(fontFamily = body, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    overline = TextStyle(
        fontFamily = heading,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 1.2.sp,
    ),
    numeric = TextStyle(
        fontFamily = heading,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = "tnum",
    ),
)

/** Sistem yazı tipiyle token'lar (önizleme ve testler için varsayılan). */
val DefaultTypography = bnTypography(heading = FontFamily.Monospace, body = FontFamily.Default)

/** Uygulamanın yazı tipleriyle token'lar. Compose Resources yazı tipleri sadece composable içinde yüklenebilir. */
@Composable
fun rememberBnTypography(): BnTypography {
    val inter =
        FontFamily(
            Font(Res.font.inter_variable, FontWeight.Normal),
            Font(Res.font.inter_variable, FontWeight.Medium),
            Font(Res.font.inter_variable, FontWeight.SemiBold),
        )
    val plexMono =
        FontFamily(
            Font(Res.font.ibm_plex_mono_regular, FontWeight.Normal),
            Font(Res.font.ibm_plex_mono_medium, FontWeight.Medium),
            Font(Res.font.ibm_plex_mono_semibold, FontWeight.SemiBold),
        )
    return bnTypography(heading = plexMono, body = inter)
}
