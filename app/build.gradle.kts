plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.tvplayerbg.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.tvplayerbg.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.5.3"
        versionCode = 14
        vectorDrawables.useSupportLibrary = true
        ndk {
            // Physical phones, Android TV boxes and the x86_64 emulator used for testing.
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    androidResources {
        localeFilters += listOf("bg", "en")
    }

    signingConfigs {
        create("release") {
            storeFile = file("keystore/tvplayerbg-release.jks")
            storePassword = "tvplayerbg2026"
            keyAlias = "tvplayerbg"
            keyPassword = "tvplayerbg2026"
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("release")
            isDebuggable = false
            isMinifyEnabled = false
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
            isShrinkResources = false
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
        // Compress the large libmpv/FFmpeg native libraries inside the universal APK (extracted on install).
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += listOf(
                "META-INF/AL2.0", "META-INF/LGPL2.1", "META-INF/*.kotlin_module",
                "META-INF/DEPENDENCIES", "META-INF/LICENSE", "META-INF/LICENSE.txt",
                "META-INF/NOTICE", "META-INF/NOTICE.txt", "META-INF/*.version",
                "DebugProbesKt.bin", "kotlin-tooling-metadata.json"
            )
        }
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.09.00")
    // 1.8.0 matches the bundled FFmpeg audio + dav1d AV1 decoder extension AARs.
    val media3 = "1.8.0"

    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.19.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-decoder:$media3")
    implementation("androidx.media3:media3-exoplayer-hls:$media3")
    implementation("androidx.media3:media3-exoplayer-dash:$media3")
    implementation("androidx.media3:media3-exoplayer-rtsp:$media3")
    implementation("androidx.media3:media3-datasource-okhttp:$media3")
    implementation("androidx.media3:media3-ui:$media3")

    // Software decoders for ExoPlayer: FFmpeg audio (AC-3 / E-AC-3 / DTS / TrueHD / MP2...) and
    // dav1d AV1 video. HEVC/H.265 4K stays on the device's hardware MediaCodec decoder.
    implementation(files("libs/lib-decoder-ffmpeg-release.aar"))
    implementation(files("libs/lib-decoder-av1-release.aar"))

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")

    // libmpv fallback engine: FFmpeg software/hardware decoding for 4K HEVC 10-bit, AV1, VP9 and
    // AC-3/E-AC-3/DTS audio that ExoPlayer cannot decode on a given TV box.
    implementation("io.github.abdallahmehiz:mpv-android-lib:0.1.12")
}
