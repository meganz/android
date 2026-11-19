package mega.privacy.android.shared.nodes.dialog.batchrename

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.shared.nodes.dialog.batchrename.mapper.BatchRenameResultMessageMapper
import mega.privacy.android.shared.nodes.dialog.batchrename.model.BatchRenameMode
import mega.privacy.android.shared.nodes.dialog.batchrename.model.BatchRenameTextField
import mega.privacy.android.shared.nodes.dialog.batchrename.model.BatchRenameUiState
import mega.privacy.android.analytics.test.AnalyticsTestExtension
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameResult
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameRule
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameTextPosition
import mega.privacy.android.domain.exception.DotNameException
import mega.privacy.android.domain.exception.InvalidNodeNameException
import mega.privacy.android.domain.usecase.node.GetNodeByHandleUseCase
import mega.privacy.android.domain.usecase.node.ValidateNodeNameCharactersUseCase
import mega.privacy.android.domain.usecase.node.batchrename.BatchRenameNodesUseCase
import mega.privacy.android.domain.usecase.node.batchrename.GetBatchRenameExtensionChangeCountUseCase
import mega.privacy.android.domain.usecase.node.batchrename.GetBatchRenameNameUseCase
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.BatchRenamePartiallyFailedEvent
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
class BatchRenameViewModelTest {

    private lateinit var underTest: BatchRenameViewModel

    private val getNodeByHandleUseCase = mock<GetNodeByHandleUseCase>()
    private val batchRenameNodesUseCase = mock<BatchRenameNodesUseCase>()
    private val validateNodeNameCharactersUseCase = mock<ValidateNodeNameCharactersUseCase>()
    private val snackbarEventQueue = mock<SnackbarEventQueue>()
    private val batchRenameResultMessageMapper = mock<BatchRenameResultMessageMapper>()

    private val firstNode = mock<FileNode> {
        on { id } doReturn NodeId(1L)
        on { this.name } doReturn "IMG_1.jpg"
    }
    private val secondNode = mock<FileNode> {
        on { id } doReturn NodeId(2L)
        on { this.name } doReturn "IMG_2.jpg"
    }

