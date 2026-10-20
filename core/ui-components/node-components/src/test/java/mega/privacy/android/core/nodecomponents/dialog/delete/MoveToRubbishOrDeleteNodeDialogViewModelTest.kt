package mega.privacy.android.core.nodecomponents.dialog.delete

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.shared.nodes.mapper.message.NodeMoveRequestMessageMapper
import mega.privacy.android.core.sharedcomponents.snackbar.SnackBarHandler
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.StorageStateEvent
import mega.privacy.android.domain.entity.node.MoveRequestResult
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.exception.NotEnoughQuotaMegaException
import mega.privacy.android.domain.exception.QuotaExceededMegaException
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import mega.privacy.android.domain.usecase.node.DeleteNodesUseCase
import mega.privacy.android.domain.usecase.node.MoveNodesToRubbishUseCase
import mega.privacy.android.navigation.contract.queue.NavigationEventQueue
import mega.privacy.android.navigation.destination.QuotaWarningUpgradeNavKey
import mega.privacy.android.navigation.payment.QuotaWarningTrigger
import mega.privacy.android.navigation.payment.QuotaWarningType
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.util.stream.Stream

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@OptIn(ExperimentalCoroutinesApi::class)
class MoveToRubbishOrDeleteNodeDialogViewModelTest {
    private lateinit var underTest: MoveToRubbishOrDeleteNodeDialogViewModel

    private val deleteNodesUseCase: DeleteNodesUseCase = mock()
    private val moveNodesToRubbishUseCase: MoveNodesToRubbishUseCase = mock()
    private val nodeMoveRequestMessageMapper: NodeMoveRequestMessageMapper = mock()
    private val snackBarHandler: SnackBarHandler = mock()
    private val monitorStorageStateEventUseCase: MonitorStorageStateEventUseCase = mock()
    private val navigationEventQueue: NavigationEventQueue = mock()
    private val applicationScope: CoroutineScope = CoroutineScope(UnconfinedTestDispatcher())

    private val handles = listOf(
        1L,
        2L
    )

    @BeforeEach
    fun setUp() {
        underTest = MoveToRubbishOrDeleteNodeDialogViewModel(
            applicationScope = applicationScope,
            deleteNodesUseCase = deleteNodesUseCase,
            moveNodesToRubbishUseCase = moveNodesToRubbishUseCase,
            nodeMoveRequestMessageMapper = nodeMoveRequestMessageMapper,
            snackBarHandler = snackBarHandler,
            monitorStorageStateEventUseCase = monitorStorageStateEventUseCase,
            navigationEventQueue = navigationEventQueue,
        )
    }

    @Test
    fun `test that moveNodesToRubbishBin invokes moveNodesToRubbishUseCase when storage state is not PayWall`() =
        runTest {
            val moveToRubbishNode = MoveRequestResult.RubbishMovement(2, 1, handles[0])
            stubStorageState(StorageState.Green)
            whenever(moveNodesToRubbishUseCase(handles)).thenReturn(moveToRubbishNode)
            whenever(nodeMoveRequestMessageMapper(moveToRubbishNode)).thenReturn("Some value")

            underTest.moveNodesToRubbishBin(handles)

            verify(moveNodesToRubbishUseCase).invoke(handles)
            verify(snackBarHandler).postSnackbarMessage("Some value")
        }

    @Test
    fun `test that moveNodesToRubbishBin triggers moveToRubbishConfirmedEvent when storage state is not PayWall`() =
        runTest {
            stubStorageState(StorageState.Green)
            whenever(moveNodesToRubbishUseCase(handles))
                .thenReturn(MoveRequestResult.RubbishMovement(2, 0, handles[0]))
            whenever(nodeMoveRequestMessageMapper(any())).thenReturn("Some value")

            underTest.uiState.test {
                assertThat(awaitItem().moveToRubbishConfirmedEvent).isEqualTo(consumed)

                underTest.moveNodesToRubbishBin(handles)

                val actual = awaitItem()
                assertThat(actual.moveToRubbishConfirmedEvent).isEqualTo(triggered)
                assertThat(actual.overDiskQuotaPaywallEvent).isEqualTo(consumed)
            }
        }

    @Test
    fun `test that moveNodesToRubbishBin does not invoke moveNodesToRubbishUseCase when storage state is PayWall`() =
        runTest {
            stubStorageState(StorageState.PayWall)

            underTest.moveNodesToRubbishBin(handles)

            verify(moveNodesToRubbishUseCase, never()).invoke(any())
            verifyNoInteractions(snackBarHandler)
        }

