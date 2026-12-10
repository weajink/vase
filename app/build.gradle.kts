import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.vase.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.vase.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    // One fixed key for every build, so a new APK installs over the old one and keeps your data.
    // GitHub Actions restores it from the VASE_KEYSTORE_BASE64 secret into VASE_KEYSTORE;
    // locally, without that variable, the usual debug key is used (the same key, if you set it up that way).
    val ciKeystore = System.getenv("VASE_KEYSTORE")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (ciKeystore != null) {
            create("vase") {
                storeFile = ciKeystore
                storePassword = System.getenv("VASE_KEYSTORE_PASSWORD") ?: "android"
                keyAlias = System.getenv("VASE_KEY_ALIAS") ?: "androiddebugkey"
                keyPassword = System.getenv("VASE_KEY_PASSWORD") ?: "android"
            }
        }
    }

    buildTypes {
        release {
            // Release builds are much faster than debug ones (R8 + compiled Compose).
            signingConfig = signingConfigs.findByName("vase") ?: signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.04.00")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    // Installs Compose's baseline profiles, so the app is fast from the first launch.
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
