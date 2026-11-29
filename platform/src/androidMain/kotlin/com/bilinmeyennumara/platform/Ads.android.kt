package com.bilinmeyennumara.platform

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

actual fun PlatformContext.rewardedAds(): RewardedAds = AndroidAds

actual fun PlatformContext.adConsent(): AdConsent = AndroidAds

/**
 * AdMob ödüllü reklam ve UMP onay penceresi (F4). Reklam SDK'sı ancak onay reklama izin verince başlatılır.
 * Reklam birimi manifestten (`bilinmeyennumara.admob.rewarded`): geliştirme sürümünde Google'ın test birimi, yayın
 * sürümünde local.properties'teki gerçek birim (A4). Birim yoksa reklam "kullanılamıyor" kalır.
 */
object AndroidAds : RewardedAds, AdConsent {
    private const val UNIT_KEY = "bilinmeyennumara.admob.rewarded"
    private const val RETRY_MILLIS = 30_000L

    private val adState = MutableStateFlow(AdState.UNAVAILABLE)
    private val privacy = MutableStateFlow(false)
    private val main = Handler(Looper.getMainLooper())
    private var app: Context? = null
    private var unitId: String? = null
    private var consent: ConsentInformation? = null
    private var started = false
    private var ad: RewardedAd? = null

    override val state: StateFlow<AdState> = adState
    override val privacyOptionsRequired: StateFlow<Boolean> = privacy

    /** MainActivity.onCreate: onay bilgisini günceller, gerekiyorsa formu gösterir, izin varsa reklamı yükler. */
    fun start(activity: Activity) {
        app = activity.applicationContext
        unitId = activity.manifestValue(UNIT_KEY)
        val info = UserMessagingPlatform.getConsentInformation(activity).also { consent = it }
        val params = ConsentRequestParameters.Builder().setTagForUnderAgeOfConsent(false).build()
        info.requestConsentInfoUpdate(
            activity,
            params,
            { UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { afterConsent() } },
            { afterConsent() },
        )
        // Önceki oturumda verilmiş onay yetiyorsa güncellemeyi beklemeden başla.
        afterConsent()
    }

    override suspend fun show(): Boolean {
        val current = ad
        val activity = CurrentActivity.get()
        if (current == null || activity == null) return false
        ad = null
        adState.value = AdState.LOADING
        return suspendCancellableCoroutine { continuation ->
            var earned = false
            current.fullScreenContentCallback =
                object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        load()
                        if (continuation.isActive) continuation.resume(earned)
                    }

                    override fun onAdFailedToShowFullScreenContent(error: AdError) {
                        load()
                        if (continuation.isActive) continuation.resume(false)
                    }
                }
            current.show(activity) { earned = true }
        }
    }

    override fun showPrivacyOptions() {
        val activity = CurrentActivity.get() ?: return
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { afterConsent() }
    }

    private fun afterConsent() {
        val info = consent ?: return
        privacy.value = info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        val context = app.takeIf { !started && unitId != null && info.canRequestAds() } ?: return
        started = true
        adState.value = AdState.LOADING
        MobileAds.initialize(context) { load() }
    }

    private fun load() {
        val context = app ?: return
        val unit = unitId ?: return
        adState.value = AdState.LOADING
        RewardedAd.load(
            context,
            unit,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(loaded: RewardedAd) {
                    ad = loaded
                    adState.value = AdState.READY
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    ad = null
                    main.postDelayed(::load, RETRY_MILLIS)
                }
            },
        )
    }
}
