package io.github.michelelopsdev.openmutantrebirth.content

import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Properties

actual fun writeFile(path: String, content: ByteArray) {
    val target = File(path)
    target.parentFile?.mkdirs()
    val temporary = File("$path.tmp")
    temporary.writeBytes(content)
    // Su Windows renameTo fallisce se il file di destinazione esiste già: va cancellato prima.
    // java.nio.file.Files.move farebbe tutto in un colpo, ma su Android esiste solo dalla API 26.
    if (!temporary.renameTo(target)) {
        target.delete()
        check(temporary.renameTo(target)) { "Impossibile scrivere $path" }
    }
}

actual fun fileExists(path: String): Boolean = File(path).isFile

actual fun deleteFile(path: String) {
    File(path).delete()
}

actual fun fileNames(folder: String): List<String> =
    File(folder).listFiles()?.filter { it.isFile }?.map { it.name }?.sorted() ?: emptyList()

actual fun readFile(path: String): ByteArray? = File(path).takeIf { it.isFile }?.readBytes()

actual fun readSettings(path: String): Map<String, String> {
    val file = File(path)
    if (!file.isFile) return emptyMap()
    val properties = Properties()
    file.inputStream().use { properties.load(it) }
    return properties.stringPropertyNames().associateWith { properties.getProperty(it) }
}

actual fun writeSettings(path: String, settings: Map<String, String>) {
    val properties = Properties()
    properties.putAll(settings)
    val output = ByteArrayOutputStream()
    properties.store(output, null)
    writeFile(path, output.toByteArray())
}

// java.time.LocalDate su Android esiste solo dalla API 26: SimpleDateFormat va bene ovunque.
actual fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
