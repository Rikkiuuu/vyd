import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

val vydVersion = "0.1.1-Testing"

// APK files come out as Vyd-<version>-<cpu>-<type>.apk
base { archivesName.set("Vyd-$vydVersion") }

kotlin {
    androidTarget {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    // Desktop comes later: add jvm("desktop") here plus a desktopMain source set
    // with its own DownloadEngine that runs the yt-dlp binary.

    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.animation)
            implementation(compose.ui)
            implementation(libs.compose.material3)
            implementation(libs.compose.icons.core)
            implementation(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.androidx.media3.exoplayer)
            implementation(libs.androidx.media3.ui)
            implementation(libs.youtubedl.library)
            implementation(libs.youtubedl.ffmpeg)
        }
    }
}

android {
    namespace = "com.rikkiuuu.vyd"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.rikkiuuu.vyd"
        minSdk = 29 // MediaStore saving without storage permissions
        targetSdk = 36
        versionCode = 3
        versionName = vydVersion
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        // yt-dlp's Python and ffmpeg ship as native libraries that must be extracted.
        jniLibs { useLegacyPackaging = true }
    }

    // yt-dlp's Python and ffmpeg are native code for each CPU type, which is most of the app's size.
    // So build one APK per CPU type and no universal one. Nearly every phone from the last few
    // years is arm64-v8a. armeabi-v7a is for old 32-bit phones, x86_64 for emulators.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = false
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}
