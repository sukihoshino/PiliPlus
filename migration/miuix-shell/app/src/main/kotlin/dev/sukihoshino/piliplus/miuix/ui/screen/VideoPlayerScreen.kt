plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val releaseKeystorePath = providers.environmentVariable("ANDROID_KEYSTORE_PATH").orNull
val releaseKeystorePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").orNull
val releaseKeyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").orNull
val releaseKeyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD").orNull
val hasPersistentReleaseSigning = !releaseKeystorePath.isNullOrBlank()

if (hasPersistentReleaseSigning) {
    require(!releaseKeystorePassword.isNullOrBlank()) {
        "ANDROID_KEYSTORE_PASSWORD is required when ANDROID_KEYSTORE_PATH is set."
    }
    require(!releaseKeyAlias.isNullOrBlank()) {
        "ANDROID_KEY_ALIAS is required when ANDROID_KEYSTORE_PATH is set."
    }
    require(!releaseKeyPassword.isNullOrBlank()) {
        "ANDROID_KEY_PASSWORD is required when ANDROID_KEYSTORE_PATH is set."
    }
}

android {
    namespace = "dev.sukihoshino.piliplus.miuix"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "dev.sukihoshino.piliplus.miuix"
        // Android 15 (API 35) is the minimum supported OS.
        minSdk = 35
        targetSdk = 37
        versionCode = 56
        versionName = "0.3.53"
    }

    signingConfigs {
        if (hasPersistentReleaseSigning) {
            create("persistentRelease") {
                storeFile = file(releaseKeystorePath!!)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            // R8 strips unused Compose, Material Icons and Miuix code.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )

            // Use the same private keystore on every CI run once repository secrets are set.
            // This fallback is for local and PR-preview builds only; the CI workflow blocks push/manual builds without private signing secrets.
            signingConfig = if (hasPersistentReleaseSigning) {
                signingConfigs.getByName("persistentRelease")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("io.coil-kt.coil3:coil-compose:3.3.0")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.3.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.media3:media3-exoplayer:1.9.0")
    implementation("androidx.media3:media3-ui:1.9.0")
    implementation("com.google.zxing:core:3.5.3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("top.yukonga.miuix.kmp:miuix-ui-android:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-preference-android:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-blur-android:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-glass-android:0.9.5-rc06")
}
