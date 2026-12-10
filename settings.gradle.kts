rootProject.name = "open-mutant-rebirth"

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    // Scarica da solo il JDK richiesto da un modulo, se sul PC manca.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

include(":core-vm")
include(":shared-ui")
include(":app-desktop")
include(":app-android")
include(":tools")
