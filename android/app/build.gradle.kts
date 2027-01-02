import java.util.Properties
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
val localConfig = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.isFile) f.inputStream().use { load(it) }
}
localConfig.getProperty("slb.buildDir")?.let { layout.buildDirectory.set(file(it)) }
android {
    namespace = "com.canettieri.simplebacklog"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.canettieri.simplebacklog"
        minSdk = 26
        targetSdk = 37
        versionCode = 11
        versionName = "0.1.10-preview"
    }
    buildFeatures { compose = true }
}
dependencies {
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui:1.12.0")
    implementation("androidx.compose.foundation:foundation:1.12.0")
    implementation("androidx.compose.material3:material3:1.4.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.bouncycastle:bcprov-jdk18on:1.80.2")
}
