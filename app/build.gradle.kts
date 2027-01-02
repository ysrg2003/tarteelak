plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.example.quranoffline"
    compileSdk = 35

    defaultConfig {
        applicationId = System.getenv("RECLONE_APP_ID") ?: "com.example.quranoffline"
        minSdk = 26
        targetSdk = 35
        versionCode = 115
        manifestPlaceholders["appLabel"] = System.getenv("RECLONE_APP_LABEL_HEX")?.let { h -> String(h.chunked(2).map { it.toInt(16).toByte() }.toByteArray(), Charsets.UTF_8) } ?: System.getenv("RECLONE_APP_LABEL") ?: "Quran Memorization Online"
        versionName = "1.0.75"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Phone ABIs only. The vendor's AAR also ships x86_64, which is a development ABI: it would add megabytes he
        // will never run. arm64-v8a and armeabi-v7a cover the phones this app is installed on.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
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
            // The Quran Lab key: a development key locally, a CI secret for release builds. Empty means the
            // on-device engine is hidden and the app behaves exactly as it does today (spec section 10).
            buildConfigField("String", "QURANLAB_KEY", "\"" + (System.getenv("QURANLAB_KEY") ?: "") + "\"")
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

    // Common to both flavors because data/quranlab/ lives in main and the offline variant compiles those
    // sources; offline carries no key/model and never starts the engine. NPL-1.3 + notice are bundled
    // (CREDITS.md / THIRD_PARTY_FILES.md).
    implementation("ai.quranlab:tajweedformer:4.1.2")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20231013")
}
