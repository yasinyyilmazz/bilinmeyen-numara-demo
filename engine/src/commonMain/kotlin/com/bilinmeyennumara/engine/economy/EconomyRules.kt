package com.bilinmeyennumara.engine.economy

import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/**
 * Oyun ekonomisinin sayıları (rapor: "Gelir modeli ve oyun ekonomisi"). Varsayılanlar rapordaki değerlerdir; yayından sonra
 * Remote Config ile güncellenebilsin diye tek yerde ve veri olarak durur (G). Bakiye ve harcama cüzdanda (H1), atlama akışı
 * H2'de, günlük ödül H3'te bu kurallarla çalışır.
 *
 * @param dailyRewards 7 günlük takvimin anahtarları (1.–6. gün 1–2, 7. gün büyük ödül)
 * @param installGiftKeys ilk kurulum hediyesi; [seasonKeys] bir sezonu bitirmek; [hiddenEndingKeys] gizli son bulmak
 * @param replayKeys bitmiş bölümü yeniden oynamak
 * @param clubWeeklyKeys Kulüp: haftada bonus anahtar; [earlyAccess] Kulüp: yeni bölümlere erken erişim
 * @param starterPackWindow başlangıç paketinin kurulumdan sonra satışta kaldığı süre
 */
data class EconomyRules(
    val shortWait: Duration = 30.minutes,
    val mediumWait: Duration = 2.hours,
    val shortSkipKeys: Int = 1,
    val mediumSkipKeys: Int = 2,
    val longSkipKeys: Int = 3,
    val adShortening: Duration = 30.minutes,
    val adsPerDay: Int = 10,
    val freeSkips: Int = 3,
    val dailyRewards: List<Int> = DEFAULT_DAILY_REWARDS,
    val installGiftKeys: Int = 5,
    val seasonKeys: Int = 3,
    val hiddenEndingKeys: Int = 2,
    val replayKeys: Int = 1,
    val clubWeeklyKeys: Int = 5,
    val earlyAccess: Duration = 3.days,
    val starterPackWindow: Duration = 48.hours,
) {
    init {
        require(dailyRewards.size == DAYS) { "Günlük ödül takvimi $DAYS gün olmalı" }
    }

    /** Kalan süresi [remainingMillis] olan beklemeyi anahtarla atlamanın bedeli: 30 dakikadan kısa 1, 2 saate kadar 2, üstü 3. */
    fun skipKeys(remainingMillis: Long): Int = when {
        remainingMillis < shortWait.inWholeMilliseconds -> shortSkipKeys
        remainingMillis <= mediumWait.inWholeMilliseconds -> mediumSkipKeys
        else -> longSkipKeys
    }

    /** Bir reklam beklemeyi bu kadar kısaltır; kalan süre bundan azsa bekleme biter. */
    fun remainingAfterAd(remainingMillis: Long): Long = (remainingMillis - adShortening.inWholeMilliseconds).coerceAtLeast(0)

    companion object {
        const val DAYS = 7

        /** Rapor: 1.–6. gün 1–2 anahtar, 7. gün 5. */
        val DEFAULT_DAILY_REWARDS: List<Int> = listOf(1, 1, 2, 1, 2, 2, 5)
    }
}
