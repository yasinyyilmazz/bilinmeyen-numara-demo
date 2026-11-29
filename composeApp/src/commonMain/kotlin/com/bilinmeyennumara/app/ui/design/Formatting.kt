package com.bilinmeyennumara.app.ui.design

/*
 * Bileşenlerin ekrandan bağımsız, test edilebilir yardımcıları.
 */

private const val MILLIS_PER_SECOND = 1_000L
private const val SECONDS_PER_MINUTE = 60L
private const val SECONDS_PER_HOUR = 3_600L
private const val MAX_BADGE = 99

/**
 * Geri sayım metni: `0:42`, `47:12`, `1:05:09`. Saniye yukarı yuvarlanır; bekleme bitmeden `0:00` görünmez.
 */
fun formatCountdown(remainingMillis: Long): String {
    val totalSeconds = (remainingMillis.coerceAtLeast(0) + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND
    val hours = totalSeconds / SECONDS_PER_HOUR
    val minutes = totalSeconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    val seconds = totalSeconds % SECONDS_PER_MINUTE
    return if (hours > 0) "$hours:${minutes.twoDigits()}:${seconds.twoDigits()}" else "$minutes:${seconds.twoDigits()}"
}

private fun Long.twoDigits(): String = toString().padStart(2, '0')

/** Rozet metni: 1–99 olduğu gibi, fazlası `99+`. */
fun badgeText(count: Int): String = if (count > MAX_BADGE) "$MAX_BADGE+" else count.toString()

/**
 * Türkçe büyük harf: `i` → `İ`, `ı` → `I` (Kotlin'in `uppercase()`'i dilden bağımsızdır ve "selin"i "SELIN" yapar).
 * Karakter adları ve üst başlıklar için.
 */
fun String.turkishUppercase(): String = buildString(length) {
    this@turkishUppercase.forEach { c ->
        when (c) {
            'i' -> append('İ')
            'ı' -> append('I')
            else -> append(c.uppercase())
        }
    }
}

/**
 * Sesli mesajın dalga çubuklarının yükseklikleri (0,25–1). Gerçek ses analizi yerine metinden türetilir:
 * aynı mesaj her açılışta aynı görünür, farklı mesajlar farklı görünür.
 */
fun waveformHeights(seed: String, bars: Int): List<Float> {
    var state = seed.hashCode().toLong() and LCG_MASK
    return List(bars) {
        state = (state * LCG_MULTIPLIER + LCG_INCREMENT) and LCG_MASK
        MIN_BAR + (1f - MIN_BAR) * (state ushr LCG_DROP_BITS).toFloat() / LCG_RANGE
    }
}

private const val MIN_BAR = 0.25f

// Basit doğrusal eşlenik üreteç (Numerical Recipes sabitleri); kriptografik değil, sadece görünüm için.
private const val LCG_MULTIPLIER = 1_664_525L
private const val LCG_INCREMENT = 1_013_904_223L
private const val LCG_MASK = 0xFFFFFFFFL

// 32 bitlik durumun üst 24 biti kullanılır (alt bitler bu üreteçte zayıftır).
private const val LCG_DROP_BITS = 8
private const val LCG_RANGE = 16_777_216f
