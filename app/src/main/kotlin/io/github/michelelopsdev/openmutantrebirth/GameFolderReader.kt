package io.github.michelelopsdev.openmutantrebirth

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import io.github.michelelopsdev.openmutantrebirth.engine.GameFiles

// Legge in memoria tutti i file della cartella scelta con il selettore di sistema (Storage Access Framework),
// senza entrare nelle sottocartelle: come readGameFolder sul PC. Il controllo delle impronte lo fa GameInstaller.
fun readGameFolder(contentResolver: ContentResolver, treeUri: Uri): GameFiles {
    val files = GameFiles()
    val folderId = DocumentsContract.getTreeDocumentId(treeUri)
    val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, folderId)
    val columns = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
    )
    contentResolver.query(children, columns, null, null, null)?.use { cursor ->
        while (cursor.moveToNext()) {
            if (cursor.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR) continue
            val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(0))
            val content = contentResolver.openInputStream(fileUri)?.use { it.readBytes() } ?: continue
            files.write(cursor.getString(1), content)
        }
    }
    return files
}
