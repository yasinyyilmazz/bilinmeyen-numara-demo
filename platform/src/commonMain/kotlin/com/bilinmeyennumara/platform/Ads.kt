package com.bilinmeyennumara.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Ödüllü reklamın durumu (F4). */
enum class AdState {
    /** Reklam kimliği yok (yayın sürümünde A4 tamamlanmadı) ya da onay reklama izin vermiyor: "Yakında". */
    UNAVAILABLE,

    /** Reklam yükleniyor. */
    LOADING,

    READY,
}

/** Ödüllü reklam (F4, rapor: oyuncu kendisi seçerse izler; geçiş reklamı yok). */
interface RewardedAds {
    val state: StateFlow<AdState>

    /** Reklamı gösterir; oyuncu ödülü kazandıysa true. Hazır değilse ya da gösterilemezse false. Sonra yenisi yüklenir. */
    suspend fun show(): Boolean
}

/** Google'ın onay penceresi (UMP, F4). Gizlilik seçenekleri yalnız oyuncunun bölgesi gerektiriyorsa Ayarlar'da görünür. */
interface AdConsent {
    val privacyOptionsRequired: StateFlow<Boolean>

    fun showPrivacyOptions()
}

/** Reklamsız platform (masaüstü testleri; iOS N2'ye kadar). */
object NoAds : RewardedAds, AdConsent {
    override val state: StateFlow<AdState> = MutableStateFlow(AdState.UNAVAILABLE)
    override val privacyOptionsRequired: StateFlow<Boolean> = MutableStateFlow(false)

    override suspend fun show(): Boolean = false

    override fun showPrivacyOptions() = Unit
}

expect fun PlatformContext.rewardedAds(): RewardedAds

expect fun PlatformContext.adConsent(): AdConsent
