package mega.privacy.android.feature.pdfviewer.presentation

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.domain.entity.transfer.TransferEvent
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.login.IsUserLoggedInUseCase
import mega.privacy.android.domain.usecase.transfers.MonitorTransferEventsUseCase
import mega.privacy.mobile.analytics.event.ExternalPdfUploadStartedEvent
import timber.log.Timber
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.minutes

/**
 * Sends [ExternalPdfUploadStartedEvent] when the first upload of a PDF that another app sent to
 * MEGA starts.
 *
 * The monitoring runs in the application scope, not in the scope of the PDF viewer, because the
 * upload starts after the user selects the destination folder in another screen.
 *
 * The app does not report when the user closes the folder picker without an upload, so the
 * monitoring must end by itself: it stops after [UPLOAD_START_TIMEOUT], and only the last tap is
 * monitored. Because of this, a tap without an upload does not keep a collector on the transfer
 * events until the process stops.
 */
@Singleton
internal class ExternalPdfUploadStartedTracker @Inject constructor(
    @ApplicationScope private val applicationScope: CoroutineScope,
    private val monitorTransferEventsUseCase: MonitorTransferEventsUseCase,
    private val isUserLoggedInUseCase: IsUserLoggedInUseCase,
) {

    private val trackingJob = AtomicReference<Job?>(null)

    /**
     * Monitors the transfers until the first upload of [contentUri] starts, or until
     * [UPLOAD_START_TIMEOUT] ends.
     *
     * A new call replaces the previous monitoring, because the user can save only one PDF at a
     * time. Because of this, one upload sends one event.
     *
     * @param contentUri the uri that the other app sent, which the upload reads
     */
    fun track(contentUri: String) {
        val job = applicationScope.launch(start = CoroutineStart.LAZY) {
            runCatching {
                withTimeoutOrNull(UPLOAD_START_TIMEOUT) {
                    monitorTransferEventsUseCase()
                        .filterIsInstance<TransferEvent.TransferStartEvent>()
                        .first { it.isUploadOf(contentUri) }
                }
            }.onSuccess { startEvent ->
                if (startEvent != null) {
                    Analytics.tracker.trackEvent(ExternalPdfUploadStartedEvent(isLoggedIn()))
                }
            }.onFailure {
                if (it is CancellationException) throw it
                Timber.e(it, "Failed to monitor the upload of the external PDF")
            }
        }
        trackingJob.getAndSet(job)?.cancel()
        job.invokeOnCompletion { trackingJob.compareAndSet(job, null) }
        job.start()
    }

    private fun TransferEvent.TransferStartEvent.isUploadOf(contentUri: String): Boolean =
        transfer.transferType.isUploadType() && transfer.localPath == contentUri

    private suspend fun isLoggedIn(): Boolean =
        runCatching { isUserLoggedInUseCase() }
            .onFailure { if (it is CancellationException) throw it }
            .getOrDefault(false)

    companion object {
        /**
         * The longest time from the tap to the start of the upload, which includes the time to
         * select the destination folder.
         */
        internal val UPLOAD_START_TIMEOUT = 10.minutes
    }
}