    @Test
    fun `test that moveNodesToRubbishBin triggers overDiskQuotaPaywallEvent when storage state is PayWall`() =
        runTest {
            stubStorageState(StorageState.PayWall)

            underTest.uiState.test {
                assertThat(awaitItem().overDiskQuotaPaywallEvent).isEqualTo(consumed)

                underTest.moveNodesToRubbishBin(handles)

                val actual = awaitItem()
                assertThat(actual.overDiskQuotaPaywallEvent).isEqualTo(triggered)
                assertThat(actual.moveToRubbishConfirmedEvent).isEqualTo(consumed)
            }
        }

    @Test
    fun `test that moveNodesToRubbishBin invokes moveNodesToRubbishUseCase when monitoring the storage state fails`() =
        runTest {
            whenever(monitorStorageStateEventUseCase()).thenThrow(RuntimeException())
            whenever(moveNodesToRubbishUseCase(handles))
                .thenReturn(MoveRequestResult.RubbishMovement(2, 0, handles[0]))
            whenever(nodeMoveRequestMessageMapper(any())).thenReturn("Some value")

            underTest.moveNodesToRubbishBin(handles)

            verify(moveNodesToRubbishUseCase).invoke(handles)
        }

    @Test
    fun `test that onOverDiskQuotaPaywallEventConsumed resets overDiskQuotaPaywallEvent`() =
        runTest {
            stubStorageState(StorageState.PayWall)

            underTest.uiState.test {
                awaitItem()
                underTest.moveNodesToRubbishBin(handles)
                assertThat(awaitItem().overDiskQuotaPaywallEvent).isEqualTo(triggered)

                underTest.onOverDiskQuotaPaywallEventConsumed()

                assertThat(awaitItem().overDiskQuotaPaywallEvent).isEqualTo(consumed)
            }
        }

    @ParameterizedTest(name = "exception: {0}")
    @MethodSource("provideQuotaExceptions")
    fun `test that moveNodesToRubbishBin navigates to the storage quota warning when the move fails because of the storage quota`(
        exception: Throwable,
    ) = runTest {
        stubStorageState(StorageState.Red)
        whenever(moveNodesToRubbishUseCase(handles)).thenAnswer { throw exception }

        underTest.moveNodesToRubbishBin(handles)

        verify(navigationEventQueue).emit(
            navKey = eq(
                QuotaWarningUpgradeNavKey(
                    type = QuotaWarningType.Storage,
                    trigger = QuotaWarningTrigger.General,
                )
            ),
            priority = any(),
            navOptions = anyOrNull(),
        )
        verifyNoInteractions(snackBarHandler)
    }

    @Test
    fun `test that moveNodesToRubbishBin does not navigate to the storage quota warning when the move fails because of another error`() =
        runTest {
            stubStorageState(StorageState.Green)
            whenever(moveNodesToRubbishUseCase(handles)).thenAnswer { throw RuntimeException() }

            underTest.moveNodesToRubbishBin(handles)

            verifyNoInteractions(navigationEventQueue)
        }

    @Test
    fun `test that deleteNodes invokes deleteNodesUseCase`() =
        runTest {
            val nodeHandles = handles.map {
                NodeId(it)
            }
            val deleteNode = MoveRequestResult.DeleteMovement(2, 1, handles)

            whenever(deleteNodesUseCase(nodeHandles)).thenReturn(deleteNode)
            whenever(nodeMoveRequestMessageMapper(deleteNode)).thenReturn("Some value")

            underTest.deleteNodes(handles)

            verify(deleteNodesUseCase).invoke(nodeHandles)
            verify(snackBarHandler).postSnackbarMessage("Some value")
        }

    @AfterEach
    fun resetMock() {
        reset(
            deleteNodesUseCase,
            moveNodesToRubbishUseCase,
            nodeMoveRequestMessageMapper,
            snackBarHandler,
            monitorStorageStateEventUseCase,
            navigationEventQueue,
        )
    }

    private fun provideQuotaExceptions() = Stream.of(
        Arguments.of(QuotaExceededMegaException(1)),
        Arguments.of(NotEnoughQuotaMegaException(1, null)),
    )

    private fun stubStorageState(storageState: StorageState) {
        whenever(monitorStorageStateEventUseCase()).thenReturn(
            MutableStateFlow(StorageStateEvent(handle = 1L, storageState = storageState))
        )
    }
}
