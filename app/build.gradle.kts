plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.secrets)
}

android {
    namespace = "com.example.viavox"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.socrateslever.viavox"
        minSdk = 26
        targetSdk = 35
        // CI passes an always-increasing code so every published APK is
        // offered by the in-app updater; local builds keep the fixed one.
        versionCode = providers.gradleProperty("viavoxVersionCode").orNull
            ?.toIntOrNull() ?: 41
        versionName = "0.12.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    // CI explicitly supplies its cached development keystore.
    // Local Android Studio builds continue to use their usual debug keystore.
    signingConfigs {
        getByName("debug") {
            providers.gradleProperty("viavoxDebugKeystore").orNull?.let { path ->
                val keyFile = file(path)
                require(keyFile.isFile) { "ViaVox debug keystore not found: $path" }
                storeFile = keyFile
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        release {
            // Internal App Sharing / internal testing builds may reuse the
            // persistent development key when CI asks for it explicitly.
            // A public Play release must use a real upload key instead.
            if (providers.gradleProperty("viavoxReleaseWithDebugKey").orNull == "true") {
                signingConfig = signingConfigs.getByName("debug")
            }
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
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
        buildConfig = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

secrets {
    propertiesFileName = ".env"
    defaultPropertiesFileName = ".env.example"
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation("androidx.car.app:app:1.4.0")
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    // implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    // implementation(libs.okhttp.logging)
    // implementation(libs.maplibre.android)
    implementation(libs.play.services.location)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.org.json)

    // debugImplementation(libs.androidx.compose.ui.tooling)
}
