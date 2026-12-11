import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

// Punto di ingresso per il PC: contiene solo la finestra, l'interfaccia sta in :shared-ui.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

// Quella mostrata nel titolo della finestra; jpackage vuole solo numeri, quindi il pacchetto usa packageVersion.
val appVersion = "0.1.0-test"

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
        jvmArgs("-Domr.version=$appVersion")
        // jpackage non c'è nel Java di Android Studio: il pacchetto si fa con Temurin 21 (LTS), come in Z-Machine
        // Rebirth, che Gradle trova sul PC o scarica da solo.
        javaHome = javaToolchains.launcherFor {
            languageVersion.set(JavaLanguageVersion.of(21))
            vendor.set(JvmVendorSpec.ADOPTIUM)
        }.get().metadata.installationPath.asFile.absolutePath

        nativeDistributions {
            packageName = "Open Mutant Rebirth"
            packageVersion = "0.1.0"
            description = "Motore ALIS per giocare la propria copia di Metal Mutant"
            vendor = "MicheleLopsDev"
            licenseFile.set(rootProject.file("LICENSE"))
            // Il runtime incluso contiene solo i moduli Java che servono (java.desktop ha anche javax.sound).
            modules("java.desktop", "java.instrument", "jdk.unsupported")
            windows {
                iconFile.set(project.file("icons/icon.ico"))
            }
        }
    }
}

// Lo zip portabile per GitHub: la cartella del programma con Java dentro, da scompattare e lanciare.
tasks.register<Zip>("packageZip") {
    dependsOn("createDistributable")
    from(layout.buildDirectory.dir("compose/binaries/main/app"))
    archiveFileName.set("open-mutant-rebirth-$appVersion-windows.zip")
    destinationDirectory.set(layout.buildDirectory.dir("dist"))
}
