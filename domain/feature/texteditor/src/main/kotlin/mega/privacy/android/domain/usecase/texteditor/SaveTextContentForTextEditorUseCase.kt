package mega.privacy.android.domain.usecase.texteditor

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import mega.privacy.android.domain.entity.node.FileNameCollision
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.entity.texteditor.TextEditorMode
import mega.privacy.android.domain.entity.texteditor.TextEditorSaveResult
import mega.privacy.android.domain.entity.texteditor.TextEncoding
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.FileSystemRepository
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import mega.privacy.android.domain.usecase.cache.GetCacheFileUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetNodeAccessUseCase
import mega.privacy.android.domain.usecase.node.GetParentFolderIdUseCase
import mega.privacy.android.domain.usecase.node.namecollision.GetNodeNameCollisionRenameNameUseCase
import java.io.File
import java.nio.charset.Charset
import java.util.UUID
import javax.inject.Inject

/**
 * Use case to save text content from the text editor (Edit or Create mode).
 * Resolves parent handle, picks the file name, writes to temp file via [FileSystemRepository].
 * On success returns [TextEditorSaveResult.UploadRequired] so the ViewModel can trigger the transfer event.
 *
 * Create mode always uses a unique name. In Edit mode the node access level decides, because only a user who
 * may create a version can overwrite the file — reusing the name without that right leaves two files with the
 * same name in the same folder:
 *
 * | Access                   | File name                       |
 * |--------------------------|---------------------------------|
 * | READ                     | unreachable — see below         |
 * | READWRITE                | unique name — `(1)`, `(2)`, ... |
 * | FULL, OWNER              | original name — overwrites      |
 * | UNKNOWN, or unresolvable | original name — safe default    |
 *
 * READ is grouped with READWRITE as a defensive fallback only; it does not mean read-only nodes can be
 * saved. Every entry point into Edit mode already requires OWNER, READWRITE or FULL, so a read-only node
 * never reaches this use case, and the API would reject the upload if it did.
 */
