import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

// Punto di ingresso per il PC: contiene solo la finestra, l'interfaccia sta in :shared-ui.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":shared-ui"))
    implementation(project(":content-pack"))
    implementation(compose.desktop.currentOs)
    testImplementation(libs.kotlin.test)
    // Le schermate della finestra si fanno con il test di Compose: il controllo dello schermo non vede un programma
    // lanciato da Gradle.
    testImplementation(compose.desktop.uiTestJUnit4)
}

// Come in :tools-extractor, la cartella del gioco si legge da local.properties: senza, il test non fa nulla.
tasks.test {
    val localProperties = rootProject.file("local.properties")
    if (localProperties.exists()) {
        val properties = Properties()
        localProperties.inputStream().use { properties.load(it) }
        properties.getProperty("omr.game.dir")?.let { path -> systemProperty("omr.game.dir", rootProject.file(path).absolutePath) }
    }
    systemProperty("omr.build.dir", rootProject.layout.buildDirectory.get().asFile.absolutePath)
}

compose.desktop {
    application {
        mainClass = "io.github.michelelopsdev.openmutantrebirth.desktop.MainKt"
    }
}
