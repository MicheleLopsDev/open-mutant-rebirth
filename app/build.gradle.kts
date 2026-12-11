// Punto di ingresso Android: contiene solo l'Activity, l'interfaccia sta in :shared-ui.
// Con AGP 9 il supporto a Kotlin è già incluso, quindi non serve il plugin kotlin-android.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "io.github.michelelopsdev.openmutantrebirth"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "io.github.michelelopsdev.openmutantrebirth"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 2
        versionName = "0.2.0-test"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":shared-ui"))
    implementation(libs.androidx.activity.compose)
}
