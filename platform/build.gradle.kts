plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)
    // Bildirim izni (E8) bileşimde kaydedilen bir sistem penceresi başlatıcısı: @Composable.
    alias(libs.plugins.composeCompiler)
    // Bildirim planının cihazda saklanması (F1).
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    android {
        namespace = "com.bilinmeyennumara.platform"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
    }
    iosArm64()
    iosSimulatorArm64()
    // Masaüstü hedefi sadece composeApp'in arayüz duman testleri için (E6).
    jvm()

    // expect/actual sınıflar (PlatformContext) Kotlin'de "Beta"; uyarıyı kapatır.
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
            // Paylaşılan görsel (ImageBitmap) arayüzde; PNG'ye çevirme platforma özgü.
            api(libs.compose.ui.graphics)
            implementation(libs.compose.runtime)
            implementation(libs.kotlinx.serialization.json)
        }
        androidMain.dependencies {
            implementation(libs.androidx.core)
            // Bildirim izni penceresi (E8): rememberLauncherForActivityResult ve LocalContext.
            implementation(libs.androidx.activity.compose)
            implementation(libs.compose.ui)
            // Ses (F2).
            implementation(libs.media3.exoplayer)
            // Ödüllü reklam ve onay penceresi (F4).
            implementation(libs.play.services.ads)
            implementation(libs.ump)
            // Satın alma (F5).
            implementation(libs.revenuecat.purchases)
            // Analitik ve çökme raporu (F6): google-services.json yokken sessiz kalır.
            implementation(project.dependencies.platform(libs.firebase.bom))
            implementation(libs.firebase.analytics)
            implementation(libs.firebase.crashlytics)
            // Uygulama içi değerlendirme (F7).
            implementation(libs.play.review.ktx)
        }
    }
}
