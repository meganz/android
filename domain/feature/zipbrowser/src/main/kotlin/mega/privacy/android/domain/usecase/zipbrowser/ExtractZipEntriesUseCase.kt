package mega.privacy.android.domain.usecase.zipbrowser

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import mega.privacy.android.domain.entity.zipbrowser.ZipBatchExtractionState
import mega.privacy.android.domain.repository.ZipArchiveRepository
import javax.inject.Inject

/**
 * Extracts a selection of entries into the app's extraction cache, expanding any selected folder to
 * the files beneath it.
 *
 * The free space needed is checked once before anything is written, so a batch that cannot fit
 * fails immediately instead of part way through with files already on disk.
 */
class ExtractZipEntriesUseCase @Inject constructor(
    private val zipArchiveRepository: ZipArchiveRepository,
) {

    /**
     * @param entryPaths the selected entries; a folder stands for every file below it
     */
    operator fun invoke(
        archivePath: String,
        entryPaths: List<String>,
        password: CharArray? = null,
    ): Flow<ZipBatchExtractionState> = flow {
        val (_, files) = prepareZipBatch(zipArchiveRepository, archivePath, entryPaths)
            ?: return@flow

        val outcome = runZipBatch(
            files = files,
            password = password,
            passwordRequest = null,
            extract = { entry, entryPassword ->
                zipArchiveRepository.extractEntry(archivePath, entry.path, entryPassword)
            },
            deliver = { _, extractedPath -> extractedPath },
        ) ?: return@flow

        emit(
            ZipBatchExtractionState.Finished(
                extractedPaths = outcome.delivered,
                failures = outcome.failures,
                filesTotal = files.size,
                rootPaths = outcome.delivered,
            )
        )
    }
}
