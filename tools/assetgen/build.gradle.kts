plugins {
    alias(libs.plugins.kotlinJvm)
    application
}

dependencies {
    testImplementation(libs.kotlin.test)
}

application {
    mainClass.set("com.bilinmeyennumara.tools.assetgen.MainKt")
}
