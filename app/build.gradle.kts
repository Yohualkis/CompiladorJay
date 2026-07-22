plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

android {
    namespace = "edu.ucne.compiladorjay"
    compileSdk = 36

    defaultConfig {
        applicationId = "edu.ucne.compiladorjay"
        minSdk = 26
        targetSdk = 36

        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    // --------------------------
    // Compose BOM
    // --------------------------
    implementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(platform(libs.androidx.compose.bom))

    // --------------------------
    // AndroidX
    // --------------------------
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    // --------------------------
    // Compose
    // --------------------------
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material.icons)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    androidTestImplementation(libs.androidx.compose.ui.test.junit4)

    // --------------------------
    // Navigation
    // --------------------------
    implementation(libs.androidx.navigation.compose)

    // --------------------------
    // Room
    // --------------------------
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)

    ksp(libs.androidx.room.compiler)

    // --------------------------
    // Retrofit
    // --------------------------
    implementation(libs.retrofit)
    implementation(libs.retrofit.moshi)

    // --------------------------
    // Moshi
    // --------------------------
    implementation(libs.moshi)
    implementation(libs.moshi.kotlin)

    ksp(libs.moshi.codegen)

    // --------------------------
    // OkHttp
    // --------------------------
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)

    // --------------------------
    // Coil
    // --------------------------
    implementation(libs.coil.compose)

    // --------------------------
    // DataStore
    // --------------------------
    implementation(libs.androidx.datastore.preferences)

    // --------------------------
    // Coroutines
    // --------------------------
    implementation(libs.kotlinx.coroutines.core)

    // --------------------------
    // Serialization
    // --------------------------
    implementation(libs.kotlinx.serialization.json)

    // --------------------------
    // Hilt
    // --------------------------
    implementation(libs.hilt.android)
    implementation(libs.androidx.hilt.navigation.compose)

    ksp(libs.hilt.compiler)

    // --------------------------
    // Tests
    // --------------------------
    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}