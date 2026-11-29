package com.bilinmeyennumara.platform

import android.app.Activity
import android.content.Context
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.ProductType
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.PurchasesTransactionException
import com.revenuecat.purchases.awaitGetProducts
import com.revenuecat.purchases.awaitPurchase
import com.revenuecat.purchases.awaitRestore
import com.revenuecat.purchases.getCustomerInfoWith
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

actual fun PlatformContext.storeBilling(): StoreBilling = RevenueCatBilling(applicationContext)

/**
 * RevenueCat ile Google Play satın almaları (F5). API anahtarı manifestten (`bilinmeyennumara.revenuecat.key`,
 * local.properties'teki `revenuecat.android`, A4); yoksa mağaza kapalıdır. Kulüp: `kulup` yetkisi.
 */
private class RevenueCatBilling(context: Context) : StoreBilling {
    private val club = MutableStateFlow(false)
    private val bought = MutableStateFlow<List<StorePurchase>>(emptyList())
    private val apiKey = context.manifestValue(KEY)

    override val available: Boolean = apiKey != null
    override val clubActive: StateFlow<Boolean> = club
    override val purchases: StateFlow<List<StorePurchase>> = bought

    init {
        if (apiKey != null) {
            if (!Purchases.isConfigured) Purchases.configure(PurchasesConfiguration.Builder(context, apiKey).build())
            Purchases.sharedInstance.updatedCustomerInfoListener = UpdatedCustomerInfoListener(::publish)
            Purchases.sharedInstance.getCustomerInfoWith(onError = {}, onSuccess = ::publish)
        }
    }

    @Suppress("SwallowedException") // Mağaza hatası: fiyat yok, ekran "satın alma açık değil" der.
    override suspend fun prices(products: List<String>, subscriptions: List<String>): Map<String, String> {
        if (!available) return emptyMap()
        return try {
            val store = Purchases.sharedInstance
            (store.awaitGetProducts(products, ProductType.INAPP) + store.awaitGetProducts(subscriptions, ProductType.SUBS))
                .associate { it.purchasingData.productId.substringBefore(':') to it.price.formatted }
        } catch (e: PurchasesException) {
            emptyMap()
        }
    }

    @Suppress("SwallowedException") // Hata sonuca çevrilir (FAILED ya da CANCELLED); ekran not gösterir.
    override suspend fun buy(productId: String, subscription: Boolean): PurchaseOutcome {
        val activity = CurrentActivity.get()
        return when {
            !available -> PurchaseOutcome.UNAVAILABLE

            activity == null -> PurchaseOutcome.FAILED

            else ->
                try {
                    purchase(activity, productId, subscription)
                } catch (e: PurchasesTransactionException) {
                    if (e.userCancelled) PurchaseOutcome.CANCELLED else PurchaseOutcome.FAILED
                } catch (e: PurchasesException) {
                    PurchaseOutcome.FAILED
                }
        }
    }

    private suspend fun purchase(activity: Activity, productId: String, subscription: Boolean): PurchaseOutcome {
        val type = if (subscription) ProductType.SUBS else ProductType.INAPP
        val product = Purchases.sharedInstance.awaitGetProducts(listOf(productId), type).firstOrNull() ?: return PurchaseOutcome.FAILED
        publish(Purchases.sharedInstance.awaitPurchase(PurchaseParams.Builder(activity, product).build()).customerInfo)
        return PurchaseOutcome.DONE
    }

    @Suppress("SwallowedException") // Hata sonuca çevrilir (FAILED); ekran not gösterir.
    override suspend fun restore(): PurchaseOutcome {
        if (!available) return PurchaseOutcome.UNAVAILABLE
        return try {
            publish(Purchases.sharedInstance.awaitRestore())
            PurchaseOutcome.DONE
        } catch (e: PurchasesException) {
            PurchaseOutcome.FAILED
        }
    }

    private fun publish(info: CustomerInfo) {
        club.value = info.entitlements[CLUB]?.isActive == true
        bought.value =
            info.nonSubscriptionTransactions.map {
                StorePurchase(transactionId = it.transactionIdentifier, productId = it.productIdentifier, atMillis = it.purchaseDate.time)
            }
    }

    private companion object {
        const val KEY = "bilinmeyennumara.revenuecat.key"
        const val CLUB = "kulup"
    }
}
