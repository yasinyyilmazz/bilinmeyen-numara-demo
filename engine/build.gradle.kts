plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.kover)
}

kotlin {
    android {
        namespace = "com.bilinmeyennumara.engine"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        // commonTest'teki testler Android ortamında da çalışsın.
        withHostTest {}
    }
    // JVM hedefi: hızlı testler ve tools/storyc'nin motor modelini kullanabilmesi için.
    jvm()
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            // Bekleme ayarları (TimeZone, LocalTime) motorun genel arayüzünde.
            api(libs.kotlinx.datetime)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}

// Rapor (D7): motorun satır kapsamı en az %90. Kover JVM hedefindeki testlerle ölçer; `./gradlew check` doğrular.
kover {
    reports {
        verify {
            rule {
                minBound(90)
            }
        }
    }
}
