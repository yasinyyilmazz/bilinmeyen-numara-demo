package com.bilinmeyennumara.app.store

import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.store_club_monthly
import com.bilinmeyennumara.app.resources.store_club_monthly_detail
import com.bilinmeyennumara.app.resources.store_club_weekly
import com.bilinmeyennumara.app.resources.store_club_weekly_detail
import com.bilinmeyennumara.app.resources.store_club_yearly
import com.bilinmeyennumara.app.resources.store_club_yearly_detail
import com.bilinmeyennumara.app.resources.store_pack_large
import com.bilinmeyennumara.app.resources.store_pack_medium
import com.bilinmeyennumara.app.resources.store_pack_small
import com.bilinmeyennumara.app.resources.store_pack_starter
import com.bilinmeyennumara.platform.PurchaseOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.jetbrains.compose.resources.StringResource

/** Anahtar paketi. Ürün kimliği mağazadaki (Google Play, App Store; F5) ürünle aynıdır. */
data class KeyPack(val productId: String, val keys: Int, val title: StringResource)

/** Numara Kulübü aboneliği (yetki adı: kulup, F5). */
data class ClubPlan(val productId: String, val title: StringResource, val renewal: StringResource)

/**
 * Mağazadaki ürünler (rapor: "Satış paketleri"). Fiyatlar burada değil, mağazadan gelir ([Purchases.prices]).
 * Başlangıç paketi kurulumdan sonraki 48 saat, tek seferlik (H5, [starterOfferActive]).
 */
object StoreCatalog {
    val keyPacks: List<KeyPack> =
        listOf(
            KeyPack("anahtar_10", keys = 10, title = Res.string.store_pack_small),
            KeyPack("anahtar_30", keys = 30, title = Res.string.store_pack_medium),
            KeyPack("anahtar_80", keys = 80, title = Res.string.store_pack_large),
        )

    val starterPack: KeyPack = KeyPack("baslangic_paketi", keys = 15, title = Res.string.store_pack_starter)

    val clubPlans: List<ClubPlan> =
        listOf(
            ClubPlan("kulup_haftalik", Res.string.store_club_weekly, Res.string.store_club_weekly_detail),
            ClubPlan("kulup_aylik", Res.string.store_club_monthly, Res.string.store_club_monthly_detail),
            ClubPlan("kulup_yillik", Res.string.store_club_yearly, Res.string.store_club_yearly_detail),
        )

    /** Tüketilen ürünler (anahtar paketleri ve başlangıç paketi). */
    val consumableIds: List<String> get() = (keyPacks + starterPack).map { it.productId }

    val subscriptionIds: List<String> get() = clubPlans.map { it.productId }

    /** Ürünün verdiği anahtar; anahtar ürünü değilse null. */
    fun keysOf(productId: String): Int? = (keyPacks + starterPack).firstOrNull { it.productId == productId }?.keys
}

/**
 * Satın almalar (F5, RevenueCat). [prices] ürün kimliğinden mağazanın yerel fiyat metnine (ör. "₺34,99"); fiyatı gelmeyen
 * ürün satın alınamaz. [clubActive] Kulüp yetkisi açık mı. [purchased] alınmış tüketilen ürünler (başlangıç paketi tek seferlik).
 */
interface Purchases {
    val prices: Flow<Map<String, String>>
    val clubActive: Flow<Boolean>
    val purchased: Flow<Set<String>>

    suspend fun buy(productId: String): PurchaseOutcome

    suspend fun restore(): PurchaseOutcome
}

/** Mağaza bağlantısı yok (testler, önizleme): fiyat yok, satın alma kapalı, Kulüp kapalı. */
object UnavailablePurchases : Purchases {
    override val prices: Flow<Map<String, String>> = flowOf(emptyMap())
    override val clubActive: Flow<Boolean> = flowOf(false)
    override val purchased: Flow<Set<String>> = flowOf(emptySet())

    override suspend fun buy(productId: String): PurchaseOutcome = PurchaseOutcome.UNAVAILABLE

    override suspend fun restore(): PurchaseOutcome = PurchaseOutcome.UNAVAILABLE
}

/**
 * Mağazanın o anki durumu: anahtar bakiyesi, mağazadan gelen fiyatlar (ürün kimliği → fiyat metni), Kulüp üyeliği,
 * başlangıç paketi satışta mı (H5).
 */
data class StoreState(val keys: Int, val prices: Map<String, String>, val clubActive: Boolean, val starterOffer: Boolean = false)
