import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
}

// Nur die Server-Adresse aus der .env lesen, kein Schlüssel gelangt in die App
val env = Properties().apply {
    val datei = rootProject.file("../.env")
    if (datei.exists()) datei.inputStream().use { load(it) }
}

android {
    namespace = "de.hs.stoerungsmelder"
    compileSdk = 37

    defaultConfig {
        applicationId = "de.hs.stoerungsmelder"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "0.2"

        buildConfigField("String", "SERVER_URL", "\"${env.getProperty("SERVER_URL", "http://10.0.2.2:8000")}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
