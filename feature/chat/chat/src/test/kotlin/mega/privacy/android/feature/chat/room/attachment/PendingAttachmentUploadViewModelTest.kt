package mega.privacy.android.feature.chat.room.attachment

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.Progress
import mega.privacy.android.domain.entity.transfer.Transfer
import mega.privacy.android.domain.usecase.transfers.chatuploads.MonitorPendingMessageTransferEventsUseCase
import mega.privacy.android.domain.usecase.transfers.chatuploads.MonitorPendingMessagesCompressionProgressUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PendingAttachmentUploadViewModelTest {

    private val monitorPendingMessageTransferEventsUseCase =
        mock<MonitorPendingMessageTransferEventsUseCase>()
    private val monitorPendingMessagesCompressionProgressUseCase =
        mock<MonitorPendingMessagesCompressionProgressUseCase>()

    private lateinit var transferEvents: MutableSharedFlow<Pair<List<Long>, Transfer>>
    private lateinit var compressionProgress: MutableSharedFlow<Map<Long, Progress>>

    @BeforeEach
    fun setUp() {
        transferEvents = MutableSharedFlow()
        compressionProgress = MutableSharedFlow()
        monitorPendingMessageTransferEventsUseCase.stub {
            on { invoke() } doReturn transferEvents
        }
        monitorPendingMessagesCompressionProgressUseCase.stub {
            on { invoke() } doReturn compressionProgress
        }
    }

    @AfterEach
    fun tearDown() {
        reset(
            monitorPendingMessageTransferEventsUseCase,
            monitorPendingMessagesCompressionProgressUseCase,
        )
    }

    private fun createViewModel() = PendingAttachmentUploadViewModel(
        monitorPendingMessageTransferEventsUseCase = monitorPendingMessageTransferEventsUseCase,
        monitorPendingMessagesCompressionProgressUseCase = monitorPendingMessagesCompressionProgressUseCase,
        pendingMessageId = PENDING_MESSAGE_ID,
    )

    private fun transfer(progress: Float) = mock<Transfer> {
        on { this.progress } doReturn Progress(progress)
    }

    @Test
    fun `test that uiState emits no progress when the upload has not started`() = runTest {
        createViewModel().uiState.test {
            assertThat(awaitItem().progress).isNull()
        }
    }

    @Test
    fun `test that uiState emits the upload progress when the transfer is for the message`() =
        runTest {
            createViewModel().uiState.test {
                awaitItem()
                transferEvents.emit(listOf(PENDING_MESSAGE_ID) to transfer(0.4f))

                assertThat(awaitItem().progress).isEqualTo(0.4f)
            }
        }

    @Test
    fun `test that uiState ignores the upload progress when the transfer is for another message`() =
        runTest {
            createViewModel().uiState.test {
                awaitItem()
                transferEvents.emit(listOf(OTHER_MESSAGE_ID) to transfer(0.4f))

                expectNoEvents()
            }
        }

    @Test
    fun `test that uiState emits half the compression progress when the upload has not started`() =
        runTest {
            createViewModel().uiState.test {
                awaitItem()
                compressionProgress.emit(mapOf(PENDING_MESSAGE_ID to Progress(0.5f)))

                assertThat(awaitItem().progress).isEqualTo(0.25f)
            }
        }

    @Test
    fun `test that uiState emits the mean of compression and upload progress when both run`() =
        runTest {
            createViewModel().uiState.test {
                awaitItem()
                compressionProgress.emit(mapOf(PENDING_MESSAGE_ID to Progress(1f)))
                awaitItem()
                transferEvents.emit(listOf(PENDING_MESSAGE_ID) to transfer(0.5f))

                assertThat(awaitItem().progress).isEqualTo(0.75f)
            }
        }

    @Test
    fun `test that uiState keeps the last compression progress when the message leaves the map`() =
        runTest {
            createViewModel().uiState.test {
                awaitItem()
                compressionProgress.emit(mapOf(PENDING_MESSAGE_ID to Progress(1f)))
                awaitItem()
                compressionProgress.emit(emptyMap())

                expectNoEvents()
            }
        }

    @Test
    fun `test that uiState emits no progress when monitoring the upload fails`() = runTest {
        monitorPendingMessageTransferEventsUseCase.stub {
            on { invoke() } doReturn flow { throw RuntimeException() }
        }

        createViewModel().uiState.test {
            assertThat(awaitItem().progress).isNull()
        }
    }

    private companion object {
        const val PENDING_MESSAGE_ID = 10L
        const val OTHER_MESSAGE_ID = 11L
    }
}
