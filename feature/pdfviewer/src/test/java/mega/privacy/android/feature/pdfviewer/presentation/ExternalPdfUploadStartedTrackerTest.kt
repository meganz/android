package mega.privacy.android.feature.pdfviewer.presentation

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import mega.privacy.android.analytics.test.AnalyticsTestExtension
import mega.privacy.android.domain.entity.transfer.Transfer
import mega.privacy.android.domain.entity.transfer.TransferEvent
import mega.privacy.android.domain.entity.transfer.TransferType
import mega.privacy.android.domain.usecase.login.IsUserLoggedInUseCase
import mega.privacy.android.domain.usecase.transfers.MonitorTransferEventsUseCase
import mega.privacy.mobile.analytics.event.ExternalPdfUploadStartedEvent
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import kotlin.time.Duration.Companion.milliseconds

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ExternalPdfUploadStartedTrackerTest {

    private val monitorTransferEventsUseCase = mock<MonitorTransferEventsUseCase>()
    private val isUserLoggedInUseCase = mock<IsUserLoggedInUseCase>()
    private lateinit var transferEvents: MutableSharedFlow<TransferEvent>

    @BeforeEach
    fun setUp() = runTest {
        reset(monitorTransferEventsUseCase, isUserLoggedInUseCase)
        transferEvents = MutableSharedFlow()
        whenever(monitorTransferEventsUseCase()).thenReturn(transferEvents)
        whenever(isUserLoggedInUseCase()).thenReturn(true)
    }

    private fun createTracker(scope: CoroutineScope) = ExternalPdfUploadStartedTracker(
        applicationScope = scope,
        monitorTransferEventsUseCase = monitorTransferEventsUseCase,
        isUserLoggedInUseCase = isUserLoggedInUseCase,
    )

    @Test
    fun `test that track sends the upload started event when the upload of the uri starts`() =
        runTest(UnconfinedTestDispatcher()) {
            createTracker(backgroundScope).track(CONTENT_URI)

            transferEvents.emit(startEvent(localPath = CONTENT_URI))

            assertThat(trackedInfo()).containsExactly(mapOf("isLoggedIn" to true))
        }

    @Test
    fun `test that track does not send the upload started event when another file or a download starts`() =
        runTest(UnconfinedTestDispatcher()) {
            createTracker(backgroundScope).track(CONTENT_URI)

            transferEvents.emit(startEvent(localPath = "content://other/document/7"))
            transferEvents.emit(startEvent(localPath = CONTENT_URI, type = TransferType.DOWNLOAD))

            assertThat(trackedInfo()).isEmpty()
        }

    @Test
    fun `test that track sends the upload started event once when the upload starts again`() =
        runTest(UnconfinedTestDispatcher()) {
            createTracker(backgroundScope).track(CONTENT_URI)

            transferEvents.emit(startEvent(localPath = CONTENT_URI))
            transferEvents.emit(startEvent(localPath = CONTENT_URI))

            assertThat(trackedInfo()).hasSize(1)
        }

    @Test
    fun `test that track sends the upload started event once when the same uri is tracked twice`() =
        runTest(UnconfinedTestDispatcher()) {
            val underTest = createTracker(backgroundScope)
            underTest.track(CONTENT_URI)
            underTest.track(CONTENT_URI)

            transferEvents.emit(startEvent(localPath = CONTENT_URI))

            assertThat(trackedInfo()).hasSize(1)
        }

    @Test
    fun `test that track stops the monitoring when no upload starts before the timeout`() =
        runTest(UnconfinedTestDispatcher()) {
            createTracker(backgroundScope).track(CONTENT_URI)

            advanceTimeBy(ExternalPdfUploadStartedTracker.UPLOAD_START_TIMEOUT + 1.milliseconds)
            transferEvents.emit(startEvent(localPath = CONTENT_URI))

            assertThat(transferEvents.subscriptionCount.value).isEqualTo(0)
            assertThat(trackedInfo()).isEmpty()
        }

    @Test
    fun `test that track stops the monitoring of the previous uri when another uri is tracked`() =
        runTest(UnconfinedTestDispatcher()) {
            val underTest = createTracker(backgroundScope)
            underTest.track(OTHER_CONTENT_URI)
            underTest.track(CONTENT_URI)

            transferEvents.emit(startEvent(localPath = OTHER_CONTENT_URI))

            assertThat(transferEvents.subscriptionCount.value).isEqualTo(1)
            assertThat(trackedInfo()).isEmpty()
        }

    @Test
    fun `test that track stops the monitoring when the upload starts`() =
        runTest(UnconfinedTestDispatcher()) {
            createTracker(backgroundScope).track(CONTENT_URI)

            transferEvents.emit(startEvent(localPath = CONTENT_URI))

            assertThat(transferEvents.subscriptionCount.value).isEqualTo(0)
        }

    @Test
    fun `test that track does not send the upload started event when the monitoring fails`() =
        runTest(UnconfinedTestDispatcher()) {
            whenever(monitorTransferEventsUseCase()).thenReturn(flow { throw RuntimeException() })

            createTracker(backgroundScope).track(CONTENT_URI)

            assertThat(trackedInfo()).isEmpty()
        }

    private fun trackedInfo() =
        analyticsExtension.events.filterIsInstance<ExternalPdfUploadStartedEvent>()
            .map { it.info }

    private fun startEvent(
        localPath: String,
        type: TransferType = TransferType.GENERAL_UPLOAD,
    ): TransferEvent.TransferStartEvent {
        val transfer = mock<Transfer> {
            on { this.localPath } doReturn localPath
            on { transferType } doReturn type
        }
        return TransferEvent.TransferStartEvent(transfer)
    }

    companion object {
        @JvmField
        @RegisterExtension
        val analyticsExtension = AnalyticsTestExtension()

        private const val CONTENT_URI = "content://com.android.providers.downloads/document/42"
        private const val OTHER_CONTENT_URI = "content://com.android.providers.downloads/document/43"
    }
}
