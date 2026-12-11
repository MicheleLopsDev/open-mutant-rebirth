package io.github.michelelopsdev.openmutantrebirth.content

// Le operazioni sui file che servono alla libreria. I percorsi usano "/" anche su Windows.

// Crea le cartelle mancanti. Scrive prima su un file temporaneo e poi lo rinomina,
// così un'interruzione a metà non lascia mai un file incompleto al posto di quello buono.
expect fun writeFile(path: String, content: ByteArray)

expect fun fileExists(path: String): Boolean

expect fun deleteFile(path: String)

// I nomi dei file (non delle cartelle) nella cartella; vuoto se la cartella non c'è.
expect fun fileNames(folder: String): List<String>

// Il contenuto del file, o null se non c'è.
expect fun readFile(path: String): ByteArray?

// Le impostazioni sono coppie chiave-valore in un file Properties, come in Z-Machine Rebirth.
expect fun readSettings(path: String): Map<String, String>

expect fun writeSettings(path: String, settings: Map<String, String>)

// La data di oggi nel formato 2026-12-10.
expect fun today(): String
