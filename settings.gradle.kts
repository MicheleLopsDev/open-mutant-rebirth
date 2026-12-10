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

include(":engine-alis")
include(":content-pack")
include(":shared-ui")
include(":app")
include(":tools-extractor")
include(":desktop")
