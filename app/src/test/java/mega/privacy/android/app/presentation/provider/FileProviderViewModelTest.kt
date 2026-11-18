package mega.privacy.android.app.presentation.provider

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsRestartMode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.GetRootNodeIdUseCase
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import mega.privacy.android.domain.usecase.account.SetUserHasLoggedInUseCase
import mega.privacy.android.domain.usecase.network.IsConnectedToInternetUseCase
import mega.privacy.android.domain.usecase.workers.StopCameraUploadsUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertDoesNotThrow
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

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
    private val applicationScope = CoroutineScope(UnconfinedTestDispatcher())

    @BeforeAll
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        underTest = FileProviderViewModel(
            monitorStorageStateEventUseCase = monitorStorageStateEventUseCase,
            isConnectedToInternetUseCase = isConnectedToInternetUseCase,
            stopCameraUploadsUseCase = stopCameraUploadsUseCase,
            getNodeByIdUseCase = getNodeByIdUseCase,
            getRootNodeIdUseCase = getRootNodeIdUseCase,
            setUserHasLoggedInUseCase = setUserHasLoggedInUseCase,
            applicationScope = applicationScope,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            monitorStorageStateEventUseCase,
            isConnectedToInternetUseCase,
            stopCameraUploadsUseCase,
            getRootNodeIdUseCase,
            setUserHasLoggedInUseCase,
        )
    }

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
    fun `test that state is updated with the correct event when start download is invoked`() =
        runTest {
            val id = NodeId(15L)
            val node = mock<TypedFileNode>()
            whenever(getNodeByIdUseCase(id)) doReturn node
            val expected = triggered(
                TransferTriggerEvent.StartDownloadForAttach(nodes = listOf(node))
            )

            underTest.uiState.test {
                awaitItem()
                underTest.startDownload(listOf(id))
                val actual = awaitItem().startDownloadEvent
                assertThat(actual).isEqualTo(expected)
            }
        }

    @Test
    fun `test that getCloudRootHandle returns the value emitted by getRootNodeIdUseCase`() = runTest {
        val rootHandle = 123L
        whenever(getRootNodeIdUseCase()) doReturn NodeId(rootHandle)
        val viewModel = FileProviderViewModel(
            monitorStorageStateEventUseCase = monitorStorageStateEventUseCase,
            isConnectedToInternetUseCase = isConnectedToInternetUseCase,
            stopCameraUploadsUseCase = stopCameraUploadsUseCase,
            getNodeByIdUseCase = getNodeByIdUseCase,
            getRootNodeIdUseCase = getRootNodeIdUseCase,
            setUserHasLoggedInUseCase = setUserHasLoggedInUseCase,
            applicationScope = applicationScope,
        )

        assertThat(viewModel.getCloudRootHandle()).isEqualTo(rootHandle)
    }

    @Test
    fun `test that state event is consumed when consume transfer trigger event is invoked`() =
        runTest {
            val id = NodeId(15L)
            val node = mock<TypedFileNode>()
            whenever(getNodeByIdUseCase(id)) doReturn node
            val expected = consumed()

            underTest.uiState.test {
                awaitItem()
                underTest.startDownload(listOf(id))
                assertThat(awaitItem().startDownloadEvent)
                    .isInstanceOf(StateEventWithContentTriggered::class.java)
                underTest.consumeTransferTriggerEvent()
                val actual = awaitItem().startDownloadEvent
                assertThat(actual).isEqualTo(expected)
            }
        }
}
