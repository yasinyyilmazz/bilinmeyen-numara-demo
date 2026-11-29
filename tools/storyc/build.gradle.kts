plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.kover)
    application
}

dependencies {
    implementation(projects.engine)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.kotlin.test)
}

application {
    mainClass.set("com.bilinmeyennumara.tools.storyc.MainKt")
}

// `./gradlew :tools:storyc:run` depo kökünde çalışsın: varsayılan kaynak "stories", çıktı "build/stories".
tasks.named<JavaExec>("run") {
    workingDir = rootProject.projectDir
}

// `./gradlew :tools:storyc:haritalar`: derle, doğrula ve her bölümün dallanma haritasını docs/haritalar/ altına yaz (C5).
tasks.register<JavaExec>("haritalar") {
    group = "bilinmeyen numara"
    description = "Her bölüm için dallanma haritasını (Mermaid) docs/haritalar/ altına üretir."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set(application.mainClass)
    workingDir = rootProject.projectDir
    args("--harita", "docs/haritalar")
}

// `./gradlew :tools:storyc:paketle`: derle, doğrula, yayın bölümlerini paketle ve manifest yaz (C6).
// Varlık dosyaları assets-src/ altında aranır; eksik dosya hatadır.
tasks.register<JavaExec>("paketle") {
    group = "bilinmeyen numara"
    description = "Yayın bölümlerini paketler ve build/paketler/manifest.json yazar."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set(application.mainClass)
    workingDir = rootProject.projectDir
    args("--paketle", "build/paketler", "--varliklar", "assets-src")
}

// `./gradlew :tools:storyc:oynat`: derle, doğrula ve yayın bölümlerini bütün yollarıyla otomatik oynat (D7). CI bunu çalıştırır.
tasks.register<JavaExec>("oynat") {
    group = "bilinmeyen numara"
    description =
        "Yayın bölümlerini motorla bütün seçim, delil ve süre aşımı yollarıyla oynatır; sonları ve gösterilmeyen satırları raporlar."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set(application.mainClass)
    workingDir = rootProject.projectDir
    args("--oynat")
}

// `./gradlew :tools:storyc:testHikayesi`: D7 test hikâyesini derleyip uygulamaya gömer; geliştirme sürümünde
// mesaj kutusunda "Test hikâyesi" olarak oynanır (E3). EndToEndTest gömülü kopyanın güncel olduğunu denetler.
// `./gradlew :tools:storyc:denge`: ekonomi denge simülasyonu (H6); raporu docs/denge.md'ye yazar.
tasks.register<JavaExec>("denge") {
    group = "bilinmeyen numara"
    description = "Ekonomi denge simülasyonunu çalıştırır ve docs/denge.md raporunu yazar."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("com.bilinmeyennumara.tools.storyc.BalanceMainKt")
    workingDir = rootProject.projectDir
    args("docs/denge.md")
}

tasks.register<JavaExec>("testHikayesi") {
    group = "bilinmeyen numara"
    description = "Test hikâyesini derleyip composeApp'in gömülü bölümlerine (files/hikayeler) yazar."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set(application.mainClass)
    workingDir = rootProject.projectDir
    args("tools/storyc/src/test/resources/uctan-uca", "composeApp/src/commonMain/composeResources/files/hikayeler")
}

// `./gradlew :tools:storyc:gomuluHikayeler`: stories/ altındaki yayın bölümlerini derleyip uygulamaya gömer (I2: ilk bölümler
// gömülü, kalanı G7'de sunucudan). GomuluHikayelerTest gömülü kopyanın güncel olduğunu denetler.
tasks.register<JavaExec>("gomuluHikayeler") {
    group = "bilinmeyen numara"
    description = "stories/ yayın bölümlerini derleyip composeApp'in gömülü bölümlerine (files/hikayeler) yazar."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set(application.mainClass)
    workingDir = rootProject.projectDir
    args("stories", "composeApp/src/commonMain/composeResources/files/hikayeler")
}

tasks.test {
    // Testler depodaki örnek dosyaları (docs/ornekler, stories) okuyabilsin.
    systemProperty("repoRoot", rootProject.projectDir.absolutePath)
}

// Rapor: storyc satır kapsamı en az %90 (C3 kabul kriteri). `./gradlew check` bunu da doğrular.
kover {
    reports {
        verify {
            rule {
                minBound(90)
            }
        }
    }
}
