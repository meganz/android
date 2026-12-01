package mega.privacy.android.shared.nodes.dialog.stopbackup

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.sync.StopBackupFolderAction
import mega.privacy.android.domain.entity.sync.StopBackupResult
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.backup.IsDeconfiguredBackupFolderUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.sync.ConsumeSelectedSyncFolderUseCase
import mega.privacy.android.domain.usecase.sync.StopBackupUseCase
import mega.privacy.android.feature_flags.AppFeatures
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.util.stream.Stream

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class StopBackupDialogViewModelTest {

    private lateinit var underTest: StopBackupDialogViewModel

    private val stopBackupUseCase = mock<StopBackupUseCase>()
    private val consumeSelectedSyncFolderUseCase = mock<ConsumeSelectedSyncFolderUseCase>()
    private val getNodeByIdUseCase = mock<GetNodeByIdUseCase>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val isDeconfiguredBackupFolderUseCase = mock<IsDeconfiguredBackupFolderUseCase>()
    private val snackbarEventQueue = mock<SnackbarEventQueue>()

    private val navKey = StopBackupDialogNavKey(
        syncId = 3L,
        rootNodeId = NodeId(30L),
        folderName = "Backup",
    )
    private val deconfiguredNavKey = navKey.copy(syncId = null)
    private val deconfiguredFolder = mock<TypedFolderNode>()
    private val destination = NodeId(40L)

    @BeforeEach
    fun resetMocks() {
        reset(
            stopBackupUseCase,
            consumeSelectedSyncFolderUseCase,
            getNodeByIdUseCase,
            getFeatureFlagValueUseCase,
            isDeconfiguredBackupFolderUseCase,
            snackbarEventQueue,
        )
    }

    private fun initViewModel() {
        underTest = StopBackupDialogViewModel(
            stopBackupUseCase = stopBackupUseCase,
            consumeSelectedSyncFolderUseCase = consumeSelectedSyncFolderUseCase,
            getNodeByIdUseCase = getNodeByIdUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            isDeconfiguredBackupFolderUseCase = isDeconfiguredBackupFolderUseCase,
            snackbarEventQueue = snackbarEventQueue,
            applicationScope = CoroutineScope(UnconfinedTestDispatcher()),
        )
    }

    @ParameterizedTest(name = "flag value {0}")
    @MethodSource("booleans")
    fun `test that onMoveClicked hides the dialog and opens the picker that the flag selects`(
        value: Boolean,
    ) = runTest {
        whenever(getFeatureFlagValueUseCase(AppFeatures.CloudExplorer)).thenReturn(value)
        initViewModel()

        underTest.onMoveClicked()

        val state = underTest.uiState.value
        assertThat(state.isSelectingDestination).isTrue()
        assertThat(state.openPickerEvent).isEqualTo(triggered(value))
    }

    @Test
    fun `test that onMoveClicked clears an earlier selection before the picker opens`() = runTest {
        initViewModel()

        underTest.onMoveClicked()

        verify(consumeSelectedSyncFolderUseCase).invoke()
    }

    @Test
    fun `test that onMoveClicked opens the picker only once when it is clicked twice`() = runTest {
        initViewModel()
        underTest.onMoveClicked()
        underTest.onOpenPickerEventConsumed()

        underTest.onMoveClicked()

        assertThat(underTest.uiState.value.openPickerEvent).isEqualTo(consumed())
        verify(consumeSelectedSyncFolderUseCase, times(1)).invoke()
    }

    @Test
    fun `test that a selection from an earlier picker is not used as the destination`() =
        runTest {
            initViewModel()
            whenever(consumeSelectedSyncFolderUseCase()).thenReturn(destination, null)

            underTest.onMoveClicked()
            underTest.onShown(navKey)

            assertThat(underTest.uiState.value.closeEvent).isEqualTo(triggered)
            verifyNoInteractions(stopBackupUseCase)
        }

    @Test
    fun `test that the selected destination is applied only once`() = runTest {
        initViewModel()
        underTest.onMoveClicked()
        whenever(consumeSelectedSyncFolderUseCase()).thenReturn(destination)
        whenever(
            stopBackupUseCase(3L, NodeId(30L), StopBackupFolderAction.MoveTo(destination))
        ).thenReturn(StopBackupResult.Moved)

        underTest.onShown(navKey)
        underTest.onShown(navKey)

        verify(stopBackupUseCase, times(1))
            .invoke(3L, NodeId(30L), StopBackupFolderAction.MoveTo(destination))
    }

    @Test
    fun `test that onShown does nothing before the picker opens`() = runTest {
        initViewModel()

        underTest.onShown(navKey)

        verify(consumeSelectedSyncFolderUseCase, never()).invoke()
        assertThat(underTest.uiState.value.closeEvent).isNotEqualTo(triggered)
    }

    @Test
    fun `test that onShown closes the dialog when the picker selected no folder`() = runTest {
        initViewModel()
        underTest.onMoveClicked()
        whenever(consumeSelectedSyncFolderUseCase()).thenReturn(null)

        underTest.onShown(navKey)

        assertThat(underTest.uiState.value.closeEvent).isEqualTo(triggered)
        verify(stopBackupUseCase, never()).invoke(anyOrNull(), any(), any())
    }

    @Test
    fun `test that onShown moves the folder to the selected destination and queues the moved message`() =
        runTest {
            initViewModel()
            underTest.onMoveClicked()
            whenever(consumeSelectedSyncFolderUseCase()).thenReturn(destination)
            whenever(
                stopBackupUseCase(3L, NodeId(30L), StopBackupFolderAction.MoveTo(destination))
            ).thenReturn(StopBackupResult.Moved)
            val folder = mock<TypedFolderNode> { on { name }.thenReturn("Cloud drive") }
            whenever(getNodeByIdUseCase(destination)).thenReturn(folder)

            underTest.onShown(navKey)

            assertThat(underTest.uiState.value.closeEvent).isEqualTo(triggered)
            verify(snackbarEventQueue).queueMessage(
                sharedR.string.sync_snackbar_message_confirm_backup_moved,
                "Cloud drive",
            )
        }

    @ParameterizedTest(name = "{0}")
    @MethodSource("deleteResults")
    fun `test that onDeleteClicked deletes the folder and queues the message of the result`(
        result: StopBackupResult,
        messageId: Int,
    ) = runTest {
        initViewModel()
        whenever(stopBackupUseCase(3L, NodeId(30L), StopBackupFolderAction.Delete))
            .thenReturn(result)

        underTest.onDeleteClicked(navKey)

        assertThat(underTest.uiState.value.closeEvent).isEqualTo(triggered)
        verify(snackbarEventQueue).queueMessage(messageId)
    }

    @Test
    fun `test that onDeleteClicked stops the backup only once when it is clicked twice`() =
        runTest {
            initViewModel()
            whenever(stopBackupUseCase(3L, NodeId(30L), StopBackupFolderAction.Delete))
                .thenReturn(StopBackupResult.Deleted)

            underTest.onDeleteClicked(navKey)
            underTest.onDeleteClicked(navKey)

            verify(stopBackupUseCase, times(1)).invoke(3L, NodeId(30L), StopBackupFolderAction.Delete)
        }

    @Test
    fun `test that onDeleteClicked queues no message when stopping the backup fails`() = runTest {
        initViewModel()
        whenever(stopBackupUseCase(3L, NodeId(30L), StopBackupFolderAction.Delete))
            .thenThrow(RuntimeException())

        underTest.onDeleteClicked(navKey)

        assertThat(underTest.uiState.value.closeEvent).isEqualTo(triggered)
        verifyNoInteractions(snackbarEventQueue)
    }

    @Test
    fun `test that onShown moves a folder with no backup and queues the folder moved message`() =
        runTest {
            initViewModel()
            underTest.onMoveClicked()
            whenever(consumeSelectedSyncFolderUseCase()).thenReturn(destination)
            whenever(
                stopBackupUseCase(null, NodeId(30L), StopBackupFolderAction.MoveTo(destination))
            ).thenReturn(StopBackupResult.Moved)
            val folder = mock<TypedFolderNode> { on { name }.thenReturn("Cloud drive") }
            whenever(getNodeByIdUseCase(destination)).thenReturn(folder)

            underTest.onShown(deconfiguredNavKey)

            verify(snackbarEventQueue).queueMessage(
                sharedR.string.sync_snackbar_message_backup_folder_moved,
                "Cloud drive",
            )
        }

    @Test
    fun `test that onDeleteClicked deletes a folder with no backup and queues the folder deleted message`() =
        runTest {
            initViewModel()
            stubFolderIsDeconfigured(true)
            whenever(stopBackupUseCase(null, NodeId(30L), StopBackupFolderAction.Delete))
                .thenReturn(StopBackupResult.Deleted)

            underTest.onDeleteClicked(deconfiguredNavKey)

            assertThat(underTest.uiState.value.closeEvent).isEqualTo(triggered)
            verify(snackbarEventQueue).queueMessage(
                sharedR.string.sync_snackbar_message_backup_folder_deleted
            )
        }

    @Test
    fun `test that onDeleteClicked does not delete a folder with no backup when a backup now uses it`() =
        runTest {
            initViewModel()
            stubFolderIsDeconfigured(false)

            underTest.onDeleteClicked(deconfiguredNavKey)

            assertThat(underTest.uiState.value.closeEvent).isEqualTo(triggered)
            verify(stopBackupUseCase, never()).invoke(anyOrNull(), any(), any())
            verify(snackbarEventQueue).queueMessage(sharedR.string.general_text_error)
        }

    @Test
    fun `test that onDeleteClicked does not delete a folder with no backup when the check fails`() =
        runTest {
            initViewModel()
            whenever(getNodeByIdUseCase(NodeId(30L))).thenReturn(deconfiguredFolder)
            whenever(isDeconfiguredBackupFolderUseCase(deconfiguredFolder))
                .thenThrow(RuntimeException())

            underTest.onDeleteClicked(deconfiguredNavKey)

            verify(stopBackupUseCase, never()).invoke(anyOrNull(), any(), any())
            verify(snackbarEventQueue).queueMessage(sharedR.string.general_text_error)
        }

    @Test
    fun `test that onDeleteClicked does not delete a folder with no backup when the folder is not found`() =
        runTest {
            initViewModel()
            whenever(getNodeByIdUseCase(NodeId(30L))).thenReturn(null)

            underTest.onDeleteClicked(deconfiguredNavKey)

            verify(stopBackupUseCase, never()).invoke(anyOrNull(), any(), any())
            verifyNoInteractions(isDeconfiguredBackupFolderUseCase)
            verify(snackbarEventQueue).queueMessage(sharedR.string.general_text_error)
        }

    @Test
    fun `test that onDeleteClicked queues the error message when deleting a folder with no backup fails`() =
        runTest {
            initViewModel()
            stubFolderIsDeconfigured(true)
            whenever(stopBackupUseCase(null, NodeId(30L), StopBackupFolderAction.Delete))
                .thenThrow(RuntimeException())

            underTest.onDeleteClicked(deconfiguredNavKey)

            verify(snackbarEventQueue).queueMessage(sharedR.string.general_text_error)
        }

    @Test
    fun `test that onShown queues the error message when moving a folder with no backup fails`() =
        runTest {
            initViewModel()
            underTest.onMoveClicked()
            whenever(consumeSelectedSyncFolderUseCase()).thenReturn(destination)
            whenever(
                stopBackupUseCase(null, NodeId(30L), StopBackupFolderAction.MoveTo(destination))
            ).thenThrow(RuntimeException())

            underTest.onShown(deconfiguredNavKey)

            verify(snackbarEventQueue).queueMessage(sharedR.string.general_text_error)
            verifyNoInteractions(isDeconfiguredBackupFolderUseCase)
        }

    private suspend fun stubFolderIsDeconfigured(isDeconfigured: Boolean) {
        whenever(getNodeByIdUseCase(NodeId(30L))).thenReturn(deconfiguredFolder)
        whenever(isDeconfiguredBackupFolderUseCase(deconfiguredFolder)).thenReturn(isDeconfigured)
    }

    @Test
    fun `test that onCloseEventConsumed resets the close event`() = runTest {
        initViewModel()
        underTest.onDeleteClicked(navKey)

        underTest.onCloseEventConsumed()

        underTest.uiState.test {
            assertThat(awaitItem().closeEvent).isNotEqualTo(triggered)
        }
    }

    private fun booleans() = Stream.of(Arguments.of(true), Arguments.of(false))

    private fun deleteResults() = Stream.of(
        Arguments.of(
            StopBackupResult.Deleted,
            sharedR.string.sync_snackbar_message_confirm_backup_deleted,
        ),
        Arguments.of(
            StopBackupResult.Stopped,
            sharedR.string.sync_snackbar_message_confirm_backup_stopped,
        ),
        Arguments.of(
            StopBackupResult.DestinationHasSameName,
            sharedR.string.create_new_folder_dialog_error_existing_folder,
        ),
    )
}
