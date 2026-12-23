import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val c17LocalSigning = Properties().apply {
    val local = rootProject.file("../signing/signing.properties")
    if (local.isFile) local.inputStream().use { load(it) }
}
val c17StoreFile = providers.environmentVariable("C17_SIGNING_STORE_FILE").orNull
    ?: c17LocalSigning.getProperty("storeFile")?.let { rootProject.file("../signing").resolve(it).path }
val c17StorePassword = providers.environmentVariable("C17_SIGNING_STORE_PASSWORD").orNull
    ?: c17LocalSigning.getProperty("storePassword")
val c17KeyAlias = providers.environmentVariable("C17_SIGNING_KEY_ALIAS").orNull
    ?: c17LocalSigning.getProperty("keyAlias")
val c17KeyPassword = providers.environmentVariable("C17_SIGNING_KEY_PASSWORD").orNull
    ?: c17LocalSigning.getProperty("keyPassword")
val hasC17Signing = listOf(c17StoreFile, c17StorePassword, c17KeyAlias, c17KeyPassword).all { !it.isNullOrBlank() }

android {
    namespace = "com.c17.window.workshop"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.c17.window.workshop"
        minSdk = 35
        targetSdk = 37
        //noinspection HighAppVersionCode
        versionCode = 2026122402
        versionName = "1.0"

        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    signingConfigs {
        if (hasC17Signing) {
            create("release") {
                storeFile = file(c17StoreFile!!)
                storePassword = c17StorePassword
                keyAlias = c17KeyAlias
                keyPassword = c17KeyPassword
                enableV2Signing = true
                enableV3Signing = true
                enableV4Signing = true
            }
        }
    }

    buildTypes {
        release {
            if (hasC17Signing) signingConfig = signingConfigs.getByName("release")
            optimization {
                enable = true
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    packaging {
        dex {
            useLegacyPackaging = true
        }
        resources {
            merges += "META-INF/xposed/*"
        }
    }
}

androidComponents {
    onVariants(selector().all()) { variant ->
        val suffix = if (variant.buildType == "debug") "-Debug" else ""
        variant.outputs.forEach { output ->
            output.outputFileName.set(
                output.versionName.map { version -> "C17WindowWorkshop-v$version$suffix.apk" },
            )
        }
    }
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.serialization.json)
    compileOnly(libs.libxposed.api)
    implementation(libs.dexkit)
    implementation(libs.libxposed.service)
    implementation(libs.miuix.blur)
    implementation(libs.miuix.glass)
    implementation(libs.miuix.glass.icons)
    implementation(libs.miuix.nav)
    implementation(libs.miuix.preference)
    implementation(libs.miuix.ui)
    testImplementation(libs.junit)
}
