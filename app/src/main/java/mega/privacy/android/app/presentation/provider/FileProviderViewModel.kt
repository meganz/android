package mega.privacy.android.app.presentation.provider

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.app.presentation.extensions.getState
import mega.privacy.android.app.providers.AttachDownloadResult
import mega.privacy.android.app.providers.AttachDownloadTracker
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsRestartMode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.transfer.TransferEvent
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.GetRootNodeIdUseCase
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import mega.privacy.android.domain.usecase.account.SetUserHasLoggedInUseCase
import mega.privacy.android.domain.usecase.filenode.IsValidNodeFileUseCase
import mega.privacy.android.domain.usecase.network.IsConnectedToInternetUseCase
import mega.privacy.android.domain.usecase.node.GetFilePreviewDownloadPathUseCase
import mega.privacy.android.domain.usecase.node.GetNodePreviewFileUseCase
import mega.privacy.android.domain.usecase.transfers.MonitorTransferEventsUseCase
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
    private val monitorTransferEventsUseCase: MonitorTransferEventsUseCase,
    private val getFilePreviewDownloadPathUseCase: GetFilePreviewDownloadPathUseCase,
    private val getNodePreviewFileUseCase: GetNodePreviewFileUseCase,
    private val isValidNodeFileUseCase: IsValidNodeFileUseCase,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FileProviderUiState())

    /**
     * Ui state flow
     */
    val uiState = _uiState.asStateFlow()

    private val attachDownloadTracker = AttachDownloadTracker()
    private val attachFilePaths = mutableListOf<String>()
    private var isSingleFileAttach = false

    init {
        viewModelScope.launch {
            runCatching { getRootNodeIdUseCase()?.longValue ?: INVALID_HANDLE }
                .onSuccess { handle -> _uiState.update { it.copy(cloudRootHandle = handle) } }
                .onFailure { Timber.e(it, "Failed to fetch cloud root handle") }
        }
        viewModelScope.launch {
            monitorTransferEventsUseCase()
                .filterIsInstance<TransferEvent.TransferFinishEvent>()
                .catch { Timber.e(it) }
                .collect { onTransferFinish(it) }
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
     * Starts an attach of the selected files. The attach state is kept here, so that it is not lost
     * when the Activity is created again, for example after a rotation.
     *
     * @param nodeHandles Handles of the selected file nodes.
     * @param localFilePaths Paths of the files that are ready without a download, by node handle.
     * @param isSingleFile True if the user selected one file.
     */
    fun startAttach(
        nodeHandles: List<Long>,
        localFilePaths: Map<Long, String>,
        isSingleFile: Boolean,
    ) {
        _uiState.update { it.copy(isAttachInProgress = true) }
        viewModelScope.launch {
            isSingleFileAttach = isSingleFile
            attachFilePaths.clear()
            val readyFilePaths = linkedMapOf<Long, String>()
            val nodesToDownload = linkedMapOf<Long, TypedNode>()
            for (handle in nodeHandles.distinct()) {
                val readyPath = localFilePaths[handle]
                if (readyPath != null) {
                    readyFilePaths[handle] = readyPath
                    continue
                }
                val node = getNode(handle) ?: continue
                val localCopyPath = getValidLocalFilePath(node)
                if (localCopyPath != null) {
                    readyFilePaths[handle] = localCopyPath
                } else {
                    nodesToDownload[handle] = node
                }
            }
            val destinationFolder = runCatching { getFilePreviewDownloadPathUseCase() }
                .onFailure { Timber.e(it, "Failed to get the attach download folder") }
                .getOrNull()
            if (destinationFolder == null) {
                attachDownloadTracker.cancel()
            } else {
                attachDownloadTracker.start(
                    readyFilePaths.keys + nodesToDownload.keys,
                    destinationFolder,
                )
            }
            readyFilePaths.forEach { (handle, path) ->
                attachDownloadTracker.onLocalFileReady(handle)
                attachFilePaths.add(path)
            }
            if (attachDownloadTracker.isAttachInProgress) {
                startDownload(nodesToDownload.values.toList())
            } else {
                finishAttach()
            }
        }
    }

    private suspend fun getNode(handle: Long): TypedNode? =
        runCatching { getNodeByIdUseCase(NodeId(handle)) }
            .onFailure { Timber.e(it, "Failed to get the selected node") }
            .getOrNull()

    /**
     * Gets a local file of the node that the app already has, for example the offline copy.
     * The file must have the same size and fingerprint as the node, so that an old copy is not
     * returned instead of the selected file.
     */
    private suspend fun getValidLocalFilePath(node: TypedNode): String? {
        val fileNode = node as? TypedFileNode ?: return null
        return runCatching {
            getNodePreviewFileUseCase(fileNode)
                ?.takeIf { isValidNodeFileUseCase(fileNode, it) }
                ?.path
        }.onFailure { Timber.w(it, "Failed to get the local file of the node") }.getOrNull()
    }

    private fun startDownload(nodes: List<TypedNode>) {
        val triggerEvent = TransferTriggerEvent.StartDownloadForAttach(nodes = nodes)
        _uiState.update {
            it.copy(startDownloadEvent = triggered(triggerEvent))
        }
    }

    private fun onTransferFinish(event: TransferEvent.TransferFinishEvent) {
        val result = attachDownloadTracker.onTransferFinish(
            transfer = event.transfer,
            isSuccess = event.error == null,
        )
        when (result) {
            AttachDownloadResult.Ignored -> return
            AttachDownloadResult.Failed -> Timber.w(event.error, "Attach download failed")
            AttachDownloadResult.Accepted -> attachFilePaths.add(event.transfer.localPath)
        }
        if (!attachDownloadTracker.isAttachInProgress) {
            finishAttach()
        }
    }

    private fun finishAttach() {
        val result = AttachResult(
            filePaths = attachFilePaths.toList(),
            isSingleFile = isSingleFileAttach,
        )
        _uiState.update {
            it.copy(isAttachInProgress = false, attachResultEvent = triggered(result))
        }
    }

    /**
     * Consume attach result event
     */
    fun consumeAttachResultEvent() {
        _uiState.update { it.copy(attachResultEvent = consumed()) }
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