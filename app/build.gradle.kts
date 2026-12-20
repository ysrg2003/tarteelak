plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Quran Lab apps key: CI supplies RECLONE_QURANLAB_KEY from its secret store; a local build
// reads QURANLAB_KEY from local.properties (git-ignored). Never in the repository.
val quranLabKey: String = System.getenv("RECLONE_QURANLAB_KEY")?.takeIf { it.isNotBlank() }
    ?: java.util.Properties().apply {
        rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
    }.getProperty("QURANLAB_KEY", "")

android {
    namespace = "com.example.quranoffline"
    compileSdk = 35

    defaultConfig {
        applicationId = System.getenv("RECLONE_APP_ID") ?: "com.example.quranoffline"
        minSdk = 26
        targetSdk = 35
        versionCode = 39
        manifestPlaceholders["appLabel"] = System.getenv("RECLONE_APP_LABEL_HEX")?.let { h -> String(h.chunked(2).map { it.toInt(16).toByte() }.toByteArray(), Charsets.UTF_8) } ?: System.getenv("RECLONE_APP_LABEL") ?: "Quran Memorization Online"
        versionName = "1.0.12"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Quran Lab TajweedFormer apps key (on-device tasmee engine). Supplied at build time; never in the repository.
        // Empty = the on-device engine is not activated in this build and tasmee uses the system recognizer.
        buildConfigField("String", "QURANLAB_KEY", "\"" + quranLabKey + "\"")
    }

    signingConfigs {
        // Private release key lives outside the repo; path and password come from the build environment only.
        System.getenv("RECLONE_KS")?.let { ks ->
            create("reclone") {
                storeFile = file(ks)
                storePassword = System.getenv("RECLONE_KS_PASS")
                keyAlias = "reclone"
                keyPassword = System.getenv("RECLONE_KS_PASS")
            }
        }
    }

    buildTypes {
        release {
            // 1.0.10: 1.0.9 plus R8 shrinking and unused-resource removal (approved by the owner on the 1.0.9-r8test build).
            signingConfig = if (System.getenv("RECLONE_KS") != null) signingConfigs.getByName("reclone") else signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            // TajweedFormer ships x86_64 for emulators; no phone has it, keep it out of release.
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("online") {
            dimension = "distribution"
            applicationIdSuffix = System.getenv("RECLONE_ID_SUFFIX") ?: ".apiaudioreclone"
            buildConfigField("boolean", "OFFLINE_DISTRIBUTION", "false")
            // Owner's own content host (Quran Foundation Content Sync output). Empty = not configured.
            buildConfigField("String", "CONTENT_BASE_URL", "\"" + (System.getenv("RECLONE_CONTENT_URL") ?: "") + "\"")
            // Access key the host checks once enforcement is on. Supplied at build time; never in the repository.
            buildConfigField("String", "CONTENT_KEY", "\"" + (System.getenv("RECLONE_CONTENT_KEY") ?: "") + "\"")
            // Speech-comparison forms only. The online build uses the same host as everything else.
            buildConfigField("String", "FORMS_BASE_URL", "\"" + (System.getenv("RECLONE_CONTENT_URL") ?: "") + "\"")
            buildConfigField("String", "FORMS_KEY", "\"" + (System.getenv("RECLONE_CONTENT_KEY") ?: "") + "\"")
        }
        create("offline") {
            dimension = "distribution"
            applicationIdSuffix = ".offline"
            versionNameSuffix = "-offline"
            buildConfigField("boolean", "OFFLINE_DISTRIBUTION", "true")
            buildConfigField("String", "CONTENT_BASE_URL", "\"\"")
            buildConfigField("String", "CONTENT_KEY", "\"\"")
            // The offline build keeps its text and audio bundled and needs no connection to work. It may still fetch the
            // speech-comparison forms when a connection happens to be there; with no connection it uses what it has.
            buildConfigField("String", "FORMS_BASE_URL", "\"" + (System.getenv("RECLONE_CONTENT_URL") ?: "https://quran-content.pages.dev") + "\"")
            buildConfigField("String", "FORMS_KEY", "\"" + (System.getenv("RECLONE_CONTENT_KEY") ?: "") + "\"")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        noCompress += listOf("mp3", "m4a")
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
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

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    // Quran Lab TajweedFormer V4: on-device recitation recognition (Settings > Engine).
    // The model itself downloads once per device through the SDK; it is not bundled in the APK.
    implementation("ai.quranlab:tajweedformer:4.1.2")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20231013")
}
