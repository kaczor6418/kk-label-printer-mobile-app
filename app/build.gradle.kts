import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.kk.labelprinter"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.kk.labelprinter"
        minSdk = 26
        targetSdk = 35
        versionCode = System.getenv("KK_VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = System.getenv("KK_VERSION_NAME")?.takeIf(String::isNotBlank) ?: "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            val keystorePropsFile = rootProject.file("keystore.properties")
            val keystoreProps = Properties().apply {
                if (keystorePropsFile.isFile) {
                    keystorePropsFile.inputStream().use(::load)
                }
            }
            val envStoreFile = System.getenv("KK_RELEASE_STORE_FILE")?.takeIf(String::isNotBlank)
            val propStoreFile = keystoreProps.getProperty("storeFile")?.takeIf(String::isNotBlank)
            val resolvedStorePath = envStoreFile ?: propStoreFile
            val resolvedStoreFile = resolvedStorePath?.let { rootProject.file(it) }?.takeIf { it.isFile }
                ?: file("kk-release.keystore").takeIf { it.isFile }

            if (resolvedStoreFile != null) {
                storeFile = resolvedStoreFile
                storePassword = System.getenv("KK_RELEASE_STORE_PASSWORD")
                    ?: keystoreProps.getProperty("storePassword")
                    ?: "kklabelprinter-local"
                keyAlias = System.getenv("KK_RELEASE_KEY_ALIAS")
                    ?: keystoreProps.getProperty("keyAlias")
                    ?: "kklabelprinter"
                keyPassword = System.getenv("KK_RELEASE_KEY_PASSWORD")
                    ?: keystoreProps.getProperty("keyPassword")
                    ?: "kklabelprinter-local"
            } else if (System.getenv("KK_REQUIRE_RELEASE_SIGNING") == "true") {
                throw GradleException(
                    "Release signing is required (KK_REQUIRE_RELEASE_SIGNING=true), " +
                        "but KK_RELEASE_STORE_FILE / keystore.properties was not found."
                )
            } else {
                logger.warn(
                    "KK Label Printer: keystore.properties / KK_RELEASE_STORE_FILE not found; " +
                        "falling back to debug signing config for release APK."
                )
                initWith(signingConfigs.getByName("debug"))
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
    }
}

dependencies {
    implementation(project(":niimbot-protocol"))
    implementation(project(":label-engine"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.usb.serial.android)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
}
