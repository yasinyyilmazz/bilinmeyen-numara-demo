package com.bilinmeyennumara.app.ui.design

import androidx.compose.runtime.Composable
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_remaining_hours
import com.bilinmeyennumara.app.resources.a11y_remaining_hours_only
import com.bilinmeyennumara.app.resources.a11y_remaining_less_than_minute
import com.bilinmeyennumara.app.resources.a11y_remaining_minutes
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/*
 * Ekran okuyucunun okuduğu biçimler (E9 §3). Görünen metin değişmez; bunlar yalnız okunuşu belirler.
 */

/** Kalan sürenin okunuşu: dakika hassasiyetinde (sayaç saniyede bir konuşmasın, E9 §3.3). */
sealed interface SpokenDuration {
    data object LessThanMinute : SpokenDuration

    data class Minutes(val minutes: Long) : SpokenDuration

    data class Hours(val hours: Long) : SpokenDuration

    data class HoursMinutes(val hours: Long, val minutes: Long) : SpokenDuration
}

/** 1 dakikanın altı "1 dakikadan az"; sonrası yukarı yuvarlanmış dakika (61 sn → 2 dakika), 60 dakikadan sonra saat ve dakika. */
fun spokenRemaining(remainingMillis: Long): SpokenDuration {
    if (remainingMillis < MILLIS_PER_MINUTE) return SpokenDuration.LessThanMinute
    val minutes = (remainingMillis + MILLIS_PER_MINUTE - 1) / MILLIS_PER_MINUTE
    return when {
        minutes < MINUTES_PER_HOUR -> SpokenDuration.Minutes(minutes)
        minutes % MINUTES_PER_HOUR == 0L -> SpokenDuration.Hours(minutes / MINUTES_PER_HOUR)
        else -> SpokenDuration.HoursMinutes(minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR)
    }
}

@Composable
fun SpokenDuration.text(): String = when (this) {
    SpokenDuration.LessThanMinute -> stringResource(Res.string.a11y_remaining_less_than_minute)
    is SpokenDuration.Minutes -> stringResource(Res.string.a11y_remaining_minutes, minutes)
    is SpokenDuration.Hours -> stringResource(Res.string.a11y_remaining_hours_only, hours)
    is SpokenDuration.HoursMinutes -> stringResource(Res.string.a11y_remaining_hours, hours, minutes)
}

/** Duyurular (suspend) için aynı okunuş. */
suspend fun SpokenDuration.spokenText(): String = when (this) {
    SpokenDuration.LessThanMinute -> getString(Res.string.a11y_remaining_less_than_minute)
    is SpokenDuration.Minutes -> getString(Res.string.a11y_remaining_minutes, minutes)
    is SpokenDuration.Hours -> getString(Res.string.a11y_remaining_hours_only, hours)
    is SpokenDuration.HoursMinutes -> getString(Res.string.a11y_remaining_hours, hours, minutes)
}

/** Maskeli numaranın görünen son haneleri: "+90 5██ ███ ██ 47" → "47"; hane yoksa null. */
fun maskedNumberEnding(masked: String): String? = TRAILING_DIGITS.find(masked.trim())?.groupValues?.get(1)

/** Sesli mesaj süresinin okunuşu, balondaki sayaçla aynı yuvarlama (yukarı): 1,35 sn → 2 saniye. */
fun spokenSeconds(durationMillis: Long): Long = (durationMillis.coerceAtLeast(0) + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND

private val TRAILING_DIGITS = Regex("(\\d+)$")
private const val MILLIS_PER_SECOND = 1_000L
private const val MILLIS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60L
