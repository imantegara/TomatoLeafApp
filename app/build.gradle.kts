plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.tomatofrcnn"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.tomatoscan"   // ID baru -> terpasang sebagai aplikasi terpisah, bukan update
        minSdk = 28
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        // Hanya HP 64-bit (hampir semua HP modern) -> APK lebih kecil
        ndk { abiFilters.add("arm64-v8a") }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    // Model .onnx jangan dikompres supaya bisa dibuka cepat dari assets
    androidResources {
        noCompress += listOf("onnx")
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.22.0")
}
