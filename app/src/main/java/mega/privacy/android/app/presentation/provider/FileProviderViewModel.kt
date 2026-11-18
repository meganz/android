package mega.privacy.android.app.presentation.provider

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.app.presentation.extensions.getState
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsRestartMode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.GetRootNodeIdUseCase
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import mega.privacy.android.domain.usecase.account.SetUserHasLoggedInUseCase
import mega.privacy.android.domain.usecase.network.IsConnectedToInternetUseCase
import mega.privacy.android.domain.usecase.workers.StopCameraUploadsUseCase
import nz.mega.sdk.MegaApiJava.INVALID_HANDLE
import timber.log.Timber
import javax.inject.Inject

/**
 * View Model for [mega.privacy.android.app.providers.FileProviderActivity]
 */
@HiltViewModel
class FileProviderViewModel @Inject constructor(
    private val monitorStorageStateEventUseCase: MonitorStorageStateEventUseCase,
    private val isConnectedToInternetUseCase: IsConnectedToInternetUseCase,
    private val stopCameraUploadsUseCase: StopCameraUploadsUseCase,
    private val getNodeByIdUseCase: GetNodeByIdUseCase,
    private val getRootNodeIdUseCase: GetRootNodeIdUseCase,
    private val setUserHasLoggedInUseCase: SetUserHasLoggedInUseCase,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FileProviderUiState())

    /**
     * Ui state flow
     */
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { getRootNodeIdUseCase()?.longValue ?: INVALID_HANDLE }
                .onSuccess { handle -> _uiState.update { it.copy(cloudRootHandle = handle) } }
                .onFailure { Timber.e(it, "Failed to fetch cloud root handle") }
        }
    }

    /**
     * Returns the cached cloud drive root handle, or [INVALID_HANDLE] if it has not yet been
     * initialised.
     */
    fun getCloudRootHandle(): Long = _uiState.value.cloudRootHandle

    /**
     * Get latest value of [StorageState]
     */
    fun getStorageState() = monitorStorageStateEventUseCase.getState()

    /**
     * Stop camera uploads
     */
    fun stopCameraUploads() = viewModelScope.launch {
        runCatching { stopCameraUploadsUseCase(CameraUploadsRestartMode.StopAndDisable) }
            .onFailure { Timber.d(it) }
    }

    /**
     * Save that the user has logged in, so that the first launch flow does not show again.
     *
     * Uses [applicationScope], because the caller deletes the legacy preferences first, and the
     * write must complete also when the Activity closes.
     */
    fun setUserHasLoggedIn() = applicationScope.launch {
        runCatching { setUserHasLoggedInUseCase() }
            .onFailure { Timber.e(it, "Failed to save that the user has logged in") }
    }

    /**
     * Is connected
     */
    fun isConnected() = isConnectedToInternetUseCase()

    /**
     * Start downloading the selected nodes
     */
    fun startDownload(nodeIds: List<NodeId>) {
        viewModelScope.launch {
            val nodes = nodeIds.mapNotNull { getNodeByIdUseCase(it) }
            val triggerEvent = TransferTriggerEvent.StartDownloadForAttach(nodes = nodes)
            _uiState.update {
                it.copy(startDownloadEvent = triggered(triggerEvent))
            }
        }
    }

    /**
     * Consume transfer trigger event
     */
    fun consumeTransferTriggerEvent() {
        _uiState.update {
            it.copy(startDownloadEvent = consumed())
        }
    }
}