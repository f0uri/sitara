plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

import java.util.Properties

// Release signing: environment variables from CI secrets first, then an untracked
// keystore.properties at the repo root for a local release build.
val signingProperties = Properties().apply {
    val propertiesFile = rootProject.file("keystore.properties")
    if (propertiesFile.exists()) propertiesFile.inputStream().use { load(it) }
}

fun signingValue(envName: String, propertyName: String): String? =
    System.getenv(envName) ?: signingProperties.getProperty(propertyName)

val releaseKeystorePath: String? = signingValue("RELEASE_KEYSTORE_PATH", "storeFile")
val releaseStorePassword: String? = signingValue("RELEASE_STORE_PASSWORD", "storePassword")
val releaseKeyAlias: String? = signingValue("RELEASE_KEY_ALIAS", "keyAlias")
val releaseKeyPassword: String? = signingValue("RELEASE_KEY_PASSWORD", "keyPassword")
val hasReleaseSigning: Boolean = releaseKeystorePath != null && releaseStorePassword != null &&
    releaseKeyAlias != null && releaseKeyPassword != null

android {
    namespace = "com.youssef.sitara"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.youssef.sitara"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 14
        versionName = "1.5.2"
        vectorDrawables { useSupportLibrary = true }
        // Arabic is the default UI, English the second. No other locale ships.
        resConfigs("ar", "en")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    // Release signing material is never committed. CI passes the keystore path and the passwords in
    // environment variables taken from repository secrets; a local release build can use an
    // untracked keystore.properties at the repo root instead. With neither, the release build is
    // left unsigned.
    signingConfigs {
        create("release") {
            val path = releaseKeystorePath
            val storePw = releaseStorePassword
            val alias = releaseKeyAlias
            val keyPw = releaseKeyPassword
            if (path != null && storePw != null && alias != null && keyPw != null) {
                storeFile = file(path)
                storePassword = storePw
                keyAlias = alias
                keyPassword = keyPw
            }
        }
    }

    buildTypes {
        debug {
            isDebuggable = true
            isMinifyEnabled = false
        }
        release {
            signingConfig = if (hasReleaseSigning) signingConfigs.getByName("release") else null
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    lint {
        abortOnError = true
        // The catalogue API is a fixed version by design, not an oversight.
        disable += setOf("GradleDependency", "AndroidGradlePluginVersion", "OldTargetApi")
    }

    kotlin {
        jvmToolchain(17)
    }
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

dependencies {
    implementation(libs.core.ktx)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.viewmodel.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.material3)
    implementation(libs.material.icons.extended)
    implementation(libs.ui.tooling.preview)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    implementation(libs.okhttp)

    implementation(libs.coroutines.core)
    implementation(libs.coroutines.android)

    implementation(libs.kotlinx.serialization.json)

    implementation(libs.navigation.compose)

    // The native player: ExoPlayer with HLS, and its surface view for the video.
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.ui)
    implementation(libs.media3.common)

    coreLibraryDesugaring(libs.core.library.desugaring)

    // The tests that gate a release: parsing, filters, the player URL rule. No network.
    testImplementation("junit:junit:4.13.2")
}
