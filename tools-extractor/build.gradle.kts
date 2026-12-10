import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

// Strumenti da riga di comando per il PC: verifica dei file e confronto con il motore di riferimento.
plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":engine-alis"))
    implementation(project(":content-pack"))
    testImplementation(libs.kotlin.test)
}

application {
    mainClass.set("io.github.michelelopsdev.openmutantrebirth.extractor.MainKt")
}

tasks.named<JavaExec>("run") {
    // I percorsi passati con --args si leggono dalla cartella del progetto, non da quella del modulo.
    workingDir = rootDir
    // Lanciato da Gradle su Windows, senza queste opzioni l'output perde le lettere accentate.
    jvmArgs("-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8")
}

// Il confronto con il riferimento legge la cartella delle immagini da local.properties, che non va su git.
tasks.named<Test>("test") {
    val localProperties = rootProject.file("local.properties")
    if (localProperties.exists()) {
        val properties = Properties()
        localProperties.inputStream().use { properties.load(it) }
        properties.getProperty("omr.reference.dir")?.let { path ->
            systemProperty("omr.reference.dir", rootProject.file(path).absolutePath)
        }
    }
}
