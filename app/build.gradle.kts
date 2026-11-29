plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "uk.thirai.tv"
    compileSdk = 34

    defaultConfig {
        applicationId = "uk.thirai.tv"
        minSdk = 22          // Fire OS 5 (Fire TV Stick 2nd gen) and up
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
    }

    // If CI (or you) provide a keystore via env vars, release builds are signed with it.
    // Otherwise they fall back to the debug key so the APK is still installable.
    val ksFile = System.getenv("KEYSTORE_FILE")
    signingConfigs {
        if (ksFile != null && File(ksFile).exists()) {
            create("release") {
                storeFile = File(ksFile)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}
