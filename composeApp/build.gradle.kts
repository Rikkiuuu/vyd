import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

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
        versionCode = 1
        versionName = "0.0.1-Testing"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        // yt-dlp's Python and ffmpeg ship as native libraries that must be extracted.
        jniLibs { useLegacyPackaging = true }
    }

    // One smaller APK per CPU type, plus a universal one.
    splits {
        abi {
            isEnable = true
            reset()
            include("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
            isUniversalApk = true
        }
    }

    buildTypes {
        release { isMinifyEnabled = false }
    }
}
