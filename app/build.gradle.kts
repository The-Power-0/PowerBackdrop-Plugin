plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.parcelize")
}

android {
    namespace = "com.power.powerbackdrop"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.power.powerbackdrop"
        minSdk = 24
        targetSdk = 35
        versionCode = 600
        versionName = "0.6.0-beta"
    }
    buildFeatures { aidl = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    val keyPath = System.getenv("PB_KEYSTORE_PATH")
    if (!keyPath.isNullOrBlank()) {
        signingConfigs.create("powerBackdropRelease") {
            storeFile = file(keyPath)
            storePassword = System.getenv("PB_KEYSTORE_PASSWORD")
            keyAlias = "powerbackdrop"
            keyPassword = System.getenv("PB_KEYSTORE_PASSWORD")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false // preserve the upstream parcelable ABI exactly
            if (!keyPath.isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("powerBackdropRelease")
            }
        }
    }
    lint {
        abortOnError = true
    }
}

dependencies {
    implementation("androidx.annotation:annotation:1.9.1")
    testImplementation("junit:junit:4.13.2")
}

