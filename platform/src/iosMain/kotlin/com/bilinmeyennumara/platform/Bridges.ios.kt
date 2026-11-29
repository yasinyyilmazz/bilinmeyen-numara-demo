package com.bilinmeyennumara.platform

// iOS köprüleri N2'de (AdMob iOS, RevenueCat iOS, Firebase iOS, SKStoreReviewController); o zamana kadar kapalı.

actual fun PlatformContext.rewardedAds(): RewardedAds = NoAds

actual fun PlatformContext.adConsent(): AdConsent = NoAds

actual fun PlatformContext.storeBilling(): StoreBilling = NoBilling

actual fun PlatformContext.analytics(): Analytics = Analytics { _, _ -> }

actual fun PlatformContext.crashReporter(): CrashReporter = CrashReporter { }

actual fun PlatformContext.storeReview(): StoreReview = StoreReview { false }
