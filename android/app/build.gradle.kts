import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.auratron.eduwand"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.auratron.auraxpress"   // the app's permanent ID (Play Store); must match "package_name" in the WhatsApp OTP template
        minSdk = 21                              // Android 5.0+ (old phones and TV boxes too)
        targetSdk = 35
        // GitHub builds number themselves (build 7 -> versionCode 7, "2.0.7") so a newer APK installs over an older one
        val build = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionCode = build
        versionName = "2.0.$build"
        // Optional: pre-fill the school server address (empty = ask on first start)
        buildConfigField("String", "DEFAULT_SERVER", "\"\"")
    }

    buildFeatures { buildConfig = true }

    // Release signing: only when the 4 RELEASE_* values are given (GitHub secrets, see README).
    // Android Studio's "Generate Signed APK" does not need this.
    val releaseStore = System.getenv("RELEASE_KEYSTORE_FILE")
    // Test builds on GitHub: one fixed test key kept between builds, so a new test APK installs over the old one.
    val testStore = System.getenv("TEST_KEYSTORE_FILE")
    signingConfigs {
        getByName("debug") {
            if (!testStore.isNullOrBlank()) {
                storeFile = file(testStore)
                storePassword = "android"
                keyAlias = "auraxpresstest"
                keyPassword = "android"
            }
            enableV1Signing = true      // v1 = what Android 5 and 6 can read
            enableV2Signing = true
        }
        if (!releaseStore.isNullOrBlank()) {
            create("release") {
                storeFile = file(releaseStore)
                storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("RELEASE_KEY_ALIAS")
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    buildTypes {
        release {
            if (!releaseStore.isNullOrBlank()) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.activity:activity-ktx:1.10.1")
    // WhatsApp one-tap / zero-tap OTP autofill (Meta's official SDK, Maven Central)
    implementation("com.whatsapp.otp:whatsapp-otp-android-sdk:1.0.0")
}
