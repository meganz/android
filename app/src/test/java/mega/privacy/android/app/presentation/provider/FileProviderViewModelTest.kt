package mega.privacy.android.app.presentation.provider

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsRestartMode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.transfer.Transfer
import mega.privacy.android.domain.entity.transfer.TransferEvent
import mega.privacy.android.domain.entity.transfer.TransferType
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.GetRootNodeIdUseCase
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import mega.privacy.android.domain.usecase.account.SetUserHasLoggedInUseCase
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.domain.usecase.network.IsConnectedToInternetUseCase
import mega.privacy.android.domain.usecase.filenode.IsValidNodeFileUseCase
import mega.privacy.android.domain.usecase.node.GetFilePreviewDownloadPathUseCase
import mega.privacy.android.domain.usecase.node.GetNodePreviewFileUseCase
import mega.privacy.android.domain.usecase.transfers.MonitorTransferEventsUseCase
import mega.privacy.android.domain.usecase.workers.StopCameraUploadsUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertDoesNotThrow
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File

@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FileProviderViewModelTest {

    private lateinit var underTest: FileProviderViewModel

    private val monitorStorageStateEventUseCase: MonitorStorageStateEventUseCase = mock()
    private val isConnectedToInternetUseCase: IsConnectedToInternetUseCase = mock()
    private val stopCameraUploadsUseCase: StopCameraUploadsUseCase = mock()
    private val getNodeByIdUseCase = mock<GetNodeByIdUseCase>()
    private val getRootNodeIdUseCase = mock<GetRootNodeIdUseCase>()
    private val setUserHasLoggedInUseCase = mock<SetUserHasLoggedInUseCase>()
    private val monitorTransferEventsUseCase = mock<MonitorTransferEventsUseCase>()
    private val getFilePreviewDownloadPathUseCase = mock<GetFilePreviewDownloadPathUseCase>()
    private val getNodePreviewFileUseCase = mock<GetNodePreviewFileUseCase>()
    private val isValidNodeFileUseCase = mock<IsValidNodeFileUseCase>()
    private val applicationScope = CoroutineScope(UnconfinedTestDispatcher())
    private lateinit var transferEvents: MutableSharedFlow<TransferEvent>

    @BeforeAll
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            monitorStorageStateEventUseCase,
            isConnectedToInternetUseCase,
            stopCameraUploadsUseCase,
            getNodeByIdUseCase,
            getRootNodeIdUseCase,
            setUserHasLoggedInUseCase,
            monitorTransferEventsUseCase,
            getFilePreviewDownloadPathUseCase,
            getNodePreviewFileUseCase,
            isValidNodeFileUseCase,
        )
        transferEvents = MutableSharedFlow()
        whenever(monitorTransferEventsUseCase()) doReturn transferEvents
        underTest = createViewModel()
    }

    private fun createViewModel() = FileProviderViewModel(
        monitorStorageStateEventUseCase = monitorStorageStateEventUseCase,
        isConnectedToInternetUseCase = isConnectedToInternetUseCase,
        stopCameraUploadsUseCase = stopCameraUploadsUseCase,
        getNodeByIdUseCase = getNodeByIdUseCase,
        getRootNodeIdUseCase = getRootNodeIdUseCase,
        setUserHasLoggedInUseCase = setUserHasLoggedInUseCase,
        applicationScope = applicationScope,
        monitorTransferEventsUseCase = monitorTransferEventsUseCase,
        getFilePreviewDownloadPathUseCase = getFilePreviewDownloadPathUseCase,
        getNodePreviewFileUseCase = getNodePreviewFileUseCase,
        isValidNodeFileUseCase = isValidNodeFileUseCase,
    )

    @Test
    fun `test that stopCameraUploads calls stopCameraUploadsUseCase with restartMode StopAndDisable`() =
        runTest {
            underTest.stopCameraUploads()
            verify(stopCameraUploadsUseCase).invoke(restartMode = CameraUploadsRestartMode.StopAndDisable)
        }

    @Test
    fun `test that stopCameraUploads catch the error if stopCameraUploadsUseCase throws an error`() =
        runTest {
            whenever(stopCameraUploadsUseCase(CameraUploadsRestartMode.StopAndDisable))
                .thenThrow(RuntimeException::class.java)

            assertDoesNotThrow { underTest.stopCameraUploads() }
        }

    @Test
    fun `test that setUserHasLoggedIn calls setUserHasLoggedInUseCase`() = runTest {
        underTest.setUserHasLoggedIn()

        verify(setUserHasLoggedInUseCase).invoke()
    }

    @Test
    fun `test that setUserHasLoggedIn does not throw when setUserHasLoggedInUseCase throws`() =
        runTest {
            whenever(setUserHasLoggedInUseCase()).thenThrow(RuntimeException::class.java)

            assertDoesNotThrow { underTest.setUserHasLoggedIn() }
        }

    @Test
    fun `test that startAttach triggers the download of the files that have no local copy`() =
        runTest {
            val node = stubNode(SELECTED_HANDLE)
            stubDestinationFolder()

            underTest.startAttach(
                nodeHandles = listOf(SELECTED_HANDLE, OTHER_SELECTED_HANDLE),
                localFilePaths = mapOf(OTHER_SELECTED_HANDLE to LOCAL_FILE_PATH),
                isSingleFile = false,
            )

            val state = underTest.uiState.value
            assertThat(state.startDownloadEvent).isEqualTo(
                triggered(TransferTriggerEvent.StartDownloadForAttach(nodes = listOf(node)))
            )
            assertThat(state.isAttachInProgress).isTrue()
            assertThat(state.attachResultEvent).isEqualTo(consumed())
        }

    @Test
    fun `test that startAttach returns the local files without a download when all files have a local copy`() =
        runTest {
            stubDestinationFolder()

            underTest.startAttach(
                nodeHandles = listOf(SELECTED_HANDLE),
                localFilePaths = mapOf(SELECTED_HANDLE to LOCAL_FILE_PATH),
                isSingleFile = true,
            )

            val state = underTest.uiState.value
            assertThat(state.startDownloadEvent).isEqualTo(consumed())
            assertThat(state.isAttachInProgress).isFalse()
            assertThat(state.attachResultEvent).isEqualTo(
                triggered(AttachResult(filePaths = listOf(LOCAL_FILE_PATH), isSingleFile = true))
            )
        }

    @Test
    fun `test that startAttach returns a duplicate file once and does not download it when it has a local copy`() =
        runTest {
            stubDestinationFolder()

            underTest.startAttach(
                nodeHandles = listOf(SELECTED_HANDLE, SELECTED_HANDLE),
                localFilePaths = mapOf(SELECTED_HANDLE to LOCAL_FILE_PATH),
                isSingleFile = false,
            )

            val state = underTest.uiState.value
            assertThat(state.startDownloadEvent).isEqualTo(consumed())
            assertThat(state.attachResultEvent).isEqualTo(
                triggered(AttachResult(filePaths = listOf(LOCAL_FILE_PATH), isSingleFile = false))
            )
            verify(getNodeByIdUseCase, never()).invoke(NodeId(SELECTED_HANDLE))
        }

    @Test
    fun `test that startAttach downloads a duplicate file once when it has no local copy`() =
        runTest {
            val node = stubNode(SELECTED_HANDLE)
            stubDestinationFolder()

            underTest.startAttach(
                nodeHandles = listOf(SELECTED_HANDLE, SELECTED_HANDLE),
                localFilePaths = emptyMap(),
                isSingleFile = false,
            )

            assertThat(underTest.uiState.value.startDownloadEvent).isEqualTo(
                triggered(TransferTriggerEvent.StartDownloadForAttach(nodes = listOf(node)))
            )
            verify(getNodeByIdUseCase, times(1)).invoke(NodeId(SELECTED_HANDLE))
        }

    @Test
    fun `test that startAttach returns the local copy without a download when it matches the node`() =
        runTest {
            val node = stubNode(SELECTED_HANDLE)
            stubLocalCopy(node, LOCAL_COPY_FILE_PATH, isValid = true)
            stubDestinationFolder()

            underTest.startAttach(
                nodeHandles = listOf(SELECTED_HANDLE),
                localFilePaths = emptyMap(),
                isSingleFile = true,
            )

            val state = underTest.uiState.value
            assertThat(state.startDownloadEvent).isEqualTo(consumed())
            assertThat(state.isAttachInProgress).isFalse()
            assertThat(state.attachResultEvent).isEqualTo(
                triggered(AttachResult(filePaths = listOf(LOCAL_COPY_FILE_PATH), isSingleFile = true))
            )
        }

    @Test
    fun `test that startAttach downloads the file when its local copy does not match the node`() =
        runTest {
            val node = stubNode(SELECTED_HANDLE)
            stubLocalCopy(node, LOCAL_COPY_FILE_PATH, isValid = false)
            stubDestinationFolder()

            underTest.startAttach(
                nodeHandles = listOf(SELECTED_HANDLE),
                localFilePaths = emptyMap(),
                isSingleFile = true,
            )

            val state = underTest.uiState.value
            assertThat(state.startDownloadEvent).isEqualTo(
                triggered(TransferTriggerEvent.StartDownloadForAttach(nodes = listOf(node)))
            )
            assertThat(state.attachResultEvent).isEqualTo(consumed())
        }

    @Test
    fun `test that startAttach downloads only the files without a local copy`() =
        runTest {
            val localCopyNode = stubNode(SELECTED_HANDLE)
            val otherNode = stubNode(OTHER_SELECTED_HANDLE)
            stubLocalCopy(localCopyNode, LOCAL_COPY_FILE_PATH, isValid = true)
            stubDestinationFolder()
            underTest.startAttach(
                nodeHandles = listOf(SELECTED_HANDLE, OTHER_SELECTED_HANDLE),
                localFilePaths = emptyMap(),
                isSingleFile = false,
            )

            assertThat(underTest.uiState.value.startDownloadEvent).isEqualTo(
                triggered(TransferTriggerEvent.StartDownloadForAttach(nodes = listOf(otherNode)))
            )
            transferEvents.emit(finishEvent(OTHER_SELECTED_HANDLE, OTHER_DOWNLOADED_FILE_PATH))

            assertThat(underTest.uiState.value.attachResultEvent).isEqualTo(
                triggered(
                    AttachResult(
                        filePaths = listOf(LOCAL_COPY_FILE_PATH, OTHER_DOWNLOADED_FILE_PATH),
                        isSingleFile = false,
                    )
                )
            )
        }

    @Test
    fun `test that startAttach downloads the file when getting its local copy fails`() =
        runTest {
            val node = stubNode(SELECTED_HANDLE)
            whenever(getNodePreviewFileUseCase(node)).thenThrow(RuntimeException())
            stubDestinationFolder()

            underTest.startAttach(
                nodeHandles = listOf(SELECTED_HANDLE),
                localFilePaths = emptyMap(),
                isSingleFile = true,
            )

            assertThat(underTest.uiState.value.startDownloadEvent).isEqualTo(
                triggered(TransferTriggerEvent.StartDownloadForAttach(nodes = listOf(node)))
            )
        }

    @Test
    fun `test that startAttach downloads the other files when getting a selected node fails`() =
        runTest {
            whenever(getNodeByIdUseCase(NodeId(SELECTED_HANDLE))).thenThrow(RuntimeException())
            val otherNode = stubNode(OTHER_SELECTED_HANDLE)
            stubDestinationFolder()

            underTest.startAttach(
                nodeHandles = listOf(SELECTED_HANDLE, OTHER_SELECTED_HANDLE),
                localFilePaths = emptyMap(),
                isSingleFile = false,
            )

            assertThat(underTest.uiState.value.startDownloadEvent).isEqualTo(
                triggered(TransferTriggerEvent.StartDownloadForAttach(nodes = listOf(otherNode)))
            )
        }

    @Test
    fun `test that the attach finishes with the downloaded files when a selected node cannot be read`() =
        runTest {
            whenever(getNodeByIdUseCase(NodeId(SELECTED_HANDLE))).thenThrow(RuntimeException())
            stubNode(OTHER_SELECTED_HANDLE)
            stubDestinationFolder()
            underTest.startAttach(
                nodeHandles = listOf(SELECTED_HANDLE, OTHER_SELECTED_HANDLE),
                localFilePaths = emptyMap(),
                isSingleFile = false,
            )

            transferEvents.emit(finishEvent(OTHER_SELECTED_HANDLE, OTHER_DOWNLOADED_FILE_PATH))

            val state = underTest.uiState.value
            assertThat(state.isAttachInProgress).isFalse()
            assertThat(state.attachResultEvent).isEqualTo(
                triggered(
                    AttachResult(filePaths = listOf(OTHER_DOWNLOADED_FILE_PATH), isSingleFile = false)
                )
            )
        }

    @Test
    fun `test that the attach finishes without files when no selected node can be read`() =
        runTest {
            stubDestinationFolder()

            underTest.startAttach(
                nodeHandles = listOf(SELECTED_HANDLE),
                localFilePaths = emptyMap(),
                isSingleFile = true,
            )

            val state = underTest.uiState.value
            assertThat(state.isAttachInProgress).isFalse()
            assertThat(state.attachResultEvent).isEqualTo(
                triggered(AttachResult(filePaths = emptyList(), isSingleFile = true))
            )
        }

    @Test
    fun `test that the attach result contains the downloaded file when the download of the selected file finishes`() =
        runTest {
            stubNode(SELECTED_HANDLE)
            stubDestinationFolder()
            underTest.startAttach(
                nodeHandles = listOf(SELECTED_HANDLE),
                localFilePaths = emptyMap(),
                isSingleFile = true,
            )

            transferEvents.emit(finishEvent(SELECTED_HANDLE, DOWNLOADED_FILE_PATH))

            val state = underTest.uiState.value
            assertThat(state.isAttachInProgress).isFalse()
            assertThat(state.attachResultEvent).isEqualTo(
                triggered(
                    AttachResult(filePaths = listOf(DOWNLOADED_FILE_PATH), isSingleFile = true)
                )
            )
        }

    @Test
    fun `test that the attach result contains local and downloaded files when all files are ready`() =
        runTest {
            stubNode(SELECTED_HANDLE)
            stubDestinationFolder()
            underTest.startAttach(
                nodeHandles = listOf(SELECTED_HANDLE, OTHER_SELECTED_HANDLE),
                localFilePaths = mapOf(OTHER_SELECTED_HANDLE to LOCAL_FILE_PATH),
                isSingleFile = false,
            )

            transferEvents.emit(finishEvent(SELECTED_HANDLE, DOWNLOADED_FILE_PATH))

            assertThat(underTest.uiState.value.attachResultEvent).isEqualTo(
                triggered(
                    AttachResult(
                        filePaths = listOf(LOCAL_FILE_PATH, DOWNLOADED_FILE_PATH),
                        isSingleFile = false,
                    )
                )
            )
        }

    @Test
    fun `test that the attach stays in progress when the selected file finishes a download to a different folder`() =
        runTest {
            stubNode(SELECTED_HANDLE)
            stubDestinationFolder()
            underTest.startAttach(
                nodeHandles = listOf(SELECTED_HANDLE),
                localFilePaths = emptyMap(),
                isSingleFile = true,
            )

            transferEvents.emit(finishEvent(SELECTED_HANDLE, "/storage/Download/file.pdf"))

            val state = underTest.uiState.value
            assertThat(state.isAttachInProgress).isTrue()
            assertThat(state.attachResultEvent).isEqualTo(consumed())
        }

    @Test
    fun `test that the attach result does not contain a file when its download fails`() =
        runTest {
            stubNode(SELECTED_HANDLE)
            stubNode(OTHER_SELECTED_HANDLE)
            stubDestinationFolder()
            underTest.startAttach(
                nodeHandles = listOf(SELECTED_HANDLE, OTHER_SELECTED_HANDLE),
                localFilePaths = emptyMap(),
                isSingleFile = false,
            )

            transferEvents.emit(
                finishEvent(SELECTED_HANDLE, DOWNLOADED_FILE_PATH, error = mock<MegaException>())
            )
            transferEvents.emit(finishEvent(OTHER_SELECTED_HANDLE, OTHER_DOWNLOADED_FILE_PATH))

            assertThat(underTest.uiState.value.attachResultEvent).isEqualTo(
                triggered(
                    AttachResult(filePaths = listOf(OTHER_DOWNLOADED_FILE_PATH), isSingleFile = false)
                )
            )
        }

    @Test
    fun `test that startAttach returns the local files when the download folder is not available`() =
        runTest {
            whenever(getFilePreviewDownloadPathUseCase()).thenThrow(RuntimeException())

            underTest.startAttach(
                nodeHandles = listOf(SELECTED_HANDLE, OTHER_SELECTED_HANDLE),
                localFilePaths = mapOf(OTHER_SELECTED_HANDLE to LOCAL_FILE_PATH),
                isSingleFile = false,
            )

            val state = underTest.uiState.value
            assertThat(state.startDownloadEvent).isEqualTo(consumed())
            assertThat(state.attachResultEvent).isEqualTo(
                triggered(AttachResult(filePaths = listOf(LOCAL_FILE_PATH), isSingleFile = false))
            )
        }

    @Test
    fun `test that consumeAttachResultEvent consumes the attach result event`() = runTest {
        stubDestinationFolder()
        underTest.startAttach(
            nodeHandles = listOf(SELECTED_HANDLE),
            localFilePaths = mapOf(SELECTED_HANDLE to LOCAL_FILE_PATH),
            isSingleFile = true,
        )

        underTest.consumeAttachResultEvent()

        assertThat(underTest.uiState.value.attachResultEvent).isEqualTo(consumed())
    }

    @Test
    fun `test that getCloudRootHandle returns the value emitted by getRootNodeIdUseCase`() = runTest {
        val rootHandle = 123L
        whenever(getRootNodeIdUseCase()) doReturn NodeId(rootHandle)
        val viewModel = createViewModel()

        assertThat(viewModel.getCloudRootHandle()).isEqualTo(rootHandle)
    }

    @Test
    fun `test that state event is consumed when consume transfer trigger event is invoked`() =
        runTest {
            stubNode(SELECTED_HANDLE)
            stubDestinationFolder()
            val expected = consumed()

            underTest.uiState.test {
                awaitItem()
                underTest.startAttach(
                    nodeHandles = listOf(SELECTED_HANDLE),
                    localFilePaths = emptyMap(),
                    isSingleFile = true,
                )
                skipItems(1)
                assertThat(awaitItem().startDownloadEvent)
                    .isInstanceOf(StateEventWithContentTriggered::class.java)
                underTest.consumeTransferTriggerEvent()
                val actual = awaitItem().startDownloadEvent
                assertThat(actual).isEqualTo(expected)
            }
        }

    private suspend fun stubNode(handle: Long): TypedFileNode {
        val node = mock<TypedFileNode>()
        whenever(getNodeByIdUseCase(NodeId(handle))) doReturn node
        return node
    }

    private suspend fun stubLocalCopy(node: TypedFileNode, path: String, isValid: Boolean) {
        val file = File(path)
        whenever(getNodePreviewFileUseCase(node)) doReturn file
        whenever(isValidNodeFileUseCase(node, file)) doReturn isValid
    }

    private suspend fun stubDestinationFolder() {
        whenever(getFilePreviewDownloadPathUseCase()) doReturn "$DESTINATION_FOLDER/"
    }

    private fun finishEvent(
        handle: Long,
        localPath: String,
        error: MegaException? = null,
    ): TransferEvent.TransferFinishEvent {
        val transfer = mock<Transfer> {
            on { nodeHandle } doReturn handle
            on { transferType } doReturn TransferType.DOWNLOAD
            on { this.localPath } doReturn localPath
        }
        return TransferEvent.TransferFinishEvent(transfer, error)
    }

    companion object {
        private const val SELECTED_HANDLE = 15L
        private const val OTHER_SELECTED_HANDLE = 16L
        private const val DESTINATION_FOLDER = "/storage/cache"
        private const val LOCAL_FILE_PATH = "/data/cache/local.pdf"
        private const val LOCAL_COPY_FILE_PATH = "/data/files/MEGA Offline/offline.pdf"
        private const val DOWNLOADED_FILE_PATH = "$DESTINATION_FOLDER/file.pdf"
        private const val OTHER_DOWNLOADED_FILE_PATH = "$DESTINATION_FOLDER/other.pdf"
    }
}
