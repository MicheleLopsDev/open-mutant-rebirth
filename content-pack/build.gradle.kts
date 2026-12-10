import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Riconoscimento dei file del gioco e, più avanti, pacchetti di traduzione.
// Kotlin puro: niente dipendenze da Android, così gira sul PC e sul telefono.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
}

kotlin {
    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    android {
        namespace = "io.github.michelelopsdev.openmutantrebirth.content"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":engine-alis"))
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}
