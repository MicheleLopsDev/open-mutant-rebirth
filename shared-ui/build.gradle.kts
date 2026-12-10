import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Interfaccia condivisa tra l'app Android e la versione PC.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    android {
        namespace = "io.github.michelelopsdev.openmutant.ui"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":core-vm"))
            // api perché App() è una funzione @Composable usata dalle app
            api(libs.compose.runtime)
            implementation(libs.compose.foundation)
        }
    }
}
