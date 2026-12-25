plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val zenoApplicationId = providers.gradleProperty("zenoApplicationId").orNull ?: "com.heygemini.wakeword"
val zenoAbi = providers.gradleProperty("zenoAbi").orNull ?: "arm64-v8a"
val zenoVersionCode = (providers.gradleProperty("zenoVersionCode").orNull ?: "2").toInt()
val installedVersionRaw = providers.environmentVariable("ZENO_INSTALLED_VERSION_CODE").orNull
val installedVersionCode = installedVersionRaw?.toIntOrNull()
require(zenoApplicationId == "com.heygemini.wakeword") { "This checkout must update com.heygemini.wakeword; a different applicationId would not preserve the owner's clips." }
require(zenoVersionCode > 0) { "zenoVersionCode must be positive" }
require(installedVersionRaw.isNullOrBlank() || (installedVersionCode != null && installedVersionCode > 0)) { "ZENO_INSTALLED_VERSION_CODE must be a positive integer" }
if (installedVersionCode != null) require(zenoVersionCode >= installedVersionCode) { "zenoVersionCode $zenoVersionCode would downgrade installed version $installedVersionCode" }

android {
    namespace = "com.zeno.assistant"
    compileSdk = 34
    buildToolsVersion = "34.0.0"

    defaultConfig {
        applicationId = zenoApplicationId
        minSdk = 26
        targetSdk = 34
        versionCode = zenoVersionCode
        versionName = "0.1.0"
        ndk {
            abiFilters += zenoAbi
        }
    }

    buildFeatures {
        buildConfig = true
    }

    androidResources {
        noCompress += listOf("onnx", "ort", "tflite")
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    signingConfigs {
        val configuredKeystore = providers.environmentVariable("ZENO_KEYSTORE_FILE").orNull
        val configuredStorePassword = providers.environmentVariable("ZENO_KEYSTORE_PASSWORD").orNull
        val configuredKeyAlias = providers.environmentVariable("ZENO_KEY_ALIAS").orNull
        val configuredKeyPassword = providers.environmentVariable("ZENO_KEY_PASSWORD").orNull
        if (listOf(configuredKeystore, configuredStorePassword, configuredKeyAlias, configuredKeyPassword).all { !it.isNullOrBlank() }) {
            create("zenoRelease") {
                storeFile = file(configuredKeystore!!)
                storePassword = configuredStorePassword!!
                keyAlias = configuredKeyAlias!!
                keyPassword = configuredKeyPassword!!
            }
        }
    }

    buildTypes {
        debug {
            val suffix = providers.gradleProperty("zenoDebugSuffix").orNull
            require(suffix.isNullOrBlank()) { "A debug suffix would create a separate app and cannot update the owner's installation." }
            versionNameSuffix = "-debug"
            if (signingConfigs.findByName("zenoRelease") != null) {
                signingConfig = signingConfigs.getByName("zenoRelease")
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (signingConfigs.findByName("zenoRelease") != null) {
                signingConfig = signingConfigs.getByName("zenoRelease")
            }
        }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
    }
}

dependencies {
    implementation(project(":core"))
    testImplementation("junit:junit:4.13.2")
}
