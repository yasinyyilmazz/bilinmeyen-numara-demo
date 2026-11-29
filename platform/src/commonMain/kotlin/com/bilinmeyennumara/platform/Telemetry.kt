package com.bilinmeyennumara.platform

/**
 * Analitik olayları (F6, Firebase Analytics). Parametrelerde kişisel veri yok: yalnız hikâye, bölüm, seçim, son kimlikleri
 * ve yöntem gibi oyun değerleri. Değerler String, Long, Double ya da Boolean.
 */
fun interface Analytics {
    fun log(event: String, params: Map<String, Any>)
}

/** Çökme raporu (F6, Crashlytics): kritik olmayan hatalar da kaydedilir. */
fun interface CrashReporter {
    fun record(error: Throwable)
}

/** Uygulama içi değerlendirme penceresi (F7). Mağaza pencereyi göstermeyebilir (kota); bunu uygulama bilemez. */
fun interface StoreReview {
    /** Pencere istendiyse true (gösterildiği garanti değil); istenemediyse false. */
    suspend fun request(): Boolean
}

expect fun PlatformContext.analytics(): Analytics

expect fun PlatformContext.crashReporter(): CrashReporter

expect fun PlatformContext.storeReview(): StoreReview
