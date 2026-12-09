plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "sk.rezo.mesec"
    compileSdk {
        // navigation 2.10 vyžaduje 37, compose foundation 1.13 aj minor API 37.1
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "sk.rezo.mesec"
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "1.2.0"
    }

    // Upload kľúč pre Google Play prichádza z tajomstiev CI (premenné MESEC_*), nikdy nie je v repozitári
    signingConfigs {
        create("upload") {
            System.getenv("MESEC_KEYSTORE")?.let { storeFile = file(it) }
            storePassword = System.getenv("MESEC_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("MESEC_KEY_ALIAS")
            keyPassword = System.getenv("MESEC_KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            if (System.getenv("MESEC_KEYSTORE") != null) signingConfig = signingConfigs.getByName("upload")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures { compose = true }

    // Robolectric potrebuje zdroje a manifest pre screenshot testy obrazoviek
    testOptions { unitTests.isIncludeAndroidResources = true }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.fragment)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material3.navigation.suite)
    implementation(libs.compose.material.icons.core)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
}
