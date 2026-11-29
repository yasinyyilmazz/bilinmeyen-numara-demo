package com.bilinmeyennumara.platform

import android.os.Bundle
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import com.google.android.play.core.review.ReviewManagerFactory
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics

/**
 * Firebase Analytics (F6). google-services.json yoksa (depoda yok, insan verir: G1) Firebase başlamaz; olaylar sessizce
 * atılmaz, uygulama çalışır.
 */
actual fun PlatformContext.analytics(): Analytics {
    val context = applicationContext
    if (FirebaseApp.getApps(context).isEmpty()) return Analytics { _, _ -> }
    val firebase = FirebaseAnalytics.getInstance(context)
    return Analytics { event, params -> firebase.logEvent(event, params.toBundle()) }
}

actual fun PlatformContext.crashReporter(): CrashReporter {
    if (FirebaseApp.getApps(applicationContext).isEmpty()) return CrashReporter { }
    val crashlytics = FirebaseCrashlytics.getInstance()
    return CrashReporter { crashlytics.recordException(it) }
}

/** Play In-App Review (F7). Pencere yalnız Play'den yüklenmiş uygulamada açılır; kotayı Play belirler. */
actual fun PlatformContext.storeReview(): StoreReview = StoreReview {
    val activity = CurrentActivity.get()
    if (activity == null) {
        false
    } else {
        val manager = ReviewManagerFactory.create(activity)
        @Suppress("TooGenericExceptionCaught", "SwallowedException")
        try {
            manager.launchReview(activity, manager.requestReview())
            true
        } catch (e: RuntimeException) {
            false
        }
    }
}

private fun Map<String, Any>.toBundle(): Bundle = Bundle().also { bundle ->
    forEach { (key, value) ->
        when (value) {
            is Int -> bundle.putLong(key, value.toLong())
            is Long -> bundle.putLong(key, value)
            is Double -> bundle.putDouble(key, value)
            is Boolean -> bundle.putLong(key, if (value) 1 else 0)
            else -> bundle.putString(key, value.toString())
        }
    }
}
