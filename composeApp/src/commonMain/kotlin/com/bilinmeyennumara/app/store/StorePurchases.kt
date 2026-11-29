package com.bilinmeyennumara.app.store

import com.bilinmeyennumara.platform.PurchaseOutcome
import com.bilinmeyennumara.platform.StoreBilling
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * [Purchases]'ın mağaza (F5) gerçeklemesi. Anahtarlar cüzdana [EconomyCoordinator] ile yazılır (işlem kimliğiyle bir kez).
 * Mağaza bağlantısı yoksa (anahtar girilmedi, A4) fiyat gelmez ve ekran "satın alma henüz açık değil" der.
 */
class StorePurchases(private val billing: StoreBilling, private val onPurchased: (productId: String) -> Unit = {}) : Purchases {
    override val prices: Flow<Map<String, String>> =
        flow { emit(billing.prices(StoreCatalog.consumableIds, StoreCatalog.subscriptionIds)) }

    override val clubActive: Flow<Boolean> = billing.clubActive

    override val purchased: Flow<Set<String>> = billing.purchases.map { list -> list.map { it.productId }.toSet() }

    override suspend fun buy(productId: String): PurchaseOutcome =
        billing.buy(productId, subscription = productId in StoreCatalog.subscriptionIds).also {
            if (it == PurchaseOutcome.DONE) onPurchased(productId)
        }

    override suspend fun restore(): PurchaseOutcome = billing.restore()
}
