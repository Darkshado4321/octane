plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.octane.app"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.octane.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
        ndk { abiFilters += "arm64-v8a" } // Dimensity 700 = arm64, un seul ABI en v1
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "2.0.20" }
}
dependencies {
    // Seules dependances de tout le projet : AndroidX + Kotlin stdlib.
    // Pas de Retrofit, pas d'OkHttp, pas d'ExoPlayer, pas de FFmpeg, pas de libmpv.
    implementation(project(":contract"))
    implementation(project(":modules:download"))
    implementation(project(":modules:player"))
    implementation(project(":modules:render"))
    implementation(project(":modules:subtitles"))
    implementation(project(":modules:metadata"))
    implementation(project(":modules:library"))
    implementation(project(":modules:app"))
    implementation(project(":modules:ai"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui:1.7.2")
    implementation("androidx.compose.material3:material3:1.3.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.5")
}