    @BeforeEach
    fun setUp() {
        getNodeByHandleUseCase.stub {
            onBlocking { invoke(eq(1L), any()) } doReturn firstNode
            onBlocking { invoke(eq(2L), any()) } doReturn secondNode
        }
        underTest = BatchRenameViewModel(
            applicationScope = CoroutineScope(UnconfinedTestDispatcher()),
            getNodeByHandleUseCase = getNodeByHandleUseCase,
            getBatchRenameNameUseCase = GetBatchRenameNameUseCase(),
            getBatchRenameExtensionChangeCountUseCase =
                GetBatchRenameExtensionChangeCountUseCase(GetBatchRenameNameUseCase()),
            batchRenameNodesUseCase = batchRenameNodesUseCase,
            validateNodeNameCharactersUseCase = validateNodeNameCharactersUseCase,
            snackbarEventQueue = snackbarEventQueue,
            batchRenameResultMessageMapper = batchRenameResultMessageMapper,
            launchSourceHolder = BatchRenameLaunchSourceHolder().apply {
                put(LAUNCH_ID, listOf(1L, 2L))
            },
            launchId = LAUNCH_ID,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(
            getNodeByHandleUseCase,
            batchRenameNodesUseCase,
            validateNodeNameCharactersUseCase,
            snackbarEventQueue,
            batchRenameResultMessageMapper,
        )
    }

    @Test
    fun `test that uiState has no item when nothing is stored for the launch id`() = runTest {
        underTest = BatchRenameViewModel(
            applicationScope = CoroutineScope(UnconfinedTestDispatcher()),
            getNodeByHandleUseCase = getNodeByHandleUseCase,
            getBatchRenameNameUseCase = GetBatchRenameNameUseCase(),
            getBatchRenameExtensionChangeCountUseCase =
                GetBatchRenameExtensionChangeCountUseCase(GetBatchRenameNameUseCase()),
            batchRenameNodesUseCase = batchRenameNodesUseCase,
            validateNodeNameCharactersUseCase = validateNodeNameCharactersUseCase,
            snackbarEventQueue = snackbarEventQueue,
            batchRenameResultMessageMapper = batchRenameResultMessageMapper,
            launchSourceHolder = BatchRenameLaunchSourceHolder(),
            launchId = LAUNCH_ID,
        )

        underTest.uiState.test {
            assertThat(expectMostRecentItem().itemCount).isEqualTo(0)
        }
    }

    @Test
    fun `test that initial state uses the number of node ids as item count`() = runTest {
        assertThat(underTest.uiState.value.itemCount).isEqualTo(2)
        assertThat(underTest.uiState.value.input.mode).isEqualTo(BatchRenameMode.AddText)
        assertThat(underTest.uiState.value.input.addTextPosition)
            .isEqualTo(BatchRenameTextPosition.AfterName)
    }

    @Test
    fun `test that uiState has no example and rename is disabled when text is empty`() = runTest {
        underTest.uiState.test {
            val state = awaitLoadedState()
            assertThat(state.example).isNull()
            assertThat(state.isRenameEnabled).isFalse()
        }
    }

    @Test
    fun `test that onAddTextChanged shows the example of the first node`() = runTest {
        underTest.uiState.test {
            awaitLoadedState()

            underTest.onAddTextChanged("_old")

            val state = awaitItem()
            assertThat(state.example).isEqualTo("IMG_1_old.jpg")
            assertThat(state.isRenameEnabled).isTrue()
        }
    }

    @Test
    fun `test that onAddTextPositionSelected updates the example`() = runTest {
        underTest.uiState.test {
            awaitLoadedState()
            underTest.onAddTextChanged("old_")
            awaitItem()

            underTest.onAddTextPositionSelected(BatchRenameTextPosition.BeforeName)

            assertThat(awaitItem().example).isEqualTo("old_IMG_1.jpg")
        }
    }

    @Test
    fun `test that rename is disabled when find text is empty in replace mode`() = runTest {
        underTest.uiState.test {
            awaitLoadedState()
            underTest.onAddTextChanged("_old")
            awaitItem()

            underTest.onModeSelected(BatchRenameMode.ReplaceText)

            val state = awaitItem()
            assertThat(state.isRenameEnabled).isFalse()
            assertThat(state.example).isNull()
        }
    }

    @Test
    fun `test that uiState counts the files whose extension the replace changes`() = runTest {
        underTest.uiState.test {
            awaitLoadedState()
            underTest.onModeSelected(BatchRenameMode.ReplaceText)
            awaitItem()

            underTest.onFindTextChanged(".jpg")
            awaitItem()
            underTest.onReplaceWithTextChanged(".png")

            val state = awaitItem()
            assertThat(state.extensionChangeCount).isEqualTo(2)
            assertThat(state.example).isEqualTo("IMG_1.png")
        }
    }

    @Test
    fun `test that rename is disabled when a field has invalid characters`() = runTest {
        whenever(validateNodeNameCharactersUseCase("a/b")).doThrow(InvalidNodeNameException())

        underTest.uiState.test {
            awaitLoadedState()

            underTest.onAddTextChanged("a/b")

            val state = awaitItem()
            assertThat(state.fieldsWithInvalidCharacters)
                .containsExactly(BatchRenameTextField.AddText)
            assertThat(state.isRenameEnabled).isFalse()
        }
    }

    @Test
    fun `test that a dot name in a field is not marked as invalid`() = runTest {
        whenever(validateNodeNameCharactersUseCase(".")).doThrow(DotNameException())

        underTest.uiState.test {
            awaitLoadedState()

            underTest.onAddTextChanged(".")

            assertThat(awaitItem().fieldsWithInvalidCharacters).isEmpty()
        }
    }

    @Test
    fun `test that onRenameConfirmed does nothing when a field has invalid characters`() =
        runTest {
            whenever(validateNodeNameCharactersUseCase("a/b")).doThrow(InvalidNodeNameException())

            underTest.uiState.test {
                awaitLoadedState()
                underTest.onAddTextChanged("a/b")
                awaitItem()

                underTest.onRenameConfirmed()

                cancelAndIgnoreRemainingEvents()
            }

            verify(batchRenameNodesUseCase, never()).invoke(any(), any())
        }

    @Test
    fun `test that onRenameConfirmed renames the nodes and queues the message`() = runTest {
        val result = BatchRenameResult(renamedCount = 2, failedCount = 0, unchangedCount = 0)
        whenever(batchRenameNodesUseCase(any(), any())).thenReturn(result)
        whenever(batchRenameResultMessageMapper(result)).thenReturn("2 items renamed")

        underTest.uiState.test {
            awaitLoadedState()
            underTest.onAddTextChanged("_old")

            underTest.onRenameConfirmed()

            cancelAndIgnoreRemainingEvents()
        }

        verify(batchRenameNodesUseCase).invoke(
            eq(listOf(firstNode, secondNode)),
            eq(BatchRenameRule.AddText("_old", BatchRenameTextPosition.AfterName)),
        )
        verify(snackbarEventQueue).queueMessage("2 items renamed")
    }

    @Test
    fun `test that onRenameConfirmed passes the replace rule`() = runTest {
        whenever(batchRenameNodesUseCase(any(), any())).thenReturn(BatchRenameResult(2, 0, 0))
        whenever(batchRenameResultMessageMapper(any())).thenReturn("")

        underTest.uiState.test {
            awaitLoadedState()
            underTest.onModeSelected(BatchRenameMode.ReplaceText)
            underTest.onFindTextChanged("img")
            underTest.onReplaceWithTextChanged("Trip")

            underTest.onRenameConfirmed()

            cancelAndIgnoreRemainingEvents()
        }

        verify(batchRenameNodesUseCase).invoke(
            any(),
            eq(BatchRenameRule.ReplaceText(find = "img", replaceWith = "Trip")),
        )
    }

    @Test
    fun `test that onRenameConfirmed triggers the started event before the rename ends`() =
        runTest {
            whenever(batchRenameNodesUseCase(any(), any()))
                .doSuspendableAnswer { CompletableDeferred<BatchRenameResult>().await() }

            underTest.uiState.test {
                awaitLoadedState()
                underTest.onAddTextChanged("_old")
                awaitItem()

                underTest.onRenameConfirmed()

                assertThat(awaitItem().renameStartedEvent).isEqualTo(triggered)
            }
            verify(snackbarEventQueue, never()).queueMessage(any<String>())
        }

    @Test
    fun `test that onRenameConfirmed queues the error message when the rename fails`() = runTest {
        whenever(batchRenameNodesUseCase(any(), any())).thenThrow(RuntimeException())

        underTest.uiState.test {
            awaitLoadedState()
            underTest.onAddTextChanged("_old")

            underTest.onRenameConfirmed()

            cancelAndIgnoreRemainingEvents()
        }

        verify(snackbarEventQueue).queueMessage(sharedR.string.general_text_error)
    }

    @Test
    fun `test that onRenameConfirmed does not start a second rename`() = runTest {
        whenever(batchRenameNodesUseCase(any(), any())).thenReturn(BatchRenameResult(2, 0, 0))
        whenever(batchRenameResultMessageMapper(any())).thenReturn("")

        underTest.uiState.test {
            awaitLoadedState()
            underTest.onAddTextChanged("_old")
            awaitItem()

            underTest.onRenameConfirmed()
            underTest.onRenameConfirmed()

            cancelAndIgnoreRemainingEvents()
        }

        verify(batchRenameNodesUseCase).invoke(any(), any())
    }

    @Test
    fun `test that onRenameConfirmed does nothing when the nodes are not loaded`() = runTest {
        underTest.onAddTextChanged("_old")

        underTest.onRenameConfirmed()

        verify(batchRenameNodesUseCase, never()).invoke(any(), any())
        assertThat(underTest.uiState.value.renameStartedEvent).isEqualTo(consumed)
    }

    @Test
    fun `test that onRenameConfirmed tracks the partial failure event when a node fails`() =
        runTest {
            whenever(batchRenameNodesUseCase(any(), any())).thenReturn(BatchRenameResult(1, 1, 0))
            whenever(batchRenameResultMessageMapper(any())).thenReturn("")

            underTest.uiState.test {
                awaitLoadedState()
                underTest.onAddTextChanged("_old")

                underTest.onRenameConfirmed()

                cancelAndIgnoreRemainingEvents()
            }

            assertThat(analyticsExtension.events).containsExactly(BatchRenamePartiallyFailedEvent)
        }

    @Test
    fun `test that onRenameConfirmed tracks no event when every node is renamed`() = runTest {
        whenever(batchRenameNodesUseCase(any(), any())).thenReturn(BatchRenameResult(2, 0, 0))
        whenever(batchRenameResultMessageMapper(any())).thenReturn("")

        underTest.uiState.test {
            awaitLoadedState()
            underTest.onAddTextChanged("_old")

            underTest.onRenameConfirmed()

            cancelAndIgnoreRemainingEvents()
        }

        assertThat(analyticsExtension.events).isEmpty()
    }

    @Test
    fun `test that onRenameStartedEventConsumed resets the started event`() = runTest {
        whenever(batchRenameNodesUseCase(any(), any())).thenReturn(BatchRenameResult(2, 0, 0))
        whenever(batchRenameResultMessageMapper(any())).thenReturn("")

        underTest.uiState.test {
            awaitLoadedState()
            underTest.onAddTextChanged("_old")
            awaitItem()
            underTest.onRenameConfirmed()
            assertThat(awaitItem().renameStartedEvent).isEqualTo(triggered)

            underTest.onRenameStartedEventConsumed()

            assertThat(awaitItem().renameStartedEvent).isEqualTo(consumed)
        }
    }

    /**
     * Awaits the first state. When the input is empty, the state after the nodes load is equal
     * to the initial state, and a StateFlow does not emit an equal value again, so the first item
     * is also the loaded state.
     */
    private suspend fun ReceiveTurbine<BatchRenameUiState>.awaitLoadedState(): BatchRenameUiState =
        awaitItem()

    companion object {
        @JvmField
        @RegisterExtension
        val analyticsExtension = AnalyticsTestExtension()

        private const val LAUNCH_ID = "launch_id"
    }
}
