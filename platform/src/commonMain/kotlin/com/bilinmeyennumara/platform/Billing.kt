package com.bilinmeyennumara.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Mağazada tamamlanmış, tüketilen bir ürün satın alması (anahtar paketi, başlangıç paketi). [transactionId] mağazanın
 * işlem kimliğidir: aynı satın alma cüzdana iki kez yazılmaz.
 */
data class StorePurchase(val transactionId: String, val productId: String, val atMillis: Long)

enum class PurchaseOutcome {
    DONE,

    /** Oyuncu vazgeçti; hata gösterilmez. */
    CANCELLED,

    FAILED,

    /** Mağaza bağlantısı yok (API anahtarı girilmedi, A4). */
    UNAVAILABLE,
}

/**
 * Mağaza (F5, RevenueCat). Fiyatlar mağazadan gelir. [purchases] tüketilen ürünlerin bütün satın almaları: her müşteri
 * bilgisi güncellemesinde yeniden verilir; cüzdan işlem kimliğiyle bir kez sayar (uygulama satın alma sırasında kapansa da).
 * [clubActive] `kulup` yetkisi açık mı; abonelik bitince false olur.
 */
interface StoreBilling {
    val available: Boolean
    val clubActive: StateFlow<Boolean>
    val purchases: StateFlow<List<StorePurchase>>

    /** Ürün kimliğinden yerel fiyat metnine ("₺34,99"); fiyatı gelmeyen ürün listede yoktur. */
    suspend fun prices(products: List<String>, subscriptions: List<String>): Map<String, String>

    suspend fun buy(productId: String, subscription: Boolean): PurchaseOutcome

    suspend fun restore(): PurchaseOutcome
}

/** Mağazasız platform (masaüstü testleri; iOS N2'ye kadar). */
object NoBilling : StoreBilling {
    override val available: Boolean = false
    override val clubActive: StateFlow<Boolean> = MutableStateFlow(false)
    override val purchases: StateFlow<List<StorePurchase>> = MutableStateFlow(emptyList())

    override suspend fun prices(products: List<String>, subscriptions: List<String>): Map<String, String> = emptyMap()

    override suspend fun buy(productId: String, subscription: Boolean): PurchaseOutcome = PurchaseOutcome.UNAVAILABLE

    override suspend fun restore(): PurchaseOutcome = PurchaseOutcome.UNAVAILABLE
}

expect fun PlatformContext.storeBilling(): StoreBilling
