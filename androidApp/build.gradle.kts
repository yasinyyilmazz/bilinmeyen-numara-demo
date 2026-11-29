import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

// Firebase (F6, G1): eklentiler yalnız google-services.json varken uygulanır. Dosya gizlidir, depoda yoktur (insan verir).
// İki proje (G1): geliştirme src/debug/, üretim src/release/ altında; tek dosya kökte de olabilir.
val firebaseConfigured =
    listOf("google-services.json", "src/debug/google-services.json", "src/release/google-services.json").any { file(it).exists() }
if (firebaseConfigured) {
    apply(plugin = libs.plugins.googleServices.get().pluginId)
    apply(plugin = libs.plugins.firebaseCrashlytics.get().pluginId)
}

// Gizli ve hesaba bağlı kimlikler local.properties'ten (A4); depoda yok.
val localProperties =
    Properties().apply {
        rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
    }

/** Google'ın resmî örnek AdMob uygulama kimliği; yalnız test reklamı gösterir. */
val sampleAdMobAppId = "ca-app-pub-3940256099942544~3347511713"

/** Google'ın resmî ödüllü reklam test birimi. */
val testRewardedUnit = "ca-app-pub-3940256099942544/5224354917"

android {
    // GEÇİCİ paket adı: A3 adımında kesinleşecek (docs/karar-kaydi.md).
    namespace = "com.bilinmeyennumara.android"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.bilinmeyennumara.app"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.1.0"
        // RevenueCat Android anahtarı (F5): herkese açık SDK anahtarı ama hesaba bağlı; yoksa mağaza kapalı.
        manifestPlaceholders["revenueCatKey"] = localProperties.getProperty("revenuecat.android", "")
    }

    buildTypes {
        debug {
            // Geliştirmede yalnız Google'ın test reklamları (rapor: F4).
            manifestPlaceholders["admobAppId"] = sampleAdMobAppId
            manifestPlaceholders["admobRewarded"] = testRewardedUnit
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Gerçek kimlikler yoksa (A4 bekliyor) reklam kapalı kalır; örnek uygulama kimliği yalnız SDK'nın açılması içindir.
            manifestPlaceholders["admobAppId"] = localProperties.getProperty("admob.appId", sampleAdMobAppId)
            manifestPlaceholders["admobRewarded"] = localProperties.getProperty("admob.rewarded", "")
        }
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(projects.composeApp)
    // Kabuk platform köprülerini doğrudan başlatır: bildirime dokunma (F1), reklam onayı (F4).
    implementation(projects.platform)
    implementation(libs.androidx.activity.compose)
}
