package mega.privacy.android.feature.photos.presentation.cuprogress

import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsFinishedReason
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsStatusInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.photos.CameraUploadsTransferType
import mega.privacy.android.domain.entity.transfer.InProgressTransfer
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.domain.usecase.camerauploads.IsCameraUploadsEnabledUseCase
import mega.privacy.android.domain.usecase.camerauploads.MonitorCameraUploadsStatusInfoUseCase
import mega.privacy.android.domain.usecase.thumbnailpreview.GetThumbnailUseCase
import mega.privacy.android.domain.usecase.transfers.active.MonitorCameraUploadsInProgressTransfersUseCase
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

@HiltViewModel
class CameraUploadsProgressViewModel @Inject constructor(
    monitorCameraUploadsInProgressTransfersUseCase: MonitorCameraUploadsInProgressTransfersUseCase,
    monitorCameraUploadsStatusInfoUseCase: MonitorCameraUploadsStatusInfoUseCase,
    isCameraUploadsEnabledUseCase: IsCameraUploadsEnabledUseCase,
    private val getThumbnailUseCase: GetThumbnailUseCase,
    private val fileTypeIconMapper: FileTypeIconMapper,
) : ViewModel() {

    private val transferItemStateFlowMap =
        ConcurrentHashMap<Int, MutableStateFlow<CameraUploadsTransferItemUiState>>()

    private val cuInProgressTransferFlow =
        monitorCameraUploadsInProgressTransfersUseCase().onStart {
            emit(emptyMap())
        }

    // The screen is only reachable while Camera Uploads is enabled, so assume enabled until the preference emits.
    private val cuEnabledFlow = isCameraUploadsEnabledUseCase.monitorCameraUploadsEnabled
        .catch { Timber.e(it, "Failed to monitor the Camera Uploads enabled state") }
        .onStart { emit(true) }
        .distinctUntilChanged()
        .shareIn(viewModelScope, SharingStarted.Lazily, replay = 1)

    // The flow alternates, so every emission after the first one means Camera Uploads was enabled
    // again. This needs [cuEnabledFlow] to be shared with SharingStarted.Lazily, because a restart
    // would replay the first emission and drop the re-enable instead.
    private val cuReEnabledFlow = cuEnabledFlow.filter { it }.drop(1)

    // A re-enable must show the loading state at once, because the worker takes seconds to start
    // and a cancellation is not an outcome: every run cancels the periodic worker.
    // Lazily keeps this collecting, so a re-enable is still observed after a stay in the settings.
    private val cuStatusInfoFlow = merge(
        monitorCameraUploadsStatusInfoUseCase()
            .catch { Timber.e(it, "Failed to monitor the Camera Uploads status") }
            .filterNot { it.isCancelledByApp() },
        cuReEnabledFlow.map { CameraUploadsStatusInfo.Unknown },
    ).onStart {
        emit(CameraUploadsStatusInfo.Unknown)
    }.shareIn(viewModelScope, SharingStarted.Lazily, replay = 1)

    internal val uiState: StateFlow<CameraUploadsProgressUiState> by lazy {
        cameraUploadsProgressUiState().asUiStateFlow(
            scope = viewModelScope,
            initialValue = CameraUploadsProgressUiState(),
        )
    }

    private fun cameraUploadsProgressUiState(): Flow<CameraUploadsProgressUiState> = combine(
        flow = cuInProgressTransferFlow,
        flow2 = cuStatusInfoFlow,
        flow3 = cuEnabledFlow,
    ) { cuInProgressTransfers, cuStatusInfo, isCameraUploadsEnabled ->
        if (isCameraUploadsEnabled) {
            buildCameraUploadsProgressUiState(
                inProgressTransfers = cuInProgressTransfers,
                statusInfo = cuStatusInfo
            )
        } else {
            CameraUploadsProgressUiState(isLoading = false)
        }
    }

    private fun buildCameraUploadsProgressUiState(
        inProgressTransfers: Map<Long, InProgressTransfer>,
        statusInfo: CameraUploadsStatusInfo,
    ): CameraUploadsProgressUiState {
        val transfers = inProgressTransfers.toCUTransferTypes()
        val isLoading: Boolean
        var pendingCount = 0
        when (statusInfo) {
            // No status has arrived yet, or the run has only just started. There is no outcome to
            // report, so the screen waits instead of rendering as if the run had already finished.
            is CameraUploadsStatusInfo.Unknown,
            is CameraUploadsStatusInfo.Started,
            is CameraUploadsStatusInfo.CheckFilesForUpload,
                -> {
                isLoading = transfers.isEmpty()
            }

            is CameraUploadsStatusInfo.UploadProgress -> {
                isLoading = transfers.isEmpty()
                pendingCount = statusInfo.totalToUpload - statusInfo.totalUploaded
            }

            else -> isLoading = false
        }
        return CameraUploadsProgressUiState(
            isLoading = isLoading,
            transfers = transfers,
            pendingCount = pendingCount
        )
    }

    private fun CameraUploadsStatusInfo.isCancelledByApp() =
        this is CameraUploadsStatusInfo.Finished &&
                reason == CameraUploadsFinishedReason.SYSTEM_REASON_CANCELLED_BY_APP

    private fun Map<Long, InProgressTransfer>.toCUTransferTypes(): List<CameraUploadsTransferType> {
        val transfers = values.sortedBy { it.priority }
        val inProgress = transfers.filter { it.state != TransferState.STATE_QUEUED }
        val inQueue = transfers.filter { it.state == TransferState.STATE_QUEUED }
        return buildList {
            if (inProgress.isNotEmpty()) {
                add(CameraUploadsTransferType.InProgress(inProgress))
            }
            if (inQueue.isNotEmpty()) {
                add(CameraUploadsTransferType.InQueue(inQueue))
            }
        }
    }

    internal fun getTransferItemUiState(id: Int): StateFlow<CameraUploadsTransferItemUiState> =
        getTransferMutableItem(id = id)

    internal fun addTransfer(transfer: InProgressTransfer) {
        if (transfer is InProgressTransfer.Download) {
            addNodeTransfer(
                id = transfer.tag,
                fileName = transfer.fileName,
                nodeId = transfer.nodeId
            )
        } else {
            addFileTransfer(
                id = transfer.tag,
                fileName = transfer.fileName,
                localPath = (transfer as InProgressTransfer.Upload).localPath
            )
        }
    }

    private fun addNodeTransfer(id: Int, fileName: String, nodeId: NodeId) {
        viewModelScope.launch {
            val fileTypeResId = getFileTypeIcon(fileName)

            getTransferMutableItem(id = id).update { state ->
                state.copy(fileTypeResId = fileTypeResId)
            }

            runCatching { getThumbnailUseCase(nodeId = nodeId.longValue, allowThrow = true) }
                .onSuccess { thumbnail ->
                    getTransferMutableItem(id = id).update { state ->
                        state.copy(previewUri = thumbnail?.toUri())
                    }
                }.onFailure { Timber.w(it) }
        }
    }

    private fun addFileTransfer(id: Int, fileName: String, localPath: String) {
        viewModelScope.launch {
            val fileTypeResId = getFileTypeIcon(fileName)
            getTransferMutableItem(id = id).update { state ->
                state.copy(
                    fileTypeResId = fileTypeResId,
                    previewUri = localPath.toUri()
                )
            }
        }
    }

    private fun getFileTypeIcon(fileName: String) =
        fileTypeIconMapper(fileName.substringAfterLast('.', ""))

    private fun getTransferMutableItem(id: Int): MutableStateFlow<CameraUploadsTransferItemUiState> =
        transferItemStateFlowMap.getOrPut(id) {
            MutableStateFlow(CameraUploadsTransferItemUiState())
        }
}
