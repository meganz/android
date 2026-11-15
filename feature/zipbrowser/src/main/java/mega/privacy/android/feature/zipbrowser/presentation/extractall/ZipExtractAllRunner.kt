package mega.privacy.android.feature.zipbrowser.presentation.extractall

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.transfer.TransferType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.entity.zipbrowser.ZipBatchExtractionState
import mega.privacy.android.domain.usecase.canceltoken.InvalidateCancelTokenUseCase
import mega.privacy.android.domain.usecase.transfers.pending.DeleteAllPendingTransfersUseCase
import mega.privacy.android.domain.usecase.transfers.pending.InsertPendingUploadsForFilesUseCase
import mega.privacy.android.domain.usecase.transfers.pending.MonitorPendingTransfersUntilResolvedUseCase
import mega.privacy.android.domain.usecase.transfers.uploads.StartUploadsWorkerAndWaitUntilIsStartedUseCase
import mega.privacy.android.domain.usecase.zipbrowser.ExtractZipEntriesForUploadUseCase
import mega.privacy.android.domain.usecase.zipbrowser.GetZipArchiveIndexUseCase
import mega.privacy.android.domain.usecase.zipbrowser.SaveZipEntriesToFolderUseCase
import mega.privacy.android.feature.zipbrowser.presentation.extractall.mapper.ZipExtractAllOutcomeMapper
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllDestination
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllOutcome
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllRequest
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllResult
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllStopReason
import timber.log.Timber
import javax.inject.Inject

/**
 * Extracts a whole archive into a new folder named after it, either on the device or in Cloud
 * drive through a staging folder and the upload queue.
 *
 * It is separate from the worker so that tests can run the extraction without WorkManager.
 */
class ZipExtractAllRunner @Inject constructor(
    private val getZipArchiveIndexUseCase: GetZipArchiveIndexUseCase,
    private val saveZipEntriesToFolderUseCase: SaveZipEntriesToFolderUseCase,
    private val extractZipEntriesForUploadUseCase: ExtractZipEntriesForUploadUseCase,
    private val insertPendingUploadsForFilesUseCase: InsertPendingUploadsForFilesUseCase,
    private val startUploadsWorkerAndWaitUntilIsStartedUseCase: StartUploadsWorkerAndWaitUntilIsStartedUseCase,
    private val monitorPendingTransfersUntilResolvedUseCase: MonitorPendingTransfersUntilResolvedUseCase,
    private val invalidateCancelTokenUseCase: InvalidateCancelTokenUseCase,
    private val deleteAllPendingTransfersUseCase: DeleteAllPendingTransfersUseCase,
    private val zipExtractAllOutcomeMapper: ZipExtractAllOutcomeMapper,
) {

    suspend operator fun invoke(
        request: ZipExtractAllRequest,
        password: CharArray?,
        onProgress: suspend (ZipBatchExtractionState.InProgress) -> Unit,
    ): ZipExtractAllResult {
        val topLevel = runCatching { getZipArchiveIndexUseCase(request.archivePath) }
            .onFailure { if (it is CancellationException) throw it }
            .onFailure { Timber.e(it, "Could not read the archive to extract it") }
            .getOrNull()
            ?.childrenOf(null)
            ?.map { it.path }
            ?: return request.stoppedBy(ZipExtractAllStopReason.Unreadable)

        val folderName = request.archiveName.folderName()
        val terminal = when (val destination = request.destination) {
            is ZipExtractAllDestination.Device -> saveZipEntriesToFolderUseCase(
                archivePath = request.archivePath,
                entryPaths = topLevel,
                destination = UriPath(destination.uri),
                password = password,
                intoFolderNamed = folderName,
            ).lastAfterReporting(onProgress)

            is ZipExtractAllDestination.CloudDrive -> extractZipEntriesForUploadUseCase(
                archivePath = request.archivePath,
                entryPaths = topLevel,
                password = password,
                intoFolderNamed = folderName,
            ).lastAfterReporting(onProgress).also { state ->
                if (state is ZipBatchExtractionState.Finished && state.rootPaths.isNotEmpty()) {
                    val started = runCatching {
                        insertPendingUploadsForFilesUseCase(
                            pathsAndNames = state.rootPaths.associateWith { null },
                            parentFolderId = destination.folderId,
                            pitagTrigger = PitagTrigger.NotApplicable,
                        )
                        startUploadsWorkerAndWaitUntilIsStartedUseCase()
                        releaseCancelTokenOnceScanned()
                    }.onFailure { if (it is CancellationException) throw it }
                        .onFailure { Timber.e(it, "Could not upload the extracted archive") }
                        .isSuccess
                    if (!started) return request.stoppedBy(ZipExtractAllStopReason.UploadNotStarted)
                }
            }
        }
        return ZipExtractAllResult(request, zipExtractAllOutcomeMapper(terminal))
    }

    /**
     * The upload is started with the app's shared cancel token, which any later search or listing
     * cancels to stop its own query, and a folder upload whose token is cancelled drops every file
     * not yet sent. Releasing the token after the SDK has scanned the folder, as the app's other
     * uploads do, lets the upload finish even when a later search cancels a token.
     *
     * The pending transfers are then deleted, as the app's other uploads do, because the uploads
     * worker keeps running while a pending transfer is in the database.
     */
    private suspend fun releaseCancelTokenOnceScanned() {
        try {
            runCatching {
                monitorPendingTransfersUntilResolvedUseCase(TransferType.GENERAL_UPLOAD).collect()
            }.onFailure { if (it is CancellationException) throw it }
                .onFailure { Timber.w(it, "Could not follow the upload while it was scanned") }
        } finally {
            // The token is also released when the extraction is cancelled during the scan,
            // because a held token lets a later search cancel the upload.
            withContext(NonCancellable) {
                runCatching {
                    invalidateCancelTokenUseCase()
                    deleteAllPendingTransfersUseCase()
                }.onFailure { Timber.w(it, "Could not release the upload once it was scanned") }
            }
        }
    }

    private suspend fun Flow<ZipBatchExtractionState>.lastAfterReporting(
        onProgress: suspend (ZipBatchExtractionState.InProgress) -> Unit,
    ): ZipBatchExtractionState? {
        var terminal: ZipBatchExtractionState? = null
        collect { state ->
            if (state is ZipBatchExtractionState.InProgress) onProgress(state) else terminal = state
        }
        return terminal
    }

    private fun ZipExtractAllRequest.stoppedBy(reason: ZipExtractAllStopReason) =
        ZipExtractAllResult(this, ZipExtractAllOutcome.Stopped(reason))

    private fun String.folderName(): String =
        if (endsWith(ZIP_SUFFIX, ignoreCase = true) && length > ZIP_SUFFIX.length) {
            dropLast(ZIP_SUFFIX.length)
        } else {
            this
        }

    private companion object {
        const val ZIP_SUFFIX = ".zip"
    }
}
