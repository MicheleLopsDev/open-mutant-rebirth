package io.github.michelelopsdev.openmutantrebirth.engine

// I file del gioco tenuti in memoria. È il Directory di metal-mutant-web (engine/files.js), portato in Kotlin.
// I nomi si salvano in maiuscolo, come in MS-DOS: "main.io" e "MAIN.IO" sono lo stesso file.
class GameFiles {
    private val files = mutableMapOf<String, ByteArray>()

    // Chiamato a ogni file scritto o cancellato (contenuto null): la finestra lo usa per tenere i salvataggi.
    var onChange: ((name: String, content: ByteArray?) -> Unit)? = null

    fun write(name: String, content: ByteArray) {
        // Si tiene una copia, così chi ha passato l'array può cambiarlo senza toccare il file.
        files[name.uppercase()] = content.copyOf()
        onChange?.invoke(name.uppercase(), content.copyOf())
    }

    fun read(name: String): ByteArray? = files[name.uppercase()]

    fun has(name: String): Boolean = files.containsKey(name.uppercase())

    fun names(): List<String> = files.keys.sorted()

    fun remove(name: String) {
        files.remove(name.uppercase())
        onChange?.invoke(name.uppercase(), null)
    }

    fun copy(): GameFiles {
        val copy = GameFiles()
        for ((name, content) in files) copy.write(name, content)
        return copy
    }
}
