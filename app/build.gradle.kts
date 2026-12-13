plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val persistentDebugKeystore = System.getenv("STROBINSKI_DEBUG_KEYSTORE_PATH")
val persistentDebugStorePassword = System.getenv("STROBINSKI_DEBUG_STORE_PASSWORD")
val persistentDebugKeyAlias = System.getenv("STROBINSKI_DEBUG_KEY_ALIAS")
val persistentDebugKeyPassword = System.getenv("STROBINSKI_DEBUG_KEY_PASSWORD")
val buildNumber = providers.gradleProperty("buildNumber").orNull?.toIntOrNull() ?: 0
val appVersion = "0.1.0"

android {
    signingConfigs {
        if (!persistentDebugKeystore.isNullOrBlank()) {
            create("persistentDebug") {
                storeFile = file(persistentDebugKeystore)
                storePassword = persistentDebugStorePassword ?: "android"
                keyAlias = persistentDebugKeyAlias ?: "androiddebugkey"
                keyPassword = persistentDebugKeyPassword ?: "android"
            }
        }
    }

    namespace = "com.mamefan1945.strobinski"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.mamefan1945.strobinski"
        minSdk = 26
        targetSdk = 36
        versionCode = buildNumber.takeIf { it > 0 } ?: 1
        versionName = if (buildNumber > 0) "$appVersion (build $buildNumber)" else "$appVersion (local)"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            if (!persistentDebugKeystore.isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("persistentDebug")
            }
        }
        release {
            isMinifyEnabled = false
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

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.12.00"))
    implementation("androidx.activity:activity-compose:1.12.1")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
