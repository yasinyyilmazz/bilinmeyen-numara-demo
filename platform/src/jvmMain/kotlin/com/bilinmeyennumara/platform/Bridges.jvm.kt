package com.bilinmeyennumara.platform

// Masaüstü hedefi yalnız testler için: reklam, mağaza, analitik ve değerlendirme yok.

actual fun PlatformContext.rewardedAds(): RewardedAds = NoAds

actual fun PlatformContext.adConsent(): AdConsent = NoAds

actual fun PlatformContext.storeBilling(): StoreBilling = NoBilling

actual fun PlatformContext.analytics(): Analytics = Analytics { _, _ -> }

actual fun PlatformContext.crashReporter(): CrashReporter = CrashReporter { }

actual fun PlatformContext.storeReview(): StoreReview = StoreReview { false }
