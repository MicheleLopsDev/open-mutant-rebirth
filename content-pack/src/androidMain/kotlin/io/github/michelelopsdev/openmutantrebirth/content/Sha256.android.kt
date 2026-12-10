package io.github.michelelopsdev.openmutantrebirth.content

import java.security.MessageDigest

actual fun sha256Hex(data: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(data)
    return digest.joinToString("") { byte -> "%02x".format(byte) }
}
