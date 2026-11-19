package mega.privacy.android.app.presentation.transfers.model.completed

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.data.extensions.toUri
import mega.privacy.android.data.extensions.toUriPath
import mega.privacy.android.data.mapper.FileTypeInfoMapper
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.entity.transfer.CompletedTransfer
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.file.DoesUriPathExistsUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.node.GetNodeByHandleUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInRubbishBinUseCase
import mega.privacy.android.domain.usecase.offline.GetOfflineNodeInformationByNodeIdUseCase
import mega.privacy.android.domain.usecase.shares.GetNodeAccessPermission
import mega.privacy.android.domain.usecase.transfers.completed.DeleteCompletedTransferUseCase
import mega.privacy.android.domain.usecase.transfers.completed.GetDownloadDocumentFileUseCase
import mega.privacy.android.domain.usecase.transfers.completed.GetDownloadParentDocumentFileUseCase
import timber.log.Timber
import java.io.File
import javax.inject.Inject

/**
 * ViewModel for completed transfer actions.
 *
 * @property uiState The UI state for completed transfer actions.
 */
@HiltViewModel
class CompletedTransferActionsViewModel @Inject constructor(
    private val getNodeAccessPermission: GetNodeAccessPermission,
    private val getDownloadParentDocumentFileUseCase: GetDownloadParentDocumentFileUseCase,
    private val getDownloadDocumentFileUseCase: GetDownloadDocumentFileUseCase,
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    private val deleteCompletedTransferUseCase: DeleteCompletedTransferUseCase,
    private val getNodeByHandleUseCase: GetNodeByHandleUseCase,
    private val fileTypeInfoMapper: FileTypeInfoMapper,
    private val getOfflineNodeInformationByNodeIdUseCase: GetOfflineNodeInformationByNodeIdUseCase,
    private val isNodeInRubbishBinUseCase: IsNodeInRubbishBinUseCase,
    private val doesUriPathExistsUseCase: DoesUriPathExistsUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CompletedTransferActionsUiState())
    val uiState = _uiState.asStateFlow()

    init {
        monitorConnectivity()
    }

    private fun monitorConnectivity() {
        viewModelScope.launch {
            monitorConnectivityUseCase()
                .catch { Timber.e(it) }
                .collectLatest { isOnline -> _uiState.update { it.copy(isOnline = isOnline) } }
        }
    }

    /**
     * Check completed transfer to the view model state.
     *
     * @param openUploadsFromLocalFile True to offer Open with for an upload whose local file still
     * exists. Only the caller knows that the local path of an upload is the user's own file and not
     * a temporary copy, as it is for a sync.
     */
    fun checkCompletedTransferActions(
        completedTransfer: CompletedTransfer,
        openUploadsFromLocalFile: Boolean = false,
    ) {
        with(completedTransfer) {
            _uiState.update { state ->
                state.copy(
                    completedTransfer = this,
                    parentUri = null,
                    fileUri = null,
                    isNodeInRubbishBin = false,
                    node = null,
                    canOpenUploadedFile = false,
                )
            }

            fetchNode(handle)
            checkShareOption(handle)

            if (isContentUriDownload) {
                getParentDocumentFile(path)
                getDocumentFile(path, fileName)
            } else if (openUploadsFromLocalFile && type.isUploadType()) {
                checkUploadedLocalFile(this)
            }
        }
    }

    /**
     * A file path is checked directly. A content URI is resolved to its document, which Open with
     * then uses, as for a download.
     */
    private fun checkUploadedLocalFile(completedTransfer: CompletedTransfer) {
        viewModelScope.launch {
            runCatching {
                with(completedTransfer) {
                    if (originalPath.startsWith(File.separator)) {
                        doesUriPathExistsUseCase(UriPath(originalPath))
                    } else {
                        getDownloadDocumentFileUseCase(path, fileName)?.uri?.toUri()
                            ?.also { fileUri -> _uiState.update { it.copy(fileUri = fileUri) } } != null
                    }
                }
            }.onSuccess { exists ->
                _uiState.update { it.copy(canOpenUploadedFile = exists) }
            }.onFailure {
                Timber.e("Error checking the local file of an upload: $it")
            }
        }
    }

    private fun fetchNode(transferHandle: Long) {
        viewModelScope.launch {
            runCatching {
                if (!isNodeInRubbishBinUseCase(NodeId(transferHandle))) {
                    getNodeByHandleUseCase(transferHandle)
                } else {
                    null
                }
            }.onSuccess { node ->
                _uiState.update { it.copy(node = node) }
            }.onFailure {
                Timber.e("Error fetching node: $it")
            }
        }
    }

    private fun checkShareOption(transferHandle: Long) {
        viewModelScope.launch {
            runCatching {
                getNodeAccessPermission(NodeId(transferHandle))
            }.onSuccess { accessPermission ->
                _uiState.update { it.copy(amINodeOwner = accessPermission == AccessPermission.OWNER) }
            }.onFailure {
                Timber.e("Error getting access permission: $it")
            }
        }
    }

    private fun getParentDocumentFile(path: String) {
        viewModelScope.launch {
            runCatching {
                getDownloadParentDocumentFileUseCase(path)
            }.onSuccess { parentDocumentFile ->
                _uiState.update { state -> state.copy(parentUri = parentDocumentFile?.uri?.toUri()) }
            }.onFailure {
                Timber.e("Error getting parent document file: $it")
            }
        }
    }

    private fun getDocumentFile(path: String, fileName: String) {
        viewModelScope.launch {
            runCatching {
                getDownloadDocumentFileUseCase(path, fileName)
            }.onSuccess { documentFile ->
                _uiState.update { it.copy(fileUri = documentFile?.uri?.toUri()) }
            }.onFailure {
                Timber.e("Error getting document file: $it")
            }
        }
    }

    /**
     * Open with action for completed transfer.
     */
    fun openWith(completedTransfer: CompletedTransfer) {
        val fileType = fileTypeInfoMapper(completedTransfer.fileName).mimeType

        if (completedTransfer.originalPath.startsWith(File.separator)) {
            File(completedTransfer.originalPath).let { localFile ->
                if (localFile.exists()) {
                    triggerOpenWith(file = localFile, fileType = fileType)
                } else {
                    triggerOpenWith()
                }
            }
        } else {
            uiState.value.fileUri?.let { fileUri ->
                triggerOpenWith(uri = fileUri, fileType = fileType)
            } ?: triggerOpenWith()
        }
    }

    private fun triggerOpenWith(file: File? = null, uri: Uri? = null, fileType: String? = null) {
        _uiState.update { state ->
            state.copy(
                openWithEvent = triggered(
                    OpenWithEvent(
                        file = file,
                        uri = uri,
                        fileType = fileType
                    )
                )
            )
        }
    }

    /**
     * Consume the open with event.
     */
    fun onConsumeOpenWithEvent() {
        _uiState.update { state -> state.copy(openWithEvent = consumed()) }
    }

    /**
     * View in folder action
     */
    fun onViewInFolder(completedTransfer: CompletedTransfer) {
        viewModelScope.launch {
            val viewInFolderEvent = if (completedTransfer.type.isDownloadType()) {
                if (completedTransfer.isOffline == true) {
                    getOfflineNodeInformationByNodeIdUseCase(NodeId(completedTransfer.parentHandle))?.let { offlineInfo ->
                        ViewInFolderEvent.DownloadToOffline(
                            fileName = completedTransfer.fileName,
                            parentNodeOfflineId = offlineInfo.id,
                            title = offlineInfo.name,
                            path = completedTransfer.path
                        )
                    }
                } else {
                    ViewInFolderEvent.Download(
                        fileName = completedTransfer.fileName,
                        uriPath = _uiState.value.parentUri
                            ?.takeUnless { it.toString().isBlank() }
                            ?.toUriPath()
                            ?: completedTransfer.path.toUriPath()
                    )
                }
            } else {
                ViewInFolderEvent.Upload(
                    completedTransfer.fileName,
                    NodeId(
                        uiState.value.node?.parentId?.longValue
                            ?: completedTransfer.parentHandle
                    )
                )
            }
            _uiState.update { state ->
                state.copy(
                    viewInFolderEvent = triggered(
                        viewInFolderEvent ?: ViewInFolderEvent.NotFound
                    )
                )
            }
        }
    }

    /**
     * Share link action for completed transfer.
     */
    fun shareLink() {
        _uiState.update { state ->
            state.copy(shareLinkEvent = triggered(ShareLinkEvent(state.node)))
        }
    }

    /**
     * Consume the share link event.
     */
    fun onConsumeShareLinkEvent() {
        _uiState.update { state -> state.copy(shareLinkEvent = consumed()) }
    }

    /**
     * Consume the view in folder event.
     */
    fun onConsumeViewInFolder() {
        _uiState.update { state -> state.copy(viewInFolderEvent = consumed()) }
    }

    /**
     * Clear completed transfer action.
     */
    fun clearTransfer(completedTransfer: CompletedTransfer) {
        viewModelScope.launch {
            runCatching { deleteCompletedTransferUseCase(completedTransfer, false) }
                .onFailure { Timber.e(it) }
        }
    }
}