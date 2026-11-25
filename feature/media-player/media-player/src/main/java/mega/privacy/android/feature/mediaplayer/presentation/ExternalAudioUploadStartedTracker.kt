package mega.privacy.android.feature.mediaplayer.presentation

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.domain.entity.transfer.TransferEvent
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.login.IsUserLoggedInUseCase
import mega.privacy.android.domain.usecase.transfers.MonitorTransferEventsUseCase
import mega.privacy.mobile.analytics.event.ExternalAudioUploadStartedEvent
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sends [ExternalAudioUploadStartedEvent] when the first upload of the copy of an external audio
 * file starts.
 *
 * The monitoring runs in the application scope, not in the scope of the player screen. When a
 * logged-out user logs in, the app removes the player from the back stack before the user selects
 * the destination folder, so a ViewModel of the player is cleared before the upload starts.
 */
@Singleton
internal class ExternalAudioUploadStartedTracker @Inject constructor(
    @ApplicationScope private val applicationScope: CoroutineScope,
    private val monitorTransferEventsUseCase: MonitorTransferEventsUseCase,
    private val isUserLoggedInUseCase: IsUserLoggedInUseCase,
) {

    private val jobs = ConcurrentHashMap<String, Job>()

    /**
     * Monitors the transfers until the first upload of the copy starts.
     *
     * A new call for the same copy replaces the previous monitoring, so that one upload sends one
     * event.
     *
     * @param copyPath the path of the copy
     * @param copyUri the FileProvider URI of the copy
     * @param fileType the file type property of the event
     */
    fun track(copyPath: String, copyUri: String, fileType: String) {
        val job = applicationScope.launch(start = CoroutineStart.LAZY) {
            runCatching {
                monitorTransferEventsUseCase()
                    .filterIsInstance<TransferEvent.TransferStartEvent>()
                    .first { isUploadOfCopy(it, copyPath, copyUri) }
            }.onSuccess {
                Analytics.tracker.trackEvent(ExternalAudioUploadStartedEvent(fileType, isLoggedIn()))
            }.onFailure {
                if (it is CancellationException) throw it
                Timber.e(it, "Failed to monitor the upload of the external audio file")
            }
        }
        jobs.put(copyPath, job)?.cancel()
        job.invokeOnCompletion { jobs.remove(copyPath, job) }
        job.start()
    }

    private fun isUploadOfCopy(
        event: TransferEvent.TransferStartEvent,
        copyPath: String,
        copyUri: String,
    ): Boolean = event.transfer.transferType.isUploadType() &&
            event.transfer.localPath.let { it == copyPath || it == copyUri }

    private suspend fun isLoggedIn(): Boolean =
        runCatching { isUserLoggedInUseCase() }.getOrDefault(false)
}
