package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.economy.EconomyRules
import kotlin.math.max
import kotlin.math.min

/**
 * Ekonomi denge simülasyonu (H6, rapor: "Denge hedefi"). Hiç para harcamayan oyuncu bir bölümü yaklaşık 1 günde, anahtar
 * ya da reklam kullanan oyuncu 15 dakikada bitirebilmeli. Saf: dakika ölçeğinde olay simülasyonu, rastgelelik yok.
 *
 * Oyuncu modeli: 09.00–23.00 arası uyanık (rapordaki sessiz saatler 23.00–09.00); bekleme bitince bildirim gelir ve oyuncu
 * [reactionMinutes] içinde döner; gece biten bekleme sabah 09.00'da görülür. Her açılışta günlük ödülünü alır.
 */
class BalanceSimulator(
    private val rules: EconomyRules = EconomyRules(),
    private val readingMinutes: Int = 3,
    private val reactionMinutes: Int = 20,
    private val adMinutes: Double = 0.6,
) {
    /** Oyuncu tipleri. */
    enum class Strategy(val label: String) {
        PATIENT("Sabırlı (hiç harcamaz)"),
        ADS("Reklam izler (günde 10)"),
        EARNED_KEYS("Kazandığı anahtarı harcar"),
        PAYING("Satın alır (anahtar ya da Kulüp)"),
    }

    /** Bir bölümün bekleme profili (dakika). */
    data class Profile(val name: String, val waits: List<Int>)

    data class Result(val profile: Profile, val strategy: Strategy, val startHour: Int, val minutes: Int, val keysLeft: Int)

    /**
     * [profile] bölümünü [startHour]'da başlatır (gün 0, dakika cinsinden saat). [keys] başlangıç bakiyesi;
     * [freeSkips] kalan ücretsiz atlama hakkı. Bölümün bitişine kadar geçen dakika.
     */
    fun run(profile: Profile, strategy: Strategy, startHour: Int, keys: Int, freeSkips: Int): Result {
        val state = Player(time = startHour * MINUTES_PER_HOUR, keys = keys, freeSkips = freeSkips)
        state.claimDaily()
        profile.waits.forEach { wait ->
            state.time += readingMinutes
            val remaining = state.reduce(wait, strategy)
            if (remaining > 0) state.returnAfter(remaining)
        }
        state.time += readingMinutes
        return Result(profile, strategy, startHour, state.time - startHour * MINUTES_PER_HOUR, state.keys)
    }

    private inner class Player(var time: Int, var keys: Int, var freeSkips: Int) {
        private var claimedDay = -1
        private var adsDay = -1
        private var adsToday = 0
        private var streakDay = 0

        fun claimDaily() {
            val day = time / MINUTES_PER_DAY
            if (day == claimedDay) return
            streakDay = streakDay % EconomyRules.DAYS + 1
            keys += rules.dailyRewards[streakDay - 1]
            claimedDay = day
        }

        /** Oyuncu beklemenin başında: kalan bekleme (dakika). */
        fun reduce(wait: Int, strategy: Strategy): Int {
            if (freeSkips > 0) {
                freeSkips--
                return 0
            }
            return when (strategy) {
                Strategy.PATIENT -> wait
                Strategy.ADS -> watchAds(wait)
                Strategy.EARNED_KEYS -> spendKeys(wait)
                Strategy.PAYING -> 0
            }
        }

        private fun watchAds(wait: Int): Int {
            val day = time / MINUTES_PER_DAY
            if (day != adsDay) {
                adsDay = day
                adsToday = 0
            }
            var remaining = wait.toDouble()
            while (remaining > 0 && adsToday < rules.adsPerDay) {
                adsToday++
                time += adMinutes.toInt().coerceAtLeast(1)
                remaining = max(0.0, remaining - rules.adShortening.inWholeMinutes)
            }
            return remaining.toInt()
        }

        /** Kazandığı anahtarı yalnız uzun beklemede (2 saat ve üstü) harcar: en çok zamanı orada kazanır. */
        private fun spendKeys(wait: Int): Int {
            val cost = rules.skipKeys(wait.toLong() * MILLIS_PER_MINUTE)
            val long = wait >= rules.mediumWait.inWholeMinutes
            return if (long && keys >= cost) {
                keys -= cost
                0
            } else {
                wait
            }
        }

        /** Bekleme biter; oyuncu uyanıksa bildirimle döner, gece bittiyse sabah 09.00'da. */
        fun returnAfter(remaining: Int) {
            val end = time + remaining
            val minuteOfDay = end % MINUTES_PER_DAY
            time =
                if (minuteOfDay in AWAKE_FROM until AWAKE_UNTIL) {
                    end + reactionMinutes
                } else {
                    val dayStart = end - minuteOfDay
                    val morning = if (minuteOfDay >= AWAKE_UNTIL) dayStart + MINUTES_PER_DAY + AWAKE_FROM else dayStart + AWAKE_FROM
                    morning + min(reactionMinutes, QUICK_MORNING)
                }
            claimDaily()
        }
    }

    companion object {
        const val MINUTES_PER_HOUR = 60
        const val MINUTES_PER_DAY = 24 * 60
        private const val MILLIS_PER_MINUTE = 60_000L
        private const val AWAKE_FROM = 9 * 60
        private const val AWAKE_UNTIL = 23 * 60
        private const val QUICK_MORNING = 10

        /** Rapor: bölüm içi bekleme 5 dakika–4 saat. Üç tipik dağılım. */
        val PROFILES: List<Profile> =
            listOf(
                Profile("Hafif (3 bekleme, toplam 1 sa 40 dk)", listOf(10, 30, 60)),
                Profile("Tipik (4 bekleme, toplam 6 sa)", listOf(15, 45, 120, 180)),
                Profile("Ağır (5 bekleme, toplam 10 sa 30 dk)", listOf(30, 60, 120, 180, 240)),
            )

        /** Akşam 19.00 ve sabah 09.00 başlangıçları. */
        val START_HOURS: List<Int> = listOf(19, 9)
    }
}

