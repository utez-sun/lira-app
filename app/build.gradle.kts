plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.lira.tracker"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.lira.tracker"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        versionName = "1.6.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("liraKey") {
            val ksFile = file("lira.keystore")
            if (ksFile.exists()) {
                storeFile = ksFile
                storePassword = "lira_tracker_2026"
                keyAlias = "lira"
                keyPassword = "lira_tracker_2026"
            }
        }
    }

    buildTypes {
        debug {
            val ksFile = file("lira.keystore")
            if (ksFile.exists()) {
                signingConfig = signingConfigs.getByName("liraKey")
            }
        }
        release {
            isMinifyEnabled = false
            val ksFile = file("lira.keystore")
            if (ksFile.exists()) {
                signingConfig = signingConfigs.getByName("liraKey")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    
    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    // Room Database
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Background WorkManager
    implementation(libs.androidx.work.runtime.ktx)

    // Network & Parsing
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)
}
