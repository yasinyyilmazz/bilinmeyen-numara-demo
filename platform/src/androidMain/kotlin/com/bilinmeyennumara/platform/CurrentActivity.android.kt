package com.bilinmeyennumara.platform

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import java.lang.ref.WeakReference

/**
 * Ön plandaki etkinlik: reklam, satın alma ve değerlendirme penceresi bir etkinlik ister. MainActivity onCreate'te
 * bağlar; zayıf referans tutulur (etkinlik sızmaz).
 */
object CurrentActivity {
    private var activity: WeakReference<Activity>? = null

    fun attach(activity: Activity) {
        this.activity = WeakReference(activity)
    }

    fun get(): Activity? = activity?.get()?.takeUnless { it.isFinishing || it.isDestroyed }
}

/** Manifestteki `<meta-data>` değeri (yapılandırma: reklam birimi, mağaza anahtarı); yoksa ya da boşsa null. */
internal fun Context.manifestValue(key: String): String? {
    @Suppress("DEPRECATION")
    val info = packageManager.getApplicationInfo(packageName, PackageManager.GET_META_DATA)
    return info.metaData?.getString(key)?.takeIf { it.isNotBlank() }
}
