package mega.privacy.android.data.repository.zipbrowser

import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import mega.privacy.android.data.gateway.ZipDestinationGateway
import mega.privacy.android.domain.qualifier.IoDispatcher
import timber.log.Timber
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Writes files taken out of an archive into the folder the user picked, which may be a plain path
 * or a document tree reached through the storage access framework.
 */
@Singleton
internal class ZipDestinationWriter @Inject constructor(
    private val zipDestinationGateway: ZipDestinationGateway,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    /**
     * @param path the folder's path relative to the destination, with the names the provider gave
     * the folders, because a provider renames a folder whose name a file already has
     * @param takenNames the names in the folder in lower case, see [freeName]
     */
    private class DocumentFolder(
        val document: DocumentFile,
        val path: List<String>,
        val takenNames: MutableSet<String>,
    )

    /**
     * Every look-up in a document tree is a call into another process, and a batch writes many
     * files into the same few folders, so the folders of the destination being written to are
     * remembered with the names already in them.
     */
    private val documentFolders = mutableMapOf<String, DocumentFolder>()
    private var documentFoldersDestination: String? = null
    private val mutex = Mutex()

    /**
     * Copies [source] to [relativePath] inside [destination], creating the folders on the way and
     * reusing the ones already there. A file already at that path is kept and the copy takes the
     * next free name.
     *
     * @param destination a folder path, a file uri or a document tree uri
     * @return the path, relative to [destination], the file was written at
     */
    suspend fun copyFile(source: File, destination: String, relativePath: String): String =
        withContext(ioDispatcher) {
            val segments = relativePath.split('/').filter { it.isNotEmpty() }
            if (segments.isEmpty() || segments.any { it == "." || it == ".." }) {
                throw IllegalArgumentException("Cannot write to $relativePath")
            }
            val folders = segments.dropLast(1)
            val name = segments.last()
            if (destination.startsWith(CONTENT_SCHEME)) {
                mutex.withLock { copyToDocumentTree(source, destination, folders, name) }
            } else {
                mutex.withLock { copyToFolder(source, folderOf(destination), folders, name) }
            }
        }

    /**
     * [name] when nothing directly inside [destination] has it yet, otherwise the next free
     * "name (n)".
     */
    suspend fun freeChildName(destination: String, name: String): String =
        withContext(ioDispatcher) {
            val existing = if (destination.startsWith(CONTENT_SCHEME)) {
                // A new batch starts here, and the tree may have changed since the last one.
                mutex.withLock { documentFolders.clear() }
                zipDestinationGateway.listChildNames(rootDocument(destination))
            } else {
                folderOf(destination).list()?.toList().orEmpty()
            }
            val takenNames = existing.mapTo(mutableSetOf()) { it.lowercase() }
            freeName(name, keepExtension = false) { it.lowercase() in takenNames }
        }

    private fun copyToFolder(source: File, root: File, folders: List<String>, name: String): String {
        val folder = folders.fold(root) { parent, segment -> File(parent, segment) }
        if (!folder.isDirectory && !folder.mkdirs()) {
            throw IOException("Could not create ${folder.name}")
        }
        // Listing the folder for every file would take time in proportion to the files already
        // written into it.
        val freeName = freeName(name, keepExtension = true) { File(folder, it).exists() }
        source.copyTo(File(folder, freeName))
        return (folders + freeName).joinToString("/")
    }

    private fun copyToDocumentTree(
        source: File,
        destination: String,
        folders: List<String>,
        name: String,
    ): String {
        if (documentFoldersDestination != destination) {
            documentFolders.clear()
            documentFoldersDestination = destination
        }
        val folder = documentFolder(destination, folders)
        val freeName = freeName(name, keepExtension = true) { it.lowercase() in folder.takenNames }
        val document = documentToCreate(freeName, zipDestinationGateway::getMimeTypeFromExtension)
        val target = zipDestinationGateway.createDocument(
            folder = folder.document,
            mimeType = document.mimeType,
            displayName = document.displayName,
        ) ?: throw IOException("Could not create $freeName")
        if (target.name != freeName && !zipDestinationGateway.rename(target, freeName)) {
            Timber.w("The destination renamed an extracted file")
        }
        zipDestinationGateway.write(source, target)
        val writtenName = target.name ?: freeName
        folder.takenNames += writtenName.lowercase()
        return (folder.path + writtenName).joinToString("/")
    }

    private fun documentFolder(destination: String, folders: List<String>): DocumentFolder {
        var current = documentFolders.getOrPut("") {
            rootDocument(destination).asFolder(path = emptyList())
        }
        folders.forEachIndexed { position, segment ->
            val key = folders.take(position + 1).joinToString("/")
            val parent = current
            current = documentFolders.getOrPut(key) {
                val existing = zipDestinationGateway.findFolder(parent.document, segment)
                val document = existing
                    ?: zipDestinationGateway.createFolder(parent.document, segment)
                    ?: throw IOException("Could not create $segment")
                val folderName = document.name ?: segment
                parent.takenNames += folderName.lowercase()
                val path = parent.path + folderName
                if (existing != null) {
                    document.asFolder(path)
                } else {
                    DocumentFolder(document, path, mutableSetOf())
                }
            }
        }
        return current
    }

    private fun rootDocument(destination: String): DocumentFile =
        zipDestinationGateway.getDocumentTree(destination)
            ?: throw FileNotFoundException("Destination doesn't exist")

    private fun DocumentFile.asFolder(path: List<String>) =
        DocumentFolder(
            document = this,
            path = path,
            takenNames = zipDestinationGateway.listChildNames(this)
                .mapTo(mutableSetOf()) { it.lowercase() },
        )

    private fun folderOf(destination: String): File =
        if (destination.startsWith(FILE_SCHEME)) {
            File(destination.toUri().path ?: throw FileNotFoundException("Destination doesn't exist"))
        } else {
            File(destination)
        }

    /**
     * Shared storage and most document providers ignore case, so "Cat.jpg" takes "cat.jpg" too.
     * A document tree is checked against its names in lower case, and a plain folder with
     * [File.exists], which follows the case rule of the storage.
     */
    private fun freeName(
        name: String,
        keepExtension: Boolean,
        isTaken: (String) -> Boolean,
    ): String {
        if (!isTaken(name)) return name
        val extension = if (keepExtension) name.substringAfterLast('.', "") else ""
        val base = if (extension.isEmpty()) name else name.substringBeforeLast('.')
        return generateSequence(1) { it + 1 }
            .map { number ->
                if (extension.isEmpty()) "$base ($number)" else "$base ($number).$extension"
            }
            .first { !isTaken(it) }
    }

    private companion object {
        const val CONTENT_SCHEME = "content://"
        const val FILE_SCHEME = "file://"
    }
}

/**
 * What to ask a document provider for so a file keeps the name it had in the archive.
 *
 * The whole name goes to the provider: it only appends an extension of its own when the name's
 * extension does not already belong to the mime type, while a name without its extension gets the
 * mime type's preferred one, which is not always the original (an m4a would become an mp3).
 */
internal data class DocumentToCreate(val mimeType: String, val displayName: String)

internal fun documentToCreate(
    fileName: String,
    mimeTypeOfExtension: (String) -> String?,
): DocumentToCreate {
    val extension = fileName.substringAfterLast('.', "")
    val mimeType = extension.takeIf { it.isNotEmpty() && it != fileName }
        ?.let { mimeTypeOfExtension(it.lowercase()) }
        ?: GENERIC_MIME_TYPE
    return DocumentToCreate(mimeType = mimeType, displayName = fileName)
}

private const val GENERIC_MIME_TYPE = "application/octet-stream"
