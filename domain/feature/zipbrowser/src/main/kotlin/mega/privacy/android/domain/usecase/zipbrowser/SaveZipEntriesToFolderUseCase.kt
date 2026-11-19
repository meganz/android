package mega.privacy.android.domain.usecase.zipbrowser

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveIndex
import mega.privacy.android.domain.entity.zipbrowser.ZipBatchExtractionState
import mega.privacy.android.domain.entity.zipbrowser.ZipBatchPasswordRequest
import mega.privacy.android.domain.repository.FileSystemRepository
import mega.privacy.android.domain.repository.ZipArchiveRepository
import java.io.File
import javax.inject.Inject

/**
 * Saves a selection out of an archive into a folder the user picked.
 *
 * The archive is already a local file, so this is a local copy rather than a transfer. Files are
 * taken out and copied one at a time, so progress moves file by file, a failed copy is pinned on
 * the file it happened to, and the extra space needed on the way is about one file rather than the
 * whole selection twice. A selected folder keeps the structure it had inside the archive; a
 * selected file lands directly in the destination.
 */
class SaveZipEntriesToFolderUseCase @Inject constructor(
    private val zipArchiveRepository: ZipArchiveRepository,
    private val fileSystemRepository: FileSystemRepository,
) {

    /**
     * @param entryPaths the selected entries; a folder stands for everything below it
     * @param destination where to copy to: a folder path, a file uri or a document tree uri
     * @param intoFolderNamed when set, everything goes into a new folder of this name inside
     * [destination] rather than straight into it, as extracting a whole archive does
     * @param passwordRequest asks for the password when an entry needs one, null to record such an
     * entry as failed
     */
    operator fun invoke(
        archivePath: String,
        entryPaths: List<String>,
        destination: UriPath,
        password: CharArray? = null,
        intoFolderNamed: String? = null,
        passwordRequest: ZipBatchPasswordRequest? = null,
    ): Flow<ZipBatchExtractionState> = flow {
        val (index, files) =
            prepareZipBatch(zipArchiveRepository, archivePath, entryPaths, destination)
            ?: return@flow
        if (files.isEmpty()) {
            emit(ZipBatchExtractionState.Finished(emptyList(), emptyMap(), filesTotal = 0))
            return@flow
        }

        val staging = runCatching {
            val relativePaths = relativePathsIn(index, entryPaths, destination, intoFolderNamed)
            relativePaths to zipArchiveRepository.newStagingFolderPath()
        }.getOrElse { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(ZipBatchExtractionState.Failed(throwable.asArchiveException()))
            return@flow
        }
        val (relativePaths, stagingPath) = staging
        try {
            val outcome = runZipBatch(
                files = files,
                password = password,
                passwordRequest = passwordRequest,
                extract = { entry, entryPassword ->
                    zipArchiveRepository.extractEntryToFolder(
                        archivePath, entry.path, stagingPath, entryPassword,
                    )
                },
                deliver = { entry, extractedPath ->
                    try {
                        zipArchiveRepository.copyExtractedFile(
                            sourcePath = extractedPath,
                            destination = destination,
                            relativePath = relativePaths.getValue(entry.path),
                        )
                    } finally {
                        fileSystemRepository.deleteFile(File(extractedPath))
                    }
                },
            ) ?: return@flow

            emit(
                ZipBatchExtractionState.Finished(
                    extractedPaths = outcome.delivered,
                    failures = outcome.failures,
                    filesTotal = files.size,
                    rootPaths = outcome.delivered.map { it.substringBefore('/') }.distinct(),
                )
            )
        } finally {
            withContext(NonCancellable) { fileSystemRepository.deleteFolderAndItsFiles(stagingPath) }
        }
    }

    /**
     * Where each file goes, relative to the destination. A selected folder that clashes with one
     * already there gets a free name rather than being merged into it.
     */
    private suspend fun relativePathsIn(
        index: ZipArchiveIndex,
        entryPaths: List<String>,
        destination: UriPath,
        intoFolderNamed: String?,
    ): Map<String, String> {
        val base = intoFolderNamed?.let { zipArchiveRepository.getUniqueChildName(destination, it) }
        val relativePaths = linkedMapOf<String, String>()
        entryPaths.forEach { selectedPath ->
            val selected = index.entries[selectedPath] ?: return@forEach
            val selectedFiles = index.filesUnder(listOf(selectedPath))
                .filter { it.path !in relativePaths }
            if (selectedFiles.isEmpty()) return@forEach
            val name = if (selected.isDirectory && base == null) {
                zipArchiveRepository.getUniqueChildName(destination, selected.name)
            } else {
                selected.name
            }
            val root = listOfNotNull(base, name).joinToString("/")
            selectedFiles.forEach { file ->
                relativePaths[file.path] = root + file.path.removePrefix(selected.path)
            }
        }
        return relativePaths
    }
}
