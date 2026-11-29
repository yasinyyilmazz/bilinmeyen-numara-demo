package com.bilinmeyennumara.app.store

import com.bilinmeyennumara.app.analytics.GameAnalytics
import com.bilinmeyennumara.app.analytics.GameEvent
import com.bilinmeyennumara.app.game.Today
import com.bilinmeyennumara.data.EconomyChange
import com.bilinmeyennumara.data.EconomyRepository
import com.bilinmeyennumara.data.EconomyState
import com.bilinmeyennumara.data.EconomyUnreadableException
import com.bilinmeyennumara.data.KeyReason
import com.bilinmeyennumara.data.KeyWallet
import com.bilinmeyennumara.data.credit
import com.bilinmeyennumara.data.unchanged
import com.bilinmeyennumara.engine.economy.DailyRewardRules
import com.bilinmeyennumara.engine.economy.EconomyRules
import com.bilinmeyennumara.engine.economy.clubWeekOf
import com.bilinmeyennumara.platform.StoreBilling
import com.bilinmeyennumara.platform.StorePurchase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlin.time.Clock

/**
 * Uygulama açıkken cüzdanı mağaza ve kurallarla güncel tutar (H1, H4, F5):
 * - İlk açılışta kurulum hediyesi (rapor: 5 anahtar) ve kurulum anı (başlangıç paketinin 48 saati buradan sayılır).
 * - Mağazadaki her anahtar satın alması, işlem kimliğiyle bir kez cüzdana yazılır (satın alma sırasında uygulama kapansa da
 *   bir sonraki açılışta yazılır).
 * - Kulüp üyesine her hafta (pazartesi başlar) 5 bonus anahtar; üyelik bitince verilmez.
 * Ekonomi kaydı okunamıyorsa hiçbir şey yazılmaz; dosyaya dokunulmaz.
 */
class EconomyCoordinator(
    private val economy: EconomyRepository,
    private val billing: StoreBilling,
    private val rules: EconomyRules,
    private val clock: Clock,
    private val today: Today,
    private val analytics: GameAnalytics = GameAnalytics.None,
) {
    suspend fun run() {
        welcome()
        // Açılıştaki bakiye (F6: keys_balance); kayıt okunamıyorsa ölçülmez.
        economy.state.map { it.keys }.catch { }.firstOrNull()?.let { analytics.log(GameEvent.KeysBalance(it)) }
        combine(billing.purchases, billing.clubActive) { bought, club -> bought to club }.collect { (bought, club) ->
            credit(bought)
            if (club) clubBonus()
        }
    }

    suspend fun welcome() = change { state ->
        if (state.installedAtMillis != null) {
            state.unchanged(Unit)
        } else {
            val now = clock.now().toEpochMilliseconds()
            val gift = state.copy(installedAtMillis = now).credit(INSTALL_ID, rules.installGiftKeys, KeyReason.INSTALL_GIFT, now)
            EconomyChange(gift.state, Unit)
        }
    }

    suspend fun credit(bought: List<StorePurchase>) {
        bought.forEach { purchase ->
            val keys = StoreCatalog.keysOf(purchase.productId) ?: return@forEach
            change { it.credit("satin:${purchase.transactionId}", keys, KeyReason.PURCHASE, purchase.atMillis) }
        }
    }

    suspend fun clubBonus() {
        val week = clubWeekOf(today.date())
        change { state ->
            if (state.clubBonusWeek == week) {
                state.unchanged(false)
            } else {
                val now = clock.now().toEpochMilliseconds()
                val bonus = state.copy(clubBonusWeek = week).credit("kulup:$week", rules.clubWeeklyKeys, KeyReason.CLUB_BONUS, now)
                EconomyChange(bonus.state, true)
            }
        }
    }

    @Suppress("SwallowedException")
    private suspend fun <T> change(block: (EconomyState) -> EconomyChange<T>) {
        try {
            economy.transact(block)
        } catch (e: EconomyUnreadableException) {
            // Kayıt okunamıyor: hiçbir şey yazılmaz (E8 §6.2).
        }
    }

    private companion object {
        const val INSTALL_ID = "kurulum"
    }
}

/** Anahtar bakiyesi ekonomi kaydından (H1); kayıt okunamıyorsa 0 gösterilir. */
class EconomyKeyWallet(economy: EconomyRepository) : KeyWallet {
    override val balance: Flow<Int> = economy.state.map { it.keys }.catch { emit(0) }
}

/** Günlük ödül ve seri (H3): kurallar motorda (DailyRewardRules), ödül cüzdana işlem olarak yazılır. */
class EconomyDailyRewards(
    private val economy: EconomyRepository,
    private val rules: EconomyRules,
    private val clock: Clock,
    private val today: Today,
) : DailyRewards {
    override val calendar: Flow<DailyCalendar> =
        economy.state
            .map { state ->
                val status = DailyRewardRules.status(state.daily, today.date(), rules)
                DailyCalendar(today = status.day, claimedToday = status.claimed, claimable = status.claimable)
            }.catch { emit(DailyCalendar(today = 1, claimedToday = false, claimable = false)) }

    @Suppress("SwallowedException")
    override suspend fun claim() {
        val day = today.date()
        val now = clock.now().toEpochMilliseconds()
        try {
            economy.transact { state ->
                val claimed = DailyRewardRules.claim(state.daily, day, rules) ?: return@transact state.unchanged(Unit)
                val (streak, keys) = claimed
                val next = state.copy(daily = streak).credit("gunluk:$day", keys, KeyReason.DAILY_REWARD, now)
                EconomyChange(next.state, Unit)
            }
        } catch (e: EconomyUnreadableException) {
            // Kayıt okunamıyor: ödül yazılmaz.
        }
    }
}

/** Başlangıç paketi (H5) satışta mı: kurulumdan sonraki 48 saat içinde ve daha önce alınmadıysa. */
fun starterOfferActive(installedAtMillis: Long?, nowMillis: Long, purchased: Set<String>, rules: EconomyRules): Boolean {
    if (installedAtMillis == null || StoreCatalog.starterPack.productId in purchased) return false
    return nowMillis in installedAtMillis until installedAtMillis + rules.starterPackWindow.inWholeMilliseconds
}
