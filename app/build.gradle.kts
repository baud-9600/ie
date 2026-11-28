import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// `-Pdemo` builds the offline demo: invented entities, no Home Assistant, a second app id so
// it installs beside the real app. `-Pdemo` is the only switch; nothing changes without it.
val demo = providers.gradleProperty("demo").isPresent

android {
    namespace = "de.asdfghasdfgh.ie"
    compileSdk = 36

    defaultConfig {
        applicationId = "de.asdfghasdfgh.ie"
        // The Kompakt runs Android 12 (API 31).
        minSdk = 30
        targetSdk = 31
        // versionCode packs the release tag: major * 10_000_000 + minor * 10_000 + patch.
        // v0.1.0 -> 10000.
        versionCode = 10_000
        versionName = "0.1.0"

        buildConfigField("boolean", "DEMO", demo.toString())
        if (demo) applicationIdSuffix = ".demo"
    }

    // A keystore in signing/ signs every build type when it is present, so a later update can
    // never hit INSTALL_FAILED_UPDATE_INCOMPATIBLE. It is gitignored and there is no fallback:
    // a fresh clone builds an unsigned release APK, which will not install anywhere.
    val signingPropertiesFile = rootProject.file("signing/signing.properties")
    val realSigningConfig = if (signingPropertiesFile.isFile) {
        val signingProperties = Properties().apply {
            signingPropertiesFile.inputStream().use(::load)
        }
        signingConfigs.create("real") {
            storeFile = rootProject.file("signing/signing.keystore")
            storePassword = signingProperties.getProperty("STORE_PASSWORD")
            keyAlias = signingProperties.getProperty("KEY_ALIAS")
            keyPassword = signingProperties.getProperty("KEY_PASSWORD")
        }
    } else {
        null
    }

    buildTypes {
        getByName("debug") {
            isMinifyEnabled = false
            realSigningConfig?.let { signingConfig = it }
        }
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            realSigningConfig?.let { signingConfig = it }

            // A build in two places must have the same contents: no git revision stamped
            // into META-INF by a working copy that has no .git.
            vcsInfo {
                include = false
            }
        }
    }

    lint {
        disable += "ExpiredTargetSdkVersion"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets {
        named("main") { kotlin.srcDir("src/main/kotlin") }
        named("test") { kotlin.srcDir("src/test/kotlin") }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.mmd)
    implementation(libs.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
