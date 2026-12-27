import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "ru.motiv.studio"
    compileSdk = 36

    defaultConfig {
        applicationId = "ru.motiv.studio"
        minSdk = 26
        targetSdk = 36
        versionCode = 10
        versionName = "2.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
        // Native AI/OCR runtimes ship four ABIs each. 2.0 targets modern 64-bit phones to keep the
        // update download reasonable; an x86_64 emulator build can enable its ABI locally.
        ndk { abiFilters.add("arm64-v8a") }
    }

    buildTypes {
        release {
            // Minified release, debug-key signed for the prototype update channel. Do not publish to
            // Google Play with this key; replace with a protected release keystore before production.
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
    lint {
        // AGP 8.7 lint's UAST visitor cannot parse Kotlin 2.3 metadata (lintVitalAnalyzeRelease
        // crashes with IncompatibleClassChangeError). CI and local release builds lint on a newer
        // toolchain separately; do not let the outdated check block publishing.
        checkReleaseBuilds = false
        abortOnError = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.material:material-icons-core")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    // On-device face mesh for portrait retouch. The model is bundled and works offline.
    implementation("com.google.mlkit:face-detection:16.1.7")
    // MOTIV 2.0 on-device AI: background cutout and text recognition. No photos leave the phone.
    implementation("com.google.mlkit:segmentation-selfie:16.0.0-beta6")
    // ML Kit Text Recognition has no Russian model. Tesseract 4 (tessdata_fast, Apache-2.0) handles
    // Cyrillic and Latin fully on-device with two small bundled language models.
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.9.0")
    // LiteRT 2.4.1 replaced the legacy TFLite Interpreter for AI Upscale.
    implementation("com.google.ai.edge.litert:litert:2.4.1")
    implementation("com.google.ai.edge.litert:litert-gpu:2.4.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("junit:junit:4.13.2")
}
