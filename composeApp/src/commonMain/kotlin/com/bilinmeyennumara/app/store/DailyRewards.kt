package com.bilinmeyennumara.app.store

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Günlük ödül takviminin bugünkü hâli. [today] serideki gün (1–7); [claimedToday] bugünün ödülü alındı mı;
 * [claimable] ödül şu an alınabilir mi (seri ve telafi hakkı H3'te).
 */
data class DailyCalendar(val today: Int, val claimedToday: Boolean, val claimable: Boolean) {
    init {
        require(today in 1..DAYS) { "Gün 1–$DAYS arasında olmalı: $today" }
    }

    fun status(day: Int): DayStatus = when {
        day < today || (day == today && claimedToday) -> DayStatus.CLAIMED
        day == today -> DayStatus.TODAY
        else -> DayStatus.UPCOMING
    }

    private companion object {
        const val DAYS = 7
    }
}

enum class DayStatus { CLAIMED, TODAY, UPCOMING }

/** Günlük ödül ve seri (H3). Ödül anahtarları EconomyRules.dailyRewards'tan, cüzdana H1 ile yazılır. */
interface DailyRewards {
    val calendar: Flow<DailyCalendar>

    suspend fun claim()
}

/** Seri (H3) gelene kadar: takvimin ilk günü, ödül alınamaz. */
object UnavailableDailyRewards : DailyRewards {
    override val calendar: Flow<DailyCalendar> = flowOf(DailyCalendar(today = 1, claimedToday = false, claimable = false))

    override suspend fun claim() = Unit
}
