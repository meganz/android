package mega.privacy.android.domain.usecase.zipbrowser

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import mega.privacy.android.domain.entity.zipbrowser.ZipBatchExtractionState
import mega.privacy.android.domain.entity.zipbrowser.ZipBatchPasswordRequest
import mega.privacy.android.domain.repository.FileSystemRepository
import mega.privacy.android.domain.repository.ZipArchiveRepository
import java.io.File
import javax.inject.Inject

/**
 * Extracts a selection into a folder of its own, where it stays for an upload to read from.
 *
 * The bounded extraction cache would not do: it evicts the oldest files once it is full, which for
 * a large selection would delete files before the upload got to them. The folder keeps the
 * structure the selection had inside the archive, so [ZipBatchExtractionState.Finished.rootPaths]
 * can be uploaded as they are and arrive with their folders.
 */
class ExtractZipEntriesForUploadUseCase @Inject constructor(
    private val zipArchiveRepository: ZipArchiveRepository,
    private val fileSystemRepository: FileSystemRepository,
) {

    /**
     * @param entryPaths the selected entries; a folder stands for everything below it
     * @param intoFolderNamed when set, everything is put inside one folder of this name, which is
     * then the only root, as extracting a whole archive does
     * @param passwordRequest asks for the password when an entry needs one, null to record such an
     * entry as failed
     */
    operator fun invoke(
        archivePath: String,
        entryPaths: List<String>,
        password: CharArray? = null,
        intoFolderNamed: String? = null,
        passwordRequest: ZipBatchPasswordRequest? = null,
    ): Flow<ZipBatchExtractionState> = flow {
        val (index, files) = prepareZipBatch(zipArchiveRepository, archivePath, entryPaths)
            ?: return@flow
        if (files.isEmpty()) {
            emit(ZipBatchExtractionState.Finished(emptyList(), emptyMap(), filesTotal = 0))
            return@flow
        }

        val stagingPath = runCatching { zipArchiveRepository.newStagingFolderPath() }
            .getOrElse { throwable ->
                if (throwable is CancellationException) throw throwable
                emit(ZipBatchExtractionState.Failed(throwable.asArchiveException()))
                return@flow
            }
        val outputFolder = intoFolderNamed?.let { File(stagingPath, it) } ?: File(stagingPath)

        val outcome = try {
            runZipBatch(
                files = files,
                password = password,
                passwordRequest = passwordRequest,
                extract = { entry, entryPassword ->
                    zipArchiveRepository.extractEntryToFolder(
                        archivePath, entry.path, outputFolder.path, entryPassword,
                    )
                },
                deliver = { _, extractedPath -> extractedPath },
            )
        } catch (cancellation: CancellationException) {
            withContext(NonCancellable) { fileSystemRepository.deleteFolderAndItsFiles(stagingPath) }
            throw cancellation
        }

        if (outcome == null) {
            fileSystemRepository.deleteFolderAndItsFiles(stagingPath)
            return@flow
        }
        if (outcome.delivered.isEmpty()) fileSystemRepository.deleteFolderAndItsFiles(stagingPath)

        val rootPaths = when {
            outcome.delivered.isEmpty() -> emptyList()
            intoFolderNamed != null -> listOf(outputFolder.path)
            else -> entryPaths
                .mapNotNull { index.entries[it] }
                .map { File(outputFolder, it.path).path }
                .filter { root -> outcome.delivered.any { it.isAtOrBelow(root) } }
                .distinct()
        }
        emit(
            ZipBatchExtractionState.Finished(
                extractedPaths = outcome.delivered,
                failures = outcome.failures,
                filesTotal = files.size,
                rootPaths = rootPaths,
            )
        )
    }

    private fun String.isAtOrBelow(root: String): Boolean =
        this == root || startsWith(root + File.separator)
}
