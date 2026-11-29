package com.bilinmeyennumara.app.store

import com.bilinmeyennumara.app.game.GameEconomy
import com.bilinmeyennumara.app.game.Today
import com.bilinmeyennumara.app.ui.screens.StoreNote
import com.bilinmeyennumara.data.EconomyChange
import com.bilinmeyennumara.data.EconomyRepository
import com.bilinmeyennumara.data.EconomyState
import com.bilinmeyennumara.data.KeyReason
import com.bilinmeyennumara.engine.economy.EconomyRules
import com.bilinmeyennumara.engine.model.EndingInfo
import com.bilinmeyennumara.platform.NoBilling
import com.bilinmeyennumara.platform.PurchaseOutcome
import com.bilinmeyennumara.platform.StorePurchase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

/** H1, H3, H4, H5, F5: cüzdana giren her şey bir kez ve doğru sebeple. */
class EconomyCoordinatorTest {
    private val rules = EconomyRules()
    private val economy = MemoryEconomy()
    private var day = LocalDate(2026, 11, 9) // pazartesi
    private val today = Today { day }
    private val clock =
        object : Clock {
            override fun now(): Instant = Instant.fromEpochMilliseconds(NOW)
        }
    private val coordinator = EconomyCoordinator(economy, NoBilling, rules, clock, today)

    @Test
    fun installGiftIsGivenOnce() = runTest {
        coordinator.welcome()
        coordinator.welcome()
        val state = economy.state.first()
        assertEquals(5, state.keys)
        assertEquals(NOW, state.installedAtMillis)
        assertEquals(listOf(KeyReason.INSTALL_GIFT), state.transactions.map { it.reason })
    }

    /** F5 kabul kriteri: satın alma iki kez sayılmaz (müşteri bilgisi her güncellemede bütün listeyi verir). */
    @Test
    fun eachPurchaseIsCreditedOnce() = runTest {
        val bought = listOf(StorePurchase("GPA.1", "anahtar_10", 1), StorePurchase("GPA.2", "baslangic_paketi", 2))
        coordinator.credit(bought)
        coordinator.credit(bought + StorePurchase("GPA.3", "anahtar_30", 3))
        coordinator.credit(listOf(StorePurchase("GPA.4", "kulup_aylik", 4)))
        assertEquals(10 + 15 + 30, economy.state.first().keys)
    }

    /** H4: Kulüp üyesine haftada 5 bonus; aynı hafta ikinci kez yok, yeni haftada yeniden. */
    @Test
    fun clubBonusIsWeekly() = runTest {
        coordinator.clubBonus()
        day = LocalDate(2026, 11, 15) // pazar: aynı hafta
        coordinator.clubBonus()
        assertEquals(5, economy.state.first().keys)
        day = LocalDate(2026, 11, 16) // pazartesi
        coordinator.clubBonus()
        assertEquals(10, economy.state.first().keys)
    }

    /** H3: ödül cüzdana yazılır, aynı gün ikinci kez alınamaz, ertesi gün seri sürer. */
    @Test
    fun dailyRewardIsCreditedOncePerDay() = runTest {
        val rewards = EconomyDailyRewards(economy, rules, clock, today)
        rewards.claim()
        rewards.claim()
        assertEquals(1, economy.state.first().keys)
        assertFalse(rewards.calendar.first().claimable)
        day = LocalDate(2026, 11, 10)
        assertEquals(2, rewards.calendar.first().today)
        rewards.claim()
        assertEquals(2, economy.state.first().keys)
    }

    /** H5 kabul kriteri: 48 saat sonra teklif görünmüyor; alındıysa da görünmüyor. */
    @Test
    fun starterOfferLastsFortyEightHours() {
        val hour = 3_600_000L
        assertTrue(starterOfferActive(0, 47 * hour, emptySet(), rules))
        assertFalse(starterOfferActive(0, 48 * hour, emptySet(), rules))
        assertFalse(starterOfferActive(0, hour, setOf("baslangic_paketi"), rules))
        assertFalse(starterOfferActive(null, hour, emptySet(), rules))
    }

    /** Rapor: sezon bitirmek 3, gizli son 2; final yeniden oynansa da bir kez. */
    @Test
    fun seasonRewardsAreGivenOnce() = runTest {
        val game = GameEconomy(economy, rules, UnavailablePurchases, today)
        assertEquals(5, game.seasonFinished("gece", 1, EndingInfo("gizli", "Gizli son", hidden = true), 1))
        assertEquals(0, game.seasonFinished("gece", 1, EndingInfo("gizli", "Gizli son", hidden = true), 2))
        assertEquals(2, game.seasonFinished("gece", 1, EndingInfo("baska_gizli", "Başka", hidden = true), 3))
        assertEquals(7, economy.state.first().keys)
    }

    @Test
    fun replayCostsOneKey() = runTest {
        val game = GameEconomy(economy, rules, UnavailablePurchases, today)
        assertFalse(game.payReplay(1))
        coordinator.welcome()
        assertTrue(game.payReplay(2))
        assertEquals(4, economy.state.first().keys)
    }

    @Test
    fun storeNoteFollowsTheOutcome() {
        assertEquals(StoreNote(failed = true, id = 1), StoreNote.after(PurchaseOutcome.FAILED, restore = false, previous = null))
        assertEquals(null, StoreNote.after(PurchaseOutcome.DONE, restore = false, previous = null))
        assertEquals(
            StoreNote(failed = false, id = 3),
            StoreNote.after(PurchaseOutcome.DONE, restore = true, previous = StoreNote(true, 2)),
        )
        assertEquals(null, StoreNote.after(PurchaseOutcome.CANCELLED, restore = false, previous = null))
    }

    private companion object {
        const val NOW = 1_000_000L
    }
}

/** Bellekte ekonomi kaydı. */
internal class MemoryEconomy(initial: EconomyState = EconomyState.empty()) : EconomyRepository {
    private val current = MutableStateFlow(initial)
    override val state: Flow<EconomyState> = current

    override suspend fun <T> transact(change: (EconomyState) -> EconomyChange<T>): T {
        val next = change(current.value)
        current.value = next.state
        return next.result
    }
}
