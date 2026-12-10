package io.github.michelelopsdev.openmutantrebirth.content

import io.github.michelelopsdev.openmutantrebirth.engine.GameFiles
import java.io.File

// Legge in memoria tutti i file di una cartella del PC, senza entrare nelle sottocartelle.
// Sta qui e non in :desktop perché serve anche a :tools-extractor.
fun readGameFolder(folder: File): GameFiles {
    val files = GameFiles()
    val entries = folder.listFiles() ?: return files
    for (entry in entries.filter { it.isFile }) {
        files.write(entry.name, entry.readBytes())
    }
    return files
}
