package com.bilinmeyennumara.app.review

import com.bilinmeyennumara.data.SettingsRepository
import com.bilinmeyennumara.platform.StoreReview
import kotlinx.coroutines.flow.first
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

/**
 * Değerlendirme penceresi ne zaman istenir (F7, saf): yalnız olumlu anda (sezon finalinin son kartı); son 10 dakikada
 * bekleme kartı ya da mağaza görüldüyse istenmez; 90 günde en fazla bir kez.
 */
fun shouldAskForReview(
    nowMillis: Long,
    requestedAtMillis: Long?,
    lastNegativeMillis: Long?,
    calmAfter: Duration = 10.minutes,
    interval: Duration = 90.days,
): Boolean {
    val calm = lastNegativeMillis == null || nowMillis - lastNegativeMillis >= calmAfter.inWholeMilliseconds
    val due = requestedAtMillis == null || nowMillis - requestedAtMillis >= interval.inWholeMilliseconds
    return calm && due
}

/**
 * Değerlendirme penceresi (F7). Olumsuz an (bekleme kartı, mağaza) yalnız bellekte tutulur: uygulama yeniden açılınca
 * 10 dakika zaten geçmiş sayılır. İsteme anı ayarlara yazılır (90 gün sınırı kalıcı).
 */
class ReviewPolicy(private val settings: SettingsRepository, private val clock: Clock, private val review: StoreReview) {
    private var lastNegativeMillis: Long? = null

    /** Bekleme kartı ya da mağaza göründü. */
    fun negativeMoment() {
        lastNegativeMillis = now()
    }

    /** Sezon finalinin son kartı gösterildi: koşullar uygunsa pencereyi ister. İstendiyse true. */
    suspend fun seasonFinaleShown(): Boolean {
        val now = now()
        if (!shouldAskForReview(now, settings.settings.first().reviewRequestedAt, lastNegativeMillis)) return false
        settings.update { it.copy(reviewRequestedAt = now) }
        return review.request()
    }

    private fun now(): Long = clock.now().toEpochMilliseconds()
}
