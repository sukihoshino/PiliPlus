import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val mpvArchives = listOf(
    Triple(
        "default-arm64-v8a.jar",
        "https://github.com/My-Responsitories/libmpv-android-video-build/releases/download/20260906/default-arm64-v8a.jar",
        "98df6410375cc7a4be7e6eff56f9ccd88fa52678973cc23bcf7e934ab8c8682d",
    ),
    Triple(
        "default-armeabi-v7a.jar",
        "https://github.com/My-Responsitories/libmpv-android-video-build/releases/download/20260906/default-armeabi-v7a.jar",
        "75ba2199848cd6224817320ddfabb7d7ea48fb4cfb1721b0090043d5a8a38602",
    ),
    Triple(
        "default-x86_64.jar",
        "https://github.com/My-Responsitories/libmpv-android-video-build/releases/download/20260906/default-x86_64.jar",
        "1caa6198de22808bd7f10fcff2923f5eb174cc42ef24569aeafb98c6597457a4",
    ),
)
val mpvArchiveDirectory = layout.buildDirectory.dir("mpv-android-libs")
val mpvJniDirectory = layout.buildDirectory.dir("generated/mpv-jniLibs")
val downloadMpvAndroidLibraries = tasks.register("downloadMpvAndroidLibraries") {
    outputs.dir(mpvArchiveDirectory)
    outputs.dir(mpvJniDirectory)
    doLast {
        val archiveDir = mpvArchiveDirectory.get().asFile.apply { mkdirs() }
        val jniRoot = mpvJniDirectory.get().asFile.apply {
            deleteRecursively()
            mkdirs()
        }
        mpvArchives.forEach { (name, url, expectedSha256) ->
            val archive = archiveDir.resolve(name)
            if (archive.exists()) {
                val actual = MessageDigest.getInstance("SHA-256")
                    .digest(archive.readBytes())
                    .joinToString("") { "%02x".format(it) }
                if (actual != expectedSha256) archive.delete()
            }
            if (!archive.exists()) {
                val temporary = archiveDir.resolve("$name.download")
                URL(url).openStream().use { input ->
                    temporary.outputStream().use { output -> input.copyTo(output) }
                }
                val actual = MessageDigest.getInstance("SHA-256")
                    .digest(temporary.readBytes())
                    .joinToString("") { "%02x".format(it) }
                check(actual == expectedSha256) { "MPV checksum mismatch: $name" }
                check(temporary.renameTo(archive)) { "Unable to install MPV archive: $name" }
            }

            val abi = name.removePrefix("default-").removeSuffix(".jar")
            val abiDir = jniRoot.resolve(abi).apply { mkdirs() }
            var extractedNativeLibrary = false
            ZipInputStream(archive.inputStream().buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (!entry.isDirectory && entry.name.endsWith(".so")) {
                        val target = abiDir.resolve(entry.name.substringAfterLast('/'))
                        target.outputStream().use { output -> zip.copyTo(output) }
                        extractedNativeLibrary = true
                    }
                    zip.closeEntry()
                }
            }
            check(extractedNativeLibrary) { "MPV archive contains no native libraries: $name" }
        }
    }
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
    ndkVersion = "28.2.13676358"

    defaultConfig {
        applicationId = "dev.sukihoshino.piliplus.miuix"
        // Android 15 (API 35) is the minimum supported OS.
        minSdk = 35
        targetSdk = 37
        versionCode = 69
        versionName = "0.3.66"
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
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

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    sourceSets.getByName("main").jniLibs.srcDir(mpvJniDirectory.get().asFile)
}

tasks.matching { it.name == "preBuild" }.configureEach {
    dependsOn(downloadMpvAndroidLibraries)
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

dependencies {
    implementation(fileTree("build/mpv-android-libs") { include("*.jar") })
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
