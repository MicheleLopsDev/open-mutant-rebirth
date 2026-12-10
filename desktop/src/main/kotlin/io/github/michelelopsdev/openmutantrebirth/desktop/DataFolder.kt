package io.github.michelelopsdev.openmutantrebirth.desktop

import java.io.File

// I dati stanno nella cartella dell'utente e non accanto al programma:
// aggiornando la versione, il gioco installato e i salvataggi restano.
fun dataFolder(): String {
    val os = System.getProperty("os.name").lowercase()
    val home = System.getProperty("user.home")
    val folder = when {
        os.contains("win") -> File(System.getenv("APPDATA") ?: home, "OpenMutantRebirth")
        os.contains("mac") -> File(home, "Library/Application Support/OpenMutantRebirth")
        else -> File(System.getenv("XDG_DATA_HOME") ?: "$home/.local/share", "open-mutant-rebirth")
    }
    folder.mkdirs()
    // Il resto del codice usa "/" anche su Windows, come in Z-Machine Rebirth.
    return folder.path.replace('\\', '/')
}