class SaveTextContentForTextEditorUseCase @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val getNodeByIdUseCase: GetNodeByIdUseCase,
    private val getRootNodeUseCase: GetRootNodeUseCase,
    private val getNodeNameCollisionRenameNameUseCase: GetNodeNameCollisionRenameNameUseCase,
    private val getCacheFileUseCase: GetCacheFileUseCase,
    private val fileSystemRepository: FileSystemRepository,
    private val getNodeAccessUseCase: GetNodeAccessUseCase,
    private val getParentFolderIdUseCase: GetParentFolderIdUseCase,
) {

    /**
     * Save text for the given parameters.
     * @param fromHome Legacy parameter: when true (e.g. new file from Home), forwarded to upload handling. The Compose editor passes this from navigation args when applicable.
     * @param encoding the encoding the file was read with, so that other apps read the saved file
     *   the same way as the original. A new file is written in UTF-8 without a byte order mark.
     *   Text that the encoding cannot hold is written in UTF-8 with a byte order mark.
     * @return [TextEditorSaveResult]. Throws on error; caller (e.g. ViewModel) should catch and map to UI state.
     */
    suspend operator fun invoke(
        nodeHandle: Long,
        text: String,
        fileName: String,
        mode: TextEditorMode,
        fromHome: Boolean = false,
        encoding: TextEncoding = TextEncoding.Utf8,
    ): TextEditorSaveResult = withContext(ioDispatcher) {
        val parentHandle = resolveParentHandle(nodeHandle, mode)
            ?: throw IllegalStateException("Could not resolve parent handle")
        val requestedName = fileName.ifEmpty { DEFAULT_FILE_NAME }
        val baseFileName = asPlainFileName(requestedName)
        // A rewritten name can match another node in the parent, and the upload then adds a
        // version to that node, so the name is kept only when asPlainFileName did not change it.
        val keepOriginalName = baseFileName == requestedName &&
            mode == TextEditorMode.Edit &&
            canCreateVersion(nodeHandle)
        val fileNameToUse = when {
            keepOriginalName -> baseFileName
            else -> getUniqueFileName(baseFileName, parentHandle)
        }
        var tempFile = getCacheFileUseCase(TEXT_EDITOR_TEMP_FOLDER, fileNameToUse)
            ?: throw IllegalStateException("Cannot get temp file")
        if (tempFile.exists() && tempFile.isDirectory) {
            if (keepOriginalName) {
                fileSystemRepository.deleteFolderAndItsFiles(tempFile.absolutePath)
            } else {
                val fallbackName = getUniqueFileName(fileNameToUse, parentHandle)
                tempFile = getCacheFileUseCase(TEXT_EDITOR_TEMP_FOLDER, fallbackName)
                    ?: throw IllegalStateException("Cannot get temp file")
            }
        }
        if (tempFile.exists()) {
            // The upload of an earlier save can still read this file, and the upload deletes the
            // file when it ends. This save writes to its own folder so that neither upload fails.
            tempFile = getCacheFileUseCase(
                TEXT_EDITOR_TEMP_FOLDER,
                "${UUID.randomUUID()}${File.separator}${tempFile.name}",
            ) ?: throw IllegalStateException("Cannot get temp file")
            tempFile.parent?.let { fileSystemRepository.createDirectory(it) }
        }
        fileSystemRepository.writeTextToPath(
            tempFile.absolutePath,
            text,
            encodingThatHolds(text, encoding),
        )
        TextEditorSaveResult.UploadRequired(
            tempPath = tempFile.absolutePath,
            parentHandle = parentHandle,
            isEditMode = mode == TextEditorMode.Edit,
            fromHome = fromHome,
        )
    }

    /**
     * A writer replaces a character that the charset cannot encode with `?` and reports no error,
     * for example an emoji added to a windows-1252 file. UTF-8 encodes every character, and the
     * byte order mark makes Windows apps such as Excel read the file as UTF-8. The check is skipped
     * for a UTF charset, because it encodes every character and the check encodes the whole text
     * again.
     */
    private fun encodingThatHolds(text: String, encoding: TextEncoding): TextEncoding {
        val charset = Charset.forName(encoding.charsetName)
        return when {
            charset.name().startsWith("UTF-") -> encoding
            charset.newEncoder().canEncode(text) -> encoding
            else -> UTF8_WITH_BYTE_ORDER_MARK
        }
    }

    /**
     * Only a known insufficient permission blocks versioning. An unresolvable access level counts as
     * sufficient so an unexpected SDK answer cannot turn a normal edit into a renamed copy.
     * READ cannot reach Edit mode at all; it is listed to keep the branch exhaustive.
     */
    private suspend fun canCreateVersion(nodeHandle: Long): Boolean =
        when (getNodeAccessUseCase(NodeId(nodeHandle))) {
            AccessPermission.READ,
            AccessPermission.READWRITE,
                -> false

            AccessPermission.FULL,
            AccessPermission.OWNER,
            AccessPermission.UNKNOWN,
            null,
                -> true
        }

    /**
     * Reduce a node name to one path segment via [File.getName], mapping an empty, "." or ".."
     * result to [DEFAULT_FILE_NAME], so the destination cannot leave the temporary root.
     */
    private fun asPlainFileName(name: String): String {
        val segment = File(name).name
        return segment.takeUnless { it.isEmpty() || it == "." || it == ".." } ?: DEFAULT_FILE_NAME
    }

    private suspend fun getUniqueFileName(name: String, parentHandle: Long): String =
        getNodeNameCollisionRenameNameUseCase(
            FileNameCollision(
                collisionHandle = 0L,
                name = name,
                size = 0L,
                lastModified = System.currentTimeMillis(),
                parentHandle = parentHandle,
                path = UriPath(""),
                pitagTrigger = PitagTrigger.NotApplicable,
            )
        )

    private suspend fun resolveParentHandle(
        nodeHandle: Long,
        mode: TextEditorMode,
    ): Long? = when (mode) {
        TextEditorMode.Edit -> {
            val node = getNodeByIdUseCase(NodeId(nodeHandle)) ?: return null
            getParentFolderIdUseCase(node)?.longValue
        }

        TextEditorMode.Create -> {
            if (nodeHandle == 0L || nodeHandle == -1L) {
                getRootNodeUseCase()?.id?.longValue
            } else {
                getNodeByIdUseCase(NodeId(nodeHandle))?.id?.longValue
            }
        }

        TextEditorMode.View -> null
    }

    private companion object {
        const val DEFAULT_FILE_NAME = "untitled.txt"
        val UTF8_WITH_BYTE_ORDER_MARK = TextEncoding("UTF-8", 3)
    }
}
