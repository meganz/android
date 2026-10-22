package mega.privacy.android.data.gateway

import androidx.documentfile.provider.DocumentFile
import java.io.File

/**
 * The document provider calls that write files taken out of an archive into a document tree the
 * user picked through the storage access framework.
 */
internal interface ZipDestinationGateway {

    /**
     * The folder that a document tree uri points at, or null when it does not exist.
     */
    fun getDocumentTree(uri: String): DocumentFile?

    /**
     * The names of the documents directly inside [folder].
     */
    fun listChildNames(folder: DocumentFile): List<String>

    /**
     * The folder called [name] directly inside [parent], or null when there is no such folder.
     */
    fun findFolder(parent: DocumentFile, name: String): DocumentFile?

    /**
     * Creates a folder called [name] inside [parent], or returns null when the provider refuses.
     */
    fun createFolder(parent: DocumentFile, name: String): DocumentFile?

    /**
     * Creates an empty document inside [folder], or returns null when the provider refuses. The
     * provider may change [displayName], for example to add an extension of [mimeType].
     */
    fun createDocument(folder: DocumentFile, mimeType: String, displayName: String): DocumentFile?

    /**
     * Renames [document] to [name].
     *
     * @return false when the provider refuses
     */
    fun rename(document: DocumentFile, name: String): Boolean

    /**
     * Writes the bytes of [source] into [document].
     */
    fun write(source: File, document: DocumentFile)

    /**
     * The mime type that the system knows for a lower case file [extension], or null.
     */
    fun getMimeTypeFromExtension(extension: String): String?
}
