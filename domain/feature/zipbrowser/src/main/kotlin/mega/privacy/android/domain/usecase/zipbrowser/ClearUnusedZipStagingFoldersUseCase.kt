package mega.privacy.android.domain.usecase.zipbrowser

import kotlinx.coroutines.CancellationException
import mega.privacy.android.domain.entity.transfer.TransferType
import mega.privacy.android.domain.repository.TransferRepository
import mega.privacy.android.domain.repository.ZipArchiveRepository
import mega.privacy.android.domain.usecase.RootNodeExistsUseCase
import javax.inject.Inject
import kotlin.time.Duration.Companion.hours

/**
 * Deletes the folders that files of a zip file were extracted into for an upload, once no upload
 * reads from them any more. Without it, every Copy to MEGA leaves a folder in the cache.
 */
class ClearUnusedZipStagingFoldersUseCase @Inject constructor(
    private val zipArchiveRepository: ZipArchiveRepository,
    private val transferRepository: TransferRepository,
    private val rootNodeExistsUseCase: RootNodeExistsUseCase,
) {

    /**
     * @param checksQueuedUploads true to also delete the folders whose files no queued upload
     * reads. Pass false while the SDK has not restored its queue yet, as at a cold start; then only
     * the folders that hold no file are deleted.
     */
    suspend operator fun invoke(checksQueuedUploads: Boolean) {
        val pathsInUse = if (checksQueuedUploads) queuedUploadPaths() else null
        zipArchiveRepository.clearUnusedStagingFolders(pathsInUse, MIN_AGE)
    }

    /**
     * The SDK restores its upload queue only after the nodes are fetched, and an empty queue before
     * that does not prove that no upload reads a folder. The uploads that the app has not given to
     * the SDK yet are in the pending transfers of the app, which can wait longer than [MIN_AGE].
     *
     * @return the local paths of the queued uploads, or null when they are not known
     */
    private suspend fun queuedUploadPaths(): Set<String>? = try {
        if (rootNodeExistsUseCase()) {
            val sdkPaths = transferRepository.getInProgressTransfersFromSdk()
                .filter { it.transferType.isUploadType() }
                .map { it.localPath }
            val pendingPaths = transferRepository
                .getPendingTransfersByType(TransferType.GENERAL_UPLOAD)
                .map { it.uriPath.value.removePrefix(FILE_SCHEME) }
            (sdkPaths + pendingPaths).toSet()
        } else {
            null
        }
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Throwable) {
        null
    }

    private companion object {
        /**
         * The time an upload can take from its extraction to the pending transfers of the app,
         * while the user selects the destination folder.
         */
        val MIN_AGE = 1.hours

        const val FILE_SCHEME = "file://"
    }
}
