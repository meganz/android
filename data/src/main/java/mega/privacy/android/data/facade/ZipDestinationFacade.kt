package mega.privacy.android.data.facade

import android.content.Context
import android.webkit.MimeTypeMap
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import dagger.hilt.android.qualifiers.ApplicationContext
import mega.privacy.android.data.gateway.ZipDestinationGateway
import mega.privacy.android.data.wrapper.DocumentFileWrapper
import java.io.File
import java.io.IOException
import javax.inject.Inject

internal class ZipDestinationFacade @Inject constructor(
    @ApplicationContext private val context: Context,
    private val documentFileWrapper: DocumentFileWrapper,
) : ZipDestinationGateway {

    override fun getDocumentTree(uri: String): DocumentFile? =
        documentFileWrapper.fromUri(uri.toUri())

    override fun listChildNames(folder: DocumentFile): List<String> =
        folder.listFiles().mapNotNull { it.name }

    override fun findFolder(parent: DocumentFile, name: String): DocumentFile? =
        parent.findFile(name)?.takeIf { it.isDirectory }

    override fun createFolder(parent: DocumentFile, name: String): DocumentFile? =
        parent.createDirectory(name)

    override fun createDocument(
        folder: DocumentFile,
        mimeType: String,
        displayName: String,
    ): DocumentFile? = folder.createFile(mimeType, displayName)

    override fun rename(document: DocumentFile, name: String): Boolean = document.renameTo(name)

    override fun write(source: File, document: DocumentFile) {
        val output = context.contentResolver.openOutputStream(document.uri)
            ?: throw IOException("Could not write ${document.name}")
        output.use { stream -> source.inputStream().use { it.copyTo(stream) } }
    }

    override fun getMimeTypeFromExtension(extension: String): String? =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
}
