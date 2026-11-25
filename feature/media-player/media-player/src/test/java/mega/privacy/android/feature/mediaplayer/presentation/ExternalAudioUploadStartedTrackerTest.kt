package mega.privacy.android.feature.mediaplayer.presentation

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.analytics.test.AnalyticsTestExtension
import mega.privacy.android.domain.entity.transfer.Transfer
import mega.privacy.android.domain.entity.transfer.TransferEvent
import mega.privacy.android.domain.entity.transfer.TransferType
import mega.privacy.android.domain.usecase.login.IsUserLoggedInUseCase
import mega.privacy.android.domain.usecase.transfers.MonitorTransferEventsUseCase
import mega.privacy.mobile.analytics.event.ExternalAudioUploadStartedEvent
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ExternalAudioUploadStartedTrackerTest {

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

    private fun createTracker(scope: CoroutineScope) = ExternalAudioUploadStartedTracker(
        applicationScope = scope,
        monitorTransferEventsUseCase = monitorTransferEventsUseCase,
        isUserLoggedInUseCase = isUserLoggedInUseCase,
    )

    @Test
    fun `test that track sends the upload started event when the upload of the copy starts`() =
        runTest(UnconfinedTestDispatcher()) {
            createTracker(backgroundScope).track(COPY_PATH, COPY_URI, "mp3")

            transferEvents.emit(startEvent(localPath = COPY_PATH))

            assertThat(trackedInfo())
                .containsExactly(mapOf("fileType" to "mp3", "isLoggedIn" to true))
        }

    @Test
    fun `test that track sends the upload started event when the upload reads the copy uri`() =
        runTest(UnconfinedTestDispatcher()) {
            createTracker(backgroundScope).track(COPY_PATH, COPY_URI, "mp3")

            transferEvents.emit(startEvent(localPath = COPY_URI))

            assertThat(trackedInfo()).hasSize(1)
        }

    @Test
    fun `test that track sends the logged in state at the time when the upload starts`() =
        runTest(UnconfinedTestDispatcher()) {
            whenever(isUserLoggedInUseCase()).thenReturn(false)
            createTracker(backgroundScope).track(COPY_PATH, COPY_URI, "mp3")
            whenever(isUserLoggedInUseCase()).thenReturn(true)

            transferEvents.emit(startEvent(localPath = COPY_PATH))

            assertThat(trackedInfo().single()["isLoggedIn"]).isEqualTo(true)
        }

    @Test
    fun `test that track does not send the upload started event when another file or a download starts`() =
        runTest(UnconfinedTestDispatcher()) {
            createTracker(backgroundScope).track(COPY_PATH, COPY_URI, "mp3")

            transferEvents.emit(startEvent(localPath = "/storage/emulated/0/other.mp3"))
            transferEvents.emit(startEvent(localPath = COPY_PATH, type = TransferType.DOWNLOAD))

            assertThat(trackedInfo()).isEmpty()
        }

    @Test
    fun `test that track sends the upload started event once when the upload starts again`() =
        runTest(UnconfinedTestDispatcher()) {
            createTracker(backgroundScope).track(COPY_PATH, COPY_URI, "mp3")

            transferEvents.emit(startEvent(localPath = COPY_PATH))
            transferEvents.emit(startEvent(localPath = COPY_PATH))

            assertThat(trackedInfo()).hasSize(1)
        }

    @Test
    fun `test that track sends the upload started event once when the same copy is tracked twice`() =
        runTest(UnconfinedTestDispatcher()) {
            val underTest = createTracker(backgroundScope)
            underTest.track(COPY_PATH, COPY_URI, "mp3")
            underTest.track(COPY_PATH, COPY_URI, "mp3")

            transferEvents.emit(startEvent(localPath = COPY_PATH))

            assertThat(trackedInfo()).hasSize(1)
        }

    @Test
    fun `test that track does not send the upload started event when the monitoring fails`() =
        runTest(UnconfinedTestDispatcher()) {
            whenever(monitorTransferEventsUseCase()).thenReturn(flow { throw RuntimeException() })

            createTracker(backgroundScope).track(COPY_PATH, COPY_URI, "mp3")

            assertThat(trackedInfo()).isEmpty()
        }

    private fun trackedInfo() =
        analyticsExtension.events.filterIsInstance<ExternalAudioUploadStartedEvent>()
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

        private const val COPY_PATH = "/cache/external_content/abc/song.mp3"
        private const val COPY_URI = "content://mega.privacy.android.app.providers.fileprovider/song.mp3"
    }
}
