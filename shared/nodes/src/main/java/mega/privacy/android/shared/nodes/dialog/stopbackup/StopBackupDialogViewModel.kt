package mega.privacy.android.shared.nodes.dialog.stopbackup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import dagger.hilt.android.lifecycle.HiltViewModel
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.StopBackupFolderAction
import mega.privacy.android.domain.entity.sync.StopBackupResult
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.backup.IsDeconfiguredBackupFolderUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.sync.ConsumeSelectedSyncFolderUseCase
import mega.privacy.android.domain.usecase.sync.StopBackupUseCase
import mega.privacy.android.feature_flags.AppFeatures
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.resources.R as sharedR
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel of [StopBackupDialog].
 *
 * The dialog stays on the back stack under the destination picker, because the picker only saves
 * the selected folder. When the dialog shows again, [onShown] reads that folder.
 */
@HiltViewModel
class StopBackupDialogViewModel @Inject constructor(
    private val stopBackupUseCase: StopBackupUseCase,
    private val consumeSelectedSyncFolderUseCase: ConsumeSelectedSyncFolderUseCase,
    private val getNodeByIdUseCase: GetNodeByIdUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val isDeconfiguredBackupFolderUseCase: IsDeconfiguredBackupFolderUseCase,
    private val snackbarEventQueue: SnackbarEventQueue,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StopBackupDialogUiState())
    val uiState: StateFlow<StopBackupDialogUiState> = _uiState.asStateFlow()

    private var isStopping = false

    private val useCloudExplorerPicker = viewModelScope.async {
        runCatching { getFeatureFlagValueUseCase(AppFeatures.CloudExplorer) }
            .onFailure { Timber.e(it) }
            .getOrDefault(false)
    }

    /**
     * Hides the dialog, then opens the destination picker. A tap after the first tap, or while the
     * backup stops, does nothing.
     */
    fun onMoveClicked() {
        if (_uiState.value.isSelectingDestination || isStopping) return
        _uiState.update { it.copy(isSelectingDestination = true) }
        viewModelScope.launch {
            // Discards a folder that an earlier picker saved, so that it cannot become the destination.
            runCatching { consumeSelectedSyncFolderUseCase() }.onFailure { Timber.e(it) }
            val isCloudExplorer = useCloudExplorerPicker.await()
            _uiState.update { it.copy(openPickerEvent = triggered(isCloudExplorer)) }
        }
    }

    /**
     * Marks the open picker event as consumed.
     */
    fun onOpenPickerEventConsumed() {
        _uiState.update { it.copy(openPickerEvent = consumed()) }
    }

    /**
     * Must be called each time the dialog is resumed. After the destination picker closes, stops
     * the backup and moves its folder to the selected destination, or closes the dialog when the
     * user selected no folder.
     */
    fun onShown(navKey: StopBackupDialogNavKey) {
        if (!_uiState.value.isSelectingDestination) return
        viewModelScope.launch {
            val destination = runCatching { consumeSelectedSyncFolderUseCase() }
                .onFailure { Timber.e(it) }
                .getOrNull()
            if (destination == null) {
                close()
            } else {
                stopBackup(navKey, StopBackupFolderAction.MoveTo(destination))
            }
        }
    }

    /**
     * Deletes the folder permanently and stops the backup.
     */
    fun onDeleteClicked(navKey: StopBackupDialogNavKey) =
        stopBackup(navKey, StopBackupFolderAction.Delete)

    /**
     * Marks the close event as consumed.
     */
    fun onCloseEventConsumed() {
        _uiState.update { it.copy(closeEvent = consumed) }
    }

    private fun stopBackup(navKey: StopBackupDialogNavKey, folderAction: StopBackupFolderAction) {
        if (isStopping) return
        isStopping = true
        close()
        // `viewModelScope` is cancelled when the dialog closes, and the backup must still stop.
        applicationScope.launch {
            val isDeconfigured = navKey.syncId == null
            runCatching {
                if (isDeconfigured && folderAction == StopBackupFolderAction.Delete) {
                    check(isStillDeconfigured(navKey.rootNodeId)) {
                        "A backup uses the folder, so it is not deleted"
                    }
                }
                val result = stopBackupUseCase(
                    syncId = navKey.syncId,
                    rootNodeId = navKey.rootNodeId,
                    folderAction = folderAction,
                )
                queueResultMessage(
                    result = result,
                    folderAction = folderAction,
                    isDeconfigured = isDeconfigured,
                )
            }.onFailure { error ->
                if (error is CancellationException) throw error
                Timber.e(error)
                // With a sync id the use case reports most failures as a stopped backup.
                if (isDeconfigured) {
                    snackbarEventQueue.queueMessage(sharedR.string.general_text_error)
                }
            }
        }
    }

    // A delete is permanent, so the folder is checked again just before it.
    private suspend fun isStillDeconfigured(rootNodeId: NodeId): Boolean =
        getNodeByIdUseCase(rootNodeId)?.let { isDeconfiguredBackupFolderUseCase(it) } == true

    private suspend fun queueResultMessage(
        result: StopBackupResult,
        folderAction: StopBackupFolderAction,
        isDeconfigured: Boolean,
    ) = when (result) {
        StopBackupResult.Moved -> snackbarEventQueue.queueMessage(
            if (isDeconfigured) {
                sharedR.string.sync_snackbar_message_backup_folder_moved
            } else {
                sharedR.string.sync_snackbar_message_confirm_backup_moved
            },
            (folderAction as? StopBackupFolderAction.MoveTo)?.destination?.name().orEmpty(),
        )

        StopBackupResult.Deleted -> snackbarEventQueue.queueMessage(
            if (isDeconfigured) {
                sharedR.string.sync_snackbar_message_backup_folder_deleted
            } else {
                sharedR.string.sync_snackbar_message_confirm_backup_deleted
            }
        )

        StopBackupResult.DestinationHasSameName -> snackbarEventQueue.queueMessage(
            sharedR.string.create_new_folder_dialog_error_existing_folder
        )

        StopBackupResult.Stopped -> snackbarEventQueue.queueMessage(
            sharedR.string.sync_snackbar_message_confirm_backup_stopped
        )
    }

    private suspend fun NodeId.name(): String? =
        runCatching { getNodeByIdUseCase(this)?.name }.onFailure { Timber.e(it) }.getOrNull()

    private fun close() {
        _uiState.update { it.copy(closeEvent = triggered) }
    }
}
