package mega.privacy.android.feature.zipbrowser.presentation.extractall

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.await
import dagger.Lazy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllRequest
import javax.inject.Inject

/**
 * Starts extracting a whole archive in the background.
 */
interface ZipExtractAllScheduler {

    /**
     * Starts the extraction unless the same archive is already being extracted, because two
     * extractions of one archive write duplicate files to the same destination.
     *
     * @param password the archive's password, kept in memory and never written to the work request
     * @return true when the extraction was started, false when the archive is already being
     * extracted
     */
    suspend fun enqueue(request: ZipExtractAllRequest, password: CharArray?): Boolean

    /**
     * Emits true while the archive at [archivePath] is being extracted, false otherwise.
     */
    fun monitorIsExtracting(archivePath: String): Flow<Boolean>
}

internal class WorkManagerZipExtractAllScheduler @Inject constructor(
    private val workManager: Lazy<WorkManager>,
    private val zipExtractAllCoordinator: ZipExtractAllCoordinator,
) : ZipExtractAllScheduler {

    override suspend fun enqueue(request: ZipExtractAllRequest, password: CharArray?): Boolean {
        val work = OneTimeWorkRequestBuilder<ZipExtractAllWorker>()
            .setInputData(ZipExtractAllWorker.inputDataOf(request))
            .addTag(ZipExtractAllWorker.TAG)
            .build()
        password?.let { zipExtractAllCoordinator.holdPassword(work.id.toString(), it) }
        workManager.get()
            .enqueueUniqueWork(uniqueWorkName(request.archivePath), ExistingWorkPolicy.KEEP, work)
            .await()
        // KEEP drops the new request when unfinished work has the same name. WorkManager then does
        // not know the request, and its password must not stay in memory.
        val isStarted = workManager.get().getWorkInfoByIdFlow(work.id).first() != null
        if (!isStarted) {
            zipExtractAllCoordinator.takePassword(work.id.toString())?.fill('\u0000')
        }
        return isStarted
    }

    override fun monitorIsExtracting(archivePath: String): Flow<Boolean> =
        workManager.get().getWorkInfosForUniqueWorkFlow(uniqueWorkName(archivePath))
            .map { infos -> infos.any { !it.state.isFinished } }

    private fun uniqueWorkName(archivePath: String) = "${ZipExtractAllWorker.TAG}:$archivePath"
}
