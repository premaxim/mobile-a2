import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// API-Key und Einstellungen aus der .env im Projektordner lesen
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
        versionCode = 1
        versionName = "0.1"

        buildConfigField("String", "GEMINI_API_KEY", "\"${env.getProperty("GEMINI_API_KEY", "")}\"")
        buildConfigField("String", "GEMINI_BASE_URL", "\"${env.getProperty("GEMINI_BASE_URL", "https://generativelanguage.googleapis.com/v1beta/openai/")}\"")
        buildConfigField("String", "GEMINI_MODEL", "\"${env.getProperty("GEMINI_MODEL", "gemini-flash-lite-latest")}\"")
        buildConfigField("String", "SERVER_URL", "\"${env.getProperty("SERVER_URL", "http://10.0.2.2:8000")}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
    debugImplementation(libs.androidx.compose.ui.tooling)
}
