package com.bilinmeyennumara.app.game

import com.bilinmeyennumara.app.store.Purchases
import com.bilinmeyennumara.data.EconomyChange
import com.bilinmeyennumara.data.EconomyRepository
import com.bilinmeyennumara.data.EconomyState
import com.bilinmeyennumara.data.EconomyUnreadableException
import com.bilinmeyennumara.data.KeyReason
import com.bilinmeyennumara.data.countAd
import com.bilinmeyennumara.data.credit
import com.bilinmeyennumara.data.spend
import com.bilinmeyennumara.data.useFreeSkip
import com.bilinmeyennumara.engine.economy.EconomyRules
import com.bilinmeyennumara.engine.model.EndingInfo
import com.bilinmeyennumara.engine.save.SkipMethod
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate

/** Oyuncunun yerel takvim günü (saat dilimine göre). Reklam sayacı, günlük ödül ve Kulüp haftası buna bakar. */
fun interface Today {
    fun date(): LocalDate
}

/** Bekleme atlamanın sonucu: bekleme biter ya da kısalır. */
sealed interface SkipOutcome {
    data class Skip(val method: SkipMethod) : SkipOutcome

    /** Ödüllü reklam: bekleme [byMillis] kısalır; kalan süre bundan azsa biter (rapor). */
    data class Shorten(val byMillis: Long) : SkipOutcome
}

/**
 * Oyun oturumunun ekonomiyle işi (H1, H2): bekleme atlama yolları, sezon ödülleri, yeniden oynamanın bedeli.
 *
 * Atlama: ilk 3 bekleme ücretsiz (E8), anahtar (kalan süreye göre 1–3), ödüllü reklam (30 dk kısaltır, günde 10; reklamı
 * ekran gösterir, ödül gelince bu eylem gelir), Kulüp (sınırsız). Hak, bakiye ya da üyelik yoksa hiçbir şey olmaz.
 * Ekonomi kaydı okunamıyorsa da hiçbir şey olmaz ve oyun sürer; dosyaya dokunulmaz (E8 §6.2).
 */
class GameEconomy(
    private val economy: EconomyRepository,
    private val rules: EconomyRules,
    private val purchases: Purchases,
    private val today: Today,
) {
    suspend fun outcome(skip: GameAction.SkipAction, remainingMillis: Long, nowMillis: Long): SkipOutcome? = when (skip) {
        GameAction.SkipWait -> SkipOutcome.Skip(SkipMethod.FREE)

        GameAction.FreeSkip -> SkipOutcome.Skip(SkipMethod.FREE).takeIf { change { it.useFreeSkip(rules.freeSkips) } }

        GameAction.KeySkip ->
            SkipOutcome.Skip(SkipMethod.KEY).takeIf {
                change { it.spend(rules.skipKeys(remainingMillis), KeyReason.SKIP, nowMillis) }
            }

        GameAction.AdShorten ->
            SkipOutcome.Shorten(rules.adShortening.inWholeMilliseconds).takeIf {
                change { it.countAd(today.date().toString(), rules.adsPerDay) }
            }

        GameAction.ClubSkip -> SkipOutcome.Skip(SkipMethod.CLUB).takeIf { purchases.clubActive.first() }
    }

    /**
     * Sezon bitti (rapor: bir sezonu bitirmek 3, gizli son bulmak 2 anahtar). Aynı sezon ve aynı gizli son bir kez ödüllenir
     * (final yeniden oynansa da). Verilen toplam anahtar döner.
     */
    suspend fun seasonFinished(storyId: String, season: Int, ending: EndingInfo?, nowMillis: Long): Int {
        var given = 0
        if (change { it.credit("sezon:$storyId:$season", rules.seasonKeys, KeyReason.SEASON_FINISHED, nowMillis) }) {
            given += rules.seasonKeys
        }
        if (ending?.hidden == true &&
            change { it.credit("gizli:$storyId:${ending.id}", rules.hiddenEndingKeys, KeyReason.HIDDEN_ENDING, nowMillis) }
        ) {
            given += rules.hiddenEndingKeys
        }
        return given
    }

    /** Bitmiş bölümü yeniden oynamanın bedeli (H5, rapor: 1 anahtar); bakiye yetmiyorsa false. */
    suspend fun payReplay(nowMillis: Long): Boolean = change { it.spend(rules.replayKeys, KeyReason.REPLAY, nowMillis) }

    @Suppress("SwallowedException")
    private suspend fun change(block: (EconomyState) -> EconomyChange<Boolean>): Boolean = try {
        economy.transact(block)
    } catch (e: EconomyUnreadableException) {
        false
    }
}
