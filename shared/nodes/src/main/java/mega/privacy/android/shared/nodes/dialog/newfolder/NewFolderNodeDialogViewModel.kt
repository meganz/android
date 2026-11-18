package mega.privacy.android.shared.nodes.dialog.newfolder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.node.CreateFolderNodeUseCase
import mega.privacy.android.domain.usecase.node.ValidateNodeNameUseCase
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.resources.R as sharedR
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel for the new folder dialog.
 * Handles validation and folder creation.
 */
@HiltViewModel
class NewFolderNodeDialogViewModel @Inject constructor(
    private val validateNodeNameUseCase: ValidateNodeNameUseCase,
    private val createFolderNodeUseCase: CreateFolderNodeUseCase,
    private val getRootNodeUseCase: GetRootNodeUseCase,
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    private val snackbarEventQueue: SnackbarEventQueue,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NewFolderDialogUiState())
    val uiState: StateFlow<NewFolderDialogUiState> = _uiState.asStateFlow()

    private var createFolderJob: Job? = null

    init {
        viewModelScope.launch {
            monitorConnectivityUseCase()
                .filter { isConnected -> !isConnected }
                .collect { _uiState.update { it.copy(dismissOnDisconnectionEvent = triggered) } }
        }
    }

    /**
     * Creates a folder after validation. A call is ignored while a creation is running, so that
     * repeated taps on the Create button create one folder only.
     *
     * When the creation fails, the dialog is closed with a null folder, because the dialog and
     * the keyboard cover the snackbar that reports the failure.
     *
     * @param folderName The folder name to create
     * @param parentNodeId The parent node ID where the folder will be created
     */
    fun createFolder(
        folderName: String,
        parentNodeId: NodeId,
    ) {
        if (createFolderJob?.isActive == true) return
        createFolderJob = viewModelScope.launch {
            runCatching {
                val trimmedFolderName = folderName.trim()
                val parentOrRootNodeId =
                    if (parentNodeId.longValue != -1L) parentNodeId else getRootNodeUseCase()?.id
                validateNodeNameUseCase(trimmedFolderName, parentOrRootNodeId)
                runCatching { createFolderNodeUseCase(folderName, parentOrRootNodeId) }
                    .getOrNull()
            }.onSuccess { folderId ->
                if (folderId != null) {
                    _uiState.update { it.copy(folderCreatedEvent = triggered(folderId)) }
                    snackbarEventQueue.queueMessage(sharedR.string.folder_created_success_message)
                } else {
                    _uiState.update { it.copy(folderCreatedEvent = triggered(null)) }
                    snackbarEventQueue.queueMessage(sharedR.string.folder_not_created_error_message)
                }
            }.onFailure { e ->
                Timber.e(e)
                _uiState.update { it.copy(errorEvent = triggered(e)) }
            }
        }
    }

    /**
     * Clears the error message.
     */
    fun clearError() {
        _uiState.update { it.copy(errorEvent = consumed()) }
    }

    /**
     * Clears the folder created event.
     */
    fun clearFolderCreatedEvent() {
        _uiState.update { it.copy(folderCreatedEvent = consumed()) }
    }

    /**
     * Clears the dismiss-on-disconnection event.
     */
    fun clearDismissOnDisconnectionEvent() {
        _uiState.update { it.copy(dismissOnDisconnectionEvent = consumed) }
    }
}

const val INVALID_CHARACTERS = "\" * / : < > ? \\ |"