/** Simülasyonun Markdown raporu (docs/denge.md). */
fun balanceReport(simulator: BalanceSimulator = BalanceSimulator(), rules: EconomyRules = EconomyRules()): String = buildString {
    appendLine("# Denge simülasyonu (H6)")
    appendLine()
    appendLine("Bu dosya `./gradlew :tools:storyc:denge` ile üretilir; elle düzenlenmez. Model: `tools/storyc/.../BalanceSimulator.kt`.")
    appendLine()
    appendLine("**Hedef (rapor):** hiç para harcamayan oyuncu bir bölümü yaklaşık 1 günde, anahtar ya da reklam kullanan oyuncu")
    appendLine("15 dakikada bitirebilmeli.")
    appendLine()
    appendLine("**Varsayımlar:** bekleme aralarındaki her bölümü okumak 3 dakika; bildirim gelince oyuncu 20 dakika içinde döner;")
    appendLine("23.00–09.00 arası uyur (gece biten bekleme sabah görülür); her açılışta günlük ödülünü alır; ücretsiz ilk 3 atlama")
    appendLine("bitmiş (kuruluştan sonraki bölümler). Ekonomi sayıları: reklam ${rules.adShortening.inWholeMinutes} dk kısaltır,")
    appendLine("günde ${rules.adsPerDay}; atlama 1/2/3 anahtar; günlük ödül ${rules.dailyRewards}.")
    appendLine()
    appendTable(simulator, rules)
    appendSummary(simulator)
    appendFirstEpisode(simulator, rules)
}

private fun StringBuilder.appendTable(simulator: BalanceSimulator, rules: EconomyRules) {
    appendLine("| Bölüm | Başlangıç | Oyuncu | Süre | Kalan anahtar |")
    appendLine("| --- | --- | --- | --- | --- |")
    BalanceSimulator.PROFILES.forEach { profile ->
        BalanceSimulator.START_HOURS.forEach { hour ->
            BalanceSimulator.Strategy.entries.forEach { strategy ->
                val result = simulator.run(profile, strategy, hour, keys = rules.installGiftKeys, freeSkips = 0)
                val start = hour.toString().padStart(2, '0')
                appendLine("| ${profile.name} | $start.00 | ${strategy.label} | ${duration(result.minutes)} | ${result.keysLeft} |")
            }
        }
    }
    appendLine()
}

private fun StringBuilder.appendSummary(simulator: BalanceSimulator) {
    val patientWorst =
        BalanceSimulator.PROFILES
            .flatMap { p -> BalanceSimulator.START_HOURS.map { simulator.run(p, BalanceSimulator.Strategy.PATIENT, it, GIFT, 0) } }
            .maxOf { it.minutes }
    val typical = BalanceSimulator.PROFILES[TYPICAL]
    val payingTypical = simulator.run(typical, BalanceSimulator.Strategy.PAYING, EVENING, 0, 0).minutes
    val verdict = if (patientWorst <= DAY_TARGET_MINUTES) "tutuyor." else "tutmuyor; bekleme süreleri kısaltılmalı."
    appendLine("## Sonuç")
    appendLine()
    appendLine("- Para harcamayan oyuncu en ağır bölümü en geç ${duration(patientWorst)} içinde bitiriyor: hedef (yaklaşık 1 gün) $verdict")
    appendLine("- Ödeyen oyuncu tipik bölümü ${duration(payingTypical)} içinde bitiriyor (hedef 15 dk; süre okuma süresidir).")
    appendLine("- Reklam ve kazanılan anahtar tipik bölümü 2 saatin altına indiriyor; ağır bölümde gece uykusu belirleyici.")
    appendLine("- Sayılar Remote Config ile (G5) yayından sonra değiştirilebilir; değişince bu rapor yeniden üretilir.")
    appendLine()
}

private fun StringBuilder.appendFirstEpisode(simulator: BalanceSimulator, rules: EconomyRules) {
    appendLine("## İlk bölüm (ücretsiz 3 atlama ve kurulum hediyesiyle)")
    appendLine()
    appendLine("| Bölüm | Oyuncu | Süre |")
    appendLine("| --- | --- | --- |")
    val typical = BalanceSimulator.PROFILES[TYPICAL]
    BalanceSimulator.Strategy.entries.forEach { strategy ->
        val result = simulator.run(typical, strategy, EVENING, keys = rules.installGiftKeys, freeSkips = rules.freeSkips)
        appendLine("| ${typical.name} | ${strategy.label} | ${duration(result.minutes)} |")
    }
}

private const val GIFT = 5
private const val TYPICAL = 1
private const val EVENING = 19
private const val DAY_TARGET_MINUTES = 26 * 60

private fun duration(minutes: Int): String {
    val hours = minutes / BalanceSimulator.MINUTES_PER_HOUR
    val rest = minutes % BalanceSimulator.MINUTES_PER_HOUR
    return if (hours == 0) "$rest dk" else "$hours sa $rest dk"
}
