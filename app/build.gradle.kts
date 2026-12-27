plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "dev.masterdm"
    compileSdk = 34

    defaultConfig {
        applicationId = "dev.masterdm.app"
        minSdk = 28
        // Deliberately 28: apps targeting API 29+ are not allowed to execute
        // binaries from their own data directory, and this app is exactly that.
        // It also keeps classic shared-storage access working for the
        // download folder. This is a sideloaded personal app, not a Play Store one.
        targetSdk = 28
        versionCode = 12
        versionName = "3.0.2"
        // "owner/repo" of the GitHub repo that builds the engines; the app downloads engine updates from it.
        val repoSlug = (project.findProperty("repoSlug") as String?) ?: ""
        buildConfigField("String", "REPO_SLUG", "\"$repoSlug\"")
        // The engines and the video tools (Python, ffmpeg, QuickJS) are 64-bit ARM builds.
        ndk { abiFilters += "arm64-v8a" }
    }

    packaging {
        // Python, ffmpeg and QuickJS are run as programs from the app's native-library folder,
        // so they must be unpacked on install instead of staying compressed inside the APK.
        jniLibs { useLegacyPackaging = true }
        resources { excludes += setOf("META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*") }
    }

    // The release key is never stored in the project. GitHub Actions (or you, in Termux) hands it over
    // through environment variables; without them the build uses Android's throw-away debug key.
    val keystorePath = System.getenv("MDM_KEYSTORE")
    signingConfigs {
        if (keystorePath != null && file(keystorePath).isFile) {
            create("official") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("MDM_STORE_PASS")
                keyAlias = System.getenv("MDM_KEY_ALIAS") ?: "masterdm"
                keyPassword = System.getenv("MDM_KEY_PASS") ?: System.getenv("MDM_STORE_PASS")
            }
        }
    }

    buildTypes {
        debug {
            signingConfigs.findByName("official")?.let { signingConfig = it }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("official")?.let { signingConfig = it }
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
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.webkit:webkit:1.11.0")
    // Python 3.12 + ffmpeg + QuickJS for yt-dlp and gallery-dl (GPL-3.0, github.com/yausername/youtubedl-android)
    implementation("io.github.junkfood02.youtubedl-android:library:0.18.1")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:0.18.1")
}
