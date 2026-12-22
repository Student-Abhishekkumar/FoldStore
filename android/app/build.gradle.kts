plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Live GitHub Pages catalog for the FoldStore repo.
val releaseCatalogUrl = "https://student-abhishekkumar.github.io/FoldStore/catalog.json"

android {
    namespace = "com.foldstore"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.foldstore"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Catalog URLs — available in all build types.
        // Release uses GitHub Pages; debug uses emulator alias via buildConfigField override below.
        buildConfigField("String", "CATALOG_URL", "\"https://raw.githubusercontent.com/Student-Abhishekkumar/FoldStore/main/catalog.json\"")
        buildConfigField("String", "CATALOG_FALLBACK_URL", "\"https://raw.githubusercontent.com/Student-Abhishekkumar/FoldStore/main/catalog.json\"")
    }

    signingConfigs {
        create("release") {
            // First try a keystore from the FOLDSTORE_KEYSTORE env var (path on disk).
            // If set, Gradle will sign the release APK with that keystore.
            val ksPath = System.getenv("FOLDSTORE_KEYSTORE")
            if (ksPath != null && ksPath != "") {
                storeFile = file(ksPath)
                storePassword = System.getenv("FOLDSTORE_KEYSTORE_PASSWORD") ?: "android"
                keyAlias = System.getenv("FOLDSTORE_KEY_ALIAS") ?: "mykey"
                keyPassword = System.getenv("FOLDSTORE_KEY_PASSWORD") ?: "android"
            } else {
                // Fallback: use the debug keystore that the Android Gradle plugin auto‑generates.
                // This lets release builds install on devices without a custom keystore.
                storeFile = file("${System.getProperty("user.home")}/.android/debug.keystore")
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        debug {
            // Points to your local PC server (`python -m http.server 8000 --directory preview`)
            // via Android Emulator alias 10.0.2.2 (or `adb reverse tcp:8000 tcp:8000` -> localhost).
            buildConfigField("String", "CATALOG_URL", "\"http://10.0.2.2:8000/catalog.json\"")
            buildConfigField("String", "CATALOG_FALLBACK_URL", "\"http://127.0.0.1:8000/catalog.json\"")
        }
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Use the release signing config defined above (debug keystore fallback).
            signingConfig = signingConfigs["release"]
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBOM = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBOM)
    androidTestImplementation(composeBOM)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")

    testImplementation("junit:junit:4.13.2")
    debugImplementation("androidx.compose.ui:ui-tooling")
}