package com.bilinmeyennumara.engine.economy

import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.serialization.Serializable

/**
 * Günlük ödül serisi (H3, rapor: 7 günlük takvim, 7. gün büyük ödül, seri bozulursa 1 gün telafi hakkı).
 * @param lastDay son ödülün alındığı yerel gün (ISO, "2026-11-12")
 * @param day o gün alınan ödülün takvimdeki sırası (1–7)
 * @param graceUsed bu turda (1.–7. gün) telafi hakkı kullanıldı mı; yeni tur başlayınca sıfırlanır
 */
@Serializable
data class DailyStreak(val lastDay: String, val day: Int, val graceUsed: Boolean = false)

/**
 * Bugünün günlük ödülü. [day] takvimde bugünün sırası (alındıysa alınan gün); [claimed] bugün alındı mı;
 * [keys] bugünün ödülü; [usesGrace] bugün alınırsa telafi hakkı kullanılacak mı.
 */
data class DailyStatus(val day: Int, val claimed: Boolean, val keys: Int, val usesGrace: Boolean = false) {
    val claimable: Boolean get() = !claimed
}

/**
 * Seri kuralları (saf). Gün, oyuncunun saat dilimindeki yerel tarihtir; gece yarısı geçince yeni gün başlar.
 * Telefonun saati geri alınırsa (son ödül "gelecekte") yeni ödül verilmez: o güne yeniden gelinene kadar alınmış sayılır.
 * Saat ileri alınarak alınan ödül, gerçek gün o tarihe gelene kadar yenisini engeller (J5'te sunucu saati ayrıca bakar).
 */
object DailyRewardRules {
    fun status(streak: DailyStreak?, today: LocalDate, rules: EconomyRules): DailyStatus {
        val last = streak?.lastDate() ?: return fresh(rules)
        val gap = last.daysUntil(today)
        return when {
            gap <= 0 -> DailyStatus(day = streak.day.inCalendar(), claimed = true, keys = rules.keysFor(streak.day.inCalendar()))
            gap == 1 -> next(streak, rules, usesGrace = false)
            gap == 2 && !streak.graceUsed && streak.day.inCalendar() < EconomyRules.DAYS -> next(streak, rules, usesGrace = true)
            else -> fresh(rules)
        }
    }

    /** Bugünün ödülünü alır: yeni seri ve verilen anahtar; bugün alınamıyorsa null. */
    fun claim(streak: DailyStreak?, today: LocalDate, rules: EconomyRules): Pair<DailyStreak, Int>? {
        val status = status(streak, today, rules)
        if (status.claimed) return null
        val graceUsed = status.day != 1 && (status.usesGrace || streak?.graceUsed == true)
        return DailyStreak(lastDay = today.toString(), day = status.day, graceUsed = graceUsed) to status.keys
    }

    private fun next(streak: DailyStreak, rules: EconomyRules, usesGrace: Boolean): DailyStatus {
        val day = streak.day.inCalendar() % EconomyRules.DAYS + 1
        return DailyStatus(day = day, claimed = false, keys = rules.keysFor(day), usesGrace = usesGrace && day != 1)
    }

    private fun fresh(rules: EconomyRules) = DailyStatus(day = 1, claimed = false, keys = rules.keysFor(1))

    private fun EconomyRules.keysFor(day: Int): Int = dailyRewards[day - 1]

    private fun Int.inCalendar(): Int = coerceIn(1, EconomyRules.DAYS)

    /** Elle bozulmuş tarih: seri yokmuş gibi. */
    @Suppress("SwallowedException")
    private fun DailyStreak.lastDate(): LocalDate? = try {
        LocalDate.parse(lastDay)
    } catch (e: IllegalArgumentException) {
        null
    }
}

/** Kulüp haftası (H4: haftada 5 bonus anahtar): pazartesi başlayan haftanın sırası (1970'ten beri). */
fun clubWeekOf(day: LocalDate): Long = (day.toEpochDays().toLong() + MONDAY_OFFSET).floorDiv(DAYS_IN_WEEK)

private const val MONDAY_OFFSET = 3L
private const val DAYS_IN_WEEK = 7L
