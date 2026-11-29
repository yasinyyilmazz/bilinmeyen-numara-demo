plugins {
    base
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidKmpLibrary) apply false
    alias(libs.plugins.spotless)
    alias(libs.plugins.detekt)
    alias(libs.plugins.kover) apply false
    // Firebase (F6): yalnız androidApp'te ve google-services.json varken uygulanır.
    alias(libs.plugins.googleServices) apply false
    alias(libs.plugins.firebaseCrashlytics) apply false
}

// ---- Biçim: ktlint (Spotless üzerinden). Düzeltmek için: ./gradlew spotlessApply ----
spotless {
    kotlin {
        target("**/*.kt")
        targetExclude("**/build/**")
        ktlint(libs.versions.ktlint.get())
    }
    kotlinGradle {
        target("**/*.gradle.kts")
        targetExclude("**/build/**")
        ktlint(libs.versions.ktlint.get())
    }
}

// ---- Statik analiz: detekt ----
val kotlinSourceDirs =
    listOf("androidApp", "composeApp", "engine", "content", "data", "platform", "tools/storyc", "tools/assetgen")
        .map { file("$it/src") }

detekt {
    buildUponDefaultConfig = true
    config.setFrom(files("config/detekt/detekt.yml"))
    source.setFrom(kotlinSourceDirs)
    parallel = true
}

// detekt 1.23.8, Kotlin 2.0.21 ile derlendi; projenin Kotlin sürümü detekt'in sınıf yoluna sızmasın.
configurations.matching { it.name == "detekt" }.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.kotlin") {
            useVersion(libs.versions.detekt.kotlin.get())
        }
    }
}
