package io.github.michelelopsdev.openmutantrebirth.content

actual fun readResourceText(name: String): String {
    val stream = SupportedGame::class.java.getResourceAsStream("/$name")
        ?: error("Risorsa mancante: $name")
    return stream.use { it.readBytes().decodeToString() }
}
