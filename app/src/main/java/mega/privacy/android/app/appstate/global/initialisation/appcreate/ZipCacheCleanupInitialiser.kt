package mega.privacy.android.app.appstate.global.initialisation.appcreate

import kotlinx.coroutines.CancellationException
import mega.privacy.android.domain.usecase.zipbrowser.ClearProtectedZipExtractionsUseCase
import mega.privacy.android.domain.usecase.zipbrowser.ClearRemoteZipArchivesUseCase
import mega.privacy.android.domain.usecase.zipbrowser.ClearUnusedZipStagingFoldersUseCase
import mega.privacy.android.navigation.contract.initialisation.AsyncAppCreateInitialiser
import timber.log.Timber
import javax.inject.Inject

/**
 * Removes the zip caches that the previous process left behind:
 * - Entries decrypted out of password protected archives. The password lived only in the previous
 *   process, so the new process must not find what it unlocked.
 * - The partial local copies of cloud archives. The record of which byte ranges were downloaded
 *   was held in memory only, so the files cannot be used again.
 * - The empty folders of uploads from a zip file. The SDK deletes each uploaded file but not its
 *   folder. A folder that still holds files is kept, because the SDK has not restored its upload
 *   queue yet at this point.
 *
 * It runs after the critical start-up work, without blocking the start. A cloud archive opened
 * before it ends loses its copy and reports a failed read, and opening the archive again recovers.
 */
internal class ZipCacheCleanupInitialiser @Inject constructor(
    private val clearProtectedZipExtractionsUseCase: ClearProtectedZipExtractionsUseCase,
    private val clearRemoteZipArchivesUseCase: ClearRemoteZipArchivesUseCase,
    private val clearUnusedZipStagingFoldersUseCase: ClearUnusedZipStagingFoldersUseCase,
) : AsyncAppCreateInitialiser {
    override val name = "ZipCacheCleanupInitialiser"

    override suspend operator fun invoke() {
        runCatching { clearProtectedZipExtractionsUseCase() }
            .onFailure {
                if (it is CancellationException) throw it
                Timber.e(it, "Failed to clear protected zip extractions")
            }
        runCatching { clearRemoteZipArchivesUseCase() }
            .onFailure {
                if (it is CancellationException) throw it
                Timber.e(it, "Failed to clear remote zip archives")
            }
        runCatching { clearUnusedZipStagingFoldersUseCase(checksQueuedUploads = false) }
            .onFailure {
                if (it is CancellationException) throw it
                Timber.e(it, "Failed to clear unused zip staging folders")
            }
    }
}
