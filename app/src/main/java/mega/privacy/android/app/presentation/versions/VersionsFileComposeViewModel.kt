package mega.privacy.android.app.presentation.versions

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.app.R
import mega.privacy.android.app.presentation.versions.mapper.VersionFileOpenTypeMapper
import mega.privacy.android.app.presentation.versions.mapper.VersionItemUiModelMapper
import mega.privacy.android.app.presentation.versions.model.VersionFileOpenAction
import mega.privacy.android.app.presentation.versions.model.VersionFileOpenType
import mega.privacy.android.app.presentation.versions.model.VersionItemUiModel
import mega.privacy.android.app.presentation.versions.model.VersionsDialogState
import mega.privacy.android.app.presentation.versions.model.VersionsFileUiState
import mega.privacy.android.app.presentation.versions.model.VersionsMessage
import mega.privacy.android.app.presentation.versions.model.versionOptionsVisibility
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.core.nodecomponents.mapper.message.NodeVersionHistoryRemoveMessageMapper
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.GetLocalFileForNodeUseCase
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.filenode.DeleteNodeVersionUseCase
import mega.privacy.android.domain.usecase.filenode.DeleteNodeVersionsUseCase
import mega.privacy.android.domain.usecase.filenode.GetNodeVersionsByHandleUseCase
import mega.privacy.android.domain.usecase.filenode.RestoreNodeVersionUseCase
import mega.privacy.android.domain.usecase.network.IsConnectedToInternetUseCase
import mega.privacy.android.domain.usecase.node.GetNodeContentUriByHandleUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInBackupsUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInRubbishBinUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.shares.GetNodeAccessPermission
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.resources.R as sharedR
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel of the Compose versions screen. It holds the logic of the legacy
 * [mega.privacy.android.app.main.VersionsFileActivity].
 */
@HiltViewModel
class VersionsFileComposeViewModel @Inject constructor(
    private val getNodeVersionsByHandleUseCase: GetNodeVersionsByHandleUseCase,
    private val versionItemUiModelMapper: VersionItemUiModelMapper,
    private val getNodeAccessPermission: GetNodeAccessPermission,
    private val isNodeInBackupsUseCase: IsNodeInBackupsUseCase,
    private val isNodeInRubbishBinUseCase: IsNodeInRubbishBinUseCase,
    private val monitorNodeUpdatesUseCase: MonitorNodeUpdatesUseCase,
    private val getNodeByIdUseCase: GetNodeByIdUseCase,
    private val deleteNodeVersionUseCase: DeleteNodeVersionUseCase,
    private val restoreNodeVersionUseCase: RestoreNodeVersionUseCase,
    private val isConnectedToInternetUseCase: IsConnectedToInternetUseCase,
    private val versionFileOpenTypeMapper: VersionFileOpenTypeMapper,
    private val getLocalFileForNodeUseCase: GetLocalFileForNodeUseCase,
    private val getNodeContentUriByHandleUseCase: GetNodeContentUriByHandleUseCase,
    private val deleteNodeVersionsUseCase: DeleteNodeVersionsUseCase,
    private val versionHistoryRemoveMessageMapper: NodeVersionHistoryRemoveMessageMapper,
    private val snackbarEventQueue: SnackbarEventQueue,
    @ApplicationScope private val applicationScope: CoroutineScope,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val _uiState = MutableStateFlow(restoreSavedState())

    /**
     * UI state of the versions screen
     */
    val uiState: StateFlow<VersionsFileUiState> = _uiState.asStateFlow()

    private var currentNodeId: NodeId? =
        (savedStateHandle.get<Long>(KEY_CURRENT_NODE_HANDLE)
            ?: savedStateHandle.get<Long>(Constants.HANDLE))?.let { NodeId(it) }

    private var pendingSheetId: NodeId? =
        savedStateHandle.get<Long>(KEY_SHEET_HANDLE)?.let { NodeId(it) }

    private var versionNodes: List<FileNode> = emptyList()

    private var openFileJob: Job? = null

    private val initialLoad = CompletableDeferred<Unit>()

    init {
        val nodeId = currentNodeId
        if (nodeId == null) {
            Timber.e("The node handle is missing")
            _uiState.update { it.copy(isLoading = false) }
        } else {
            viewModelScope.launch { monitorNodeUpdates() }
            viewModelScope.launch {
                loadInitialState(nodeId)
                initialLoad.complete(Unit)
            }
        }
    }

    private suspend fun loadInitialState(nodeId: NodeId) = coroutineScope {
        val accessPermission = async {
            catchingOrNull("Failed to get the access permission") {
                getNodeAccessPermission(nodeId)
            }
        }
        val isInBackups = async {
            catchingOrNull("Failed to check if the node is in Backups") {
                isNodeInBackupsUseCase(nodeId.longValue)
            } ?: false
        }
        val isInRubbishBin = async {
            catchingOrNull("Failed to check if the node is in the Rubbish Bin") {
                isNodeInRubbishBinUseCase(nodeId)
            } ?: false
        }
        val versions = getVersions(nodeId)
        val access = accessPermission.await()
        val backups = isInBackups.await()
        val rubbishBin = isInRubbishBin.await()
        val withNodeInfo: (VersionsFileUiState) -> VersionsFileUiState = {
            it.copy(
                isLoading = false,
                accessPermission = access,
                isNodeInBackups = backups,
                isNodeInRubbishBin = rubbishBin,
            )
        }
        if (versions == null) {
            pendingSheetId = null
            updateState {
                withNodeInfo(it).copy(
                    selectedIds = emptySet(),
                    dialog = VersionsDialogState.None,
                )
            }
        } else {
            applyVersions(nodeId, versions, withNodeInfo)
        }
    }

    private suspend fun monitorNodeUpdates() {
        monitorNodeUpdatesUseCase()
            .catch { Timber.e(it, "Failed to monitor the node updates") }
            // The buffer stops this collector from blocking the shared node update flow of the
            // app while it waits for the first load.
            .buffer(Channel.UNLIMITED)
            .collect { onNodeUpdate(it) }
    }

    private suspend fun onNodeUpdate(update: NodeUpdate) {
        initialLoad.await()
        val current = currentNodeId ?: return
        val versions = _uiState.value.versions
        val versionIds = versions.map { it.id }.toSet()
        val currentNodeChange = update.changes.entries.firstOrNull { it.key.id == current }
        val isVersionChanged = update.changes.keys.any { it.id != current && it.id in versionIds }
        if (currentNodeChange == null && !isVersionChanged) return

        val changes = currentNodeChange?.value.orEmpty()
        val newCurrent = when {
            currentNodeChange == null -> current
            NodeChanges.Parent in changes -> {
                // When a new version is uploaded, the old current node moves under the new file.
                val parent = catchingOrNull("Failed to get the parent node") {
                    getNodeByIdUseCase(currentNodeChange.key.parentId)
                }
                (parent as? FileNode)?.id
            }

            NodeChanges.Remove in changes -> versions.getOrNull(1)?.id
            else -> current
        }
        if (newCurrent == null) {
            finish()
            return
        }
        val newVersions = getVersions(newCurrent)
        if (newVersions == null || newVersions.size < 2) {
            finish()
        } else {
            applyVersions(newCurrent, newVersions)
        }
    }

    private suspend fun getVersions(nodeId: NodeId): List<FileNode>? =
        catchingOrNull("Failed to get the versions") {
            getNodeVersionsByHandleUseCase(nodeId).filterIsInstance<FileNode>()
        }

    /**
     * Runs [block] and returns null when it fails. A [CancellationException] is thrown again, so
     * that the coroutine stops.
     */
    private suspend fun <T> catchingOrNull(errorMessage: String, block: suspend () -> T): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, errorMessage)
            null
        }

    /**
     * Shows [versions] in one state update. [transform] adds other values to the same update, so
     * that the screen never shows the loaded state without the versions.
     */
    private fun applyVersions(
        nodeId: NodeId,
        versions: List<FileNode>,
        transform: (VersionsFileUiState) -> VersionsFileUiState = { it },
    ) {
        currentNodeId = nodeId
        savedStateHandle[KEY_CURRENT_NODE_HANDLE] = nodeId.longValue
        versionNodes = versions
        val items = versionItemUiModelMapper(versions)
        val previousIds = items.drop(1).map { it.id }.toSet()
        val sheetId = _uiState.value.optionsSheet?.id ?: pendingSheetId
        pendingSheetId = null
        updateState { oldState ->
            val state = transform(oldState)
            val sheet = items.firstOrNull { it.id == sheetId }
            state.copy(
                versions = items,
                previousVersionsCount = (items.size - 1).coerceAtLeast(0),
                totalSize = versions.sumOf { it.size },
                selectedIds = state.selectedIds.filterTo(mutableSetOf()) { it in previousIds },
                optionsSheet = sheet,
                optionsVisibility = sheet?.let { visibilityFor(state, it, items.size) }
                    ?: state.optionsVisibility,
                dialog = state.dialog.withoutRemovedVersions(previousIds),
            )
        }
    }

    /**
     * Removes the versions that are no longer in the list from a delete or revert dialog. The
     * dialog closes when none of its versions remain.
     */
    private fun VersionsDialogState.withoutRemovedVersions(previousIds: Set<NodeId>) =
        when (this) {
            is VersionsDialogState.DeleteVersions -> ids.filter { it in previousIds }
                .takeIf { it.isNotEmpty() }
                ?.let { VersionsDialogState.DeleteVersions(it) }
                ?: VersionsDialogState.None

            is VersionsDialogState.RevertPermission ->
                if (id in previousIds) this else VersionsDialogState.None

            VersionsDialogState.DeleteHistory, VersionsDialogState.None -> this
        }

    /**
     * Starts the selection mode with the version, when the user has full access and the version
     * is not the current version
     */
    fun onItemLongClicked(id: NodeId) {
        updateState { state ->
            if (state.isInSelectionMode || !state.isPreviousVersion(id) || !state.hasFullAccess) {
                state
            } else {
                state.copy(selectedIds = setOf(id))
            }
        }
    }

    /**
     * Toggles the selection of the version in selection mode, or opens the version
     */
    fun onItemClicked(id: NodeId) {
        if (_uiState.value.isInSelectionMode) {
            toggleSelection(id)
        } else {
            openFile(id)
        }
    }

    private fun openFile(id: NodeId) {
        val node = versionNodes.firstOrNull { it.id == id } ?: return
        openFileJob?.cancel()
        when (versionFileOpenTypeMapper(node.type, node.size)) {
            VersionFileOpenType.Image -> emitOpenFile(VersionFileOpenAction.Image(id))
            VersionFileOpenType.Url -> emitOpenFile(VersionFileOpenAction.Url(id))
            VersionFileOpenType.Text -> emitOpenFile(VersionFileOpenAction.Text(id))
            VersionFileOpenType.Unsupported -> openOptionsSheet(id)
            VersionFileOpenType.Media -> openFileJob = viewModelScope.launch {
                val content = getContentOrNull(node)
                if (content == null) {
                    onMediaOpenFailed(id)
                } else {
                    emitOpenFile(
                        VersionFileOpenAction.Media(
                            nodeId = id,
                            name = node.name,
                            parentId = node.parentId,
                            content = content,
                        )
                    )
                }
            }

            VersionFileOpenType.Pdf -> openFileJob = viewModelScope.launch {
                val content = getContentOrNull(node)
                if (content == null) {
                    showMessage(sharedR.string.general_text_error)
                } else {
                    emitOpenFile(
                        VersionFileOpenAction.Pdf(
                            nodeId = id,
                            name = node.name,
                            mimeType = node.type.mimeType,
                            content = content,
                        )
                    )
                }
            }
        }
    }

    /**
     * Gets the local file when it is on the device, else the streaming URI, like the legacy
     * screen. Returns null when the streaming URI cannot be created.
     */
    private suspend fun getContentOrNull(node: FileNode): NodeContentUri? {
        val localFile = try {
            getLocalFileForNodeUseCase(node)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to get the local file")
            null
        }
        if (localFile != null) return NodeContentUri.LocalContentUri(localFile)
        return try {
            getNodeContentUriByHandleUseCase(node.id.longValue)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to get the content URI")
            null
        }
    }

    private fun emitOpenFile(action: VersionFileOpenAction) {
        _uiState.update {
            if (it.isInSelectionMode) it else it.copy(openFileEvent = triggered(action))
        }
    }

    private fun onMediaOpenFailed(id: NodeId) {
        _uiState.update {
            it.copy(
                messageEvent = triggered(VersionsMessage.Text(R.string.intent_not_available)),
                downloadEvent = triggered(listOf(id)),
            )
        }
    }

    private fun showMessage(@StringRes resId: Int) {
        _uiState.update { it.copy(messageEvent = triggered(VersionsMessage.Text(resId))) }
    }

    /**
     * Opens the options bottom sheet, because the version cannot be opened
     */
    fun onOpenFileNotSupported(id: NodeId) {
        openOptionsSheet(id)
    }

    /**
     * Shows an error because the viewer of the action could not open. When a media file cannot
     * open, the version is also downloaded, like the legacy screen.
     */
    fun onOpenFileFailed(action: VersionFileOpenAction) {
        if (action is VersionFileOpenAction.Media) {
            onMediaOpenFailed(action.nodeId)
        } else {
            showMessage(sharedR.string.general_text_error)
        }
    }

    /**
     * Opens the options bottom sheet of the version, or toggles its selection in selection mode.
     * Shows a connection error instead when the device is offline.
     */
    fun onMoreClicked(id: NodeId) {
        val state = _uiState.value
        if (state.isInSelectionMode && state.versions.firstOrNull()?.id == id) return
        if (!isConnectedToInternetUseCase()) {
            _uiState.update {
                it.copy(
                    messageEvent = triggered(
                        VersionsMessage.Text(R.string.error_server_connection_problem)
                    )
                )
            }
            return
        }
        if (state.isInSelectionMode) {
            toggleSelection(id)
        } else {
            openOptionsSheet(id)
        }
    }

    private fun toggleSelection(id: NodeId) {
        updateState { state ->
            if (!state.isPreviousVersion(id)) {
                state
            } else if (id in state.selectedIds) {
                state.copy(selectedIds = state.selectedIds - id)
            } else {
                state.copy(selectedIds = state.selectedIds + id)
            }
        }
    }

    /**
     * Selects all previous versions
     */
    fun selectAll() {
        updateState { state ->
            if (state.versions.size > 1) {
                state.copy(selectedIds = state.versions.drop(1).map { it.id }.toSet())
            } else {
                state
            }
        }
    }

    /**
     * Leaves the selection mode
     */
    fun clearSelection() {
        updateState { it.copy(selectedIds = emptySet()) }
    }

    private fun openOptionsSheet(id: NodeId) {
        updateState { state ->
            val item = state.versions.firstOrNull { it.id == id } ?: return@updateState state
            state.copy(
                optionsSheet = item,
                optionsVisibility = visibilityFor(state, item, state.versions.size),
            )
        }
    }

    /**
     * Closes the options bottom sheet
     */
    fun onOptionsSheetDismissed() {
        updateState { it.copy(optionsSheet = null) }
    }

    /**
     * Downloads the version of the options bottom sheet
     */
    fun onSheetDownloadClicked() {
        val item = _uiState.value.optionsSheet ?: return
        updateState {
            it.copy(optionsSheet = null, downloadEvent = triggered(listOf(item.id)))
        }
    }

    /**
     * Reverts the version of the options bottom sheet
     */
    fun onSheetRevertClicked() {
        val item = _uiState.value.optionsSheet ?: return
        updateState { it.copy(optionsSheet = null) }
        requestRevert(item.id)
    }

    /**
     * Asks to confirm the deletion of the version of the options bottom sheet
     */
    fun onSheetDeleteClicked() {
        val item = _uiState.value.optionsSheet ?: return
        updateState {
            it.copy(
                optionsSheet = null,
                dialog = VersionsDialogState.DeleteVersions(listOf(item.id)),
            )
        }
    }

    /**
     * Downloads the selected version and leaves the selection mode
     */
    fun onSelectionDownloadClicked() {
        val selected = _uiState.value.selectedIds.singleOrNull() ?: return
        updateState {
            it.copy(selectedIds = emptySet(), downloadEvent = triggered(listOf(selected)))
        }
    }

    /**
     * Reverts the selected version and leaves the selection mode
     */
    fun onSelectionRevertClicked() {
        val selected = _uiState.value.selectedIds.singleOrNull() ?: return
        updateState { it.copy(selectedIds = emptySet()) }
        requestRevert(selected)
    }

    /**
     * Asks to confirm the deletion of the selected versions
     */
    fun onSelectionDeleteClicked() {
        val selected = _uiState.value.selectedIds
        if (selected.isEmpty()) return
        updateState { it.copy(dialog = VersionsDialogState.DeleteVersions(selected.toList())) }
    }

    private fun requestRevert(id: NodeId) {
        if (_uiState.value.hasFullAccess) {
            revert(id)
        } else {
            updateState { it.copy(dialog = VersionsDialogState.RevertPermission(id)) }
        }
    }

    /**
     * Reverts the version after the user agrees to create a new file from the version
     */
    fun onRevertPermissionConfirmed() {
        val dialog = _uiState.value.dialog as? VersionsDialogState.RevertPermission ?: return
        updateState { it.copy(dialog = VersionsDialogState.None) }
        revert(dialog.id)
    }

    private fun revert(id: NodeId) {
        viewModelScope.launch {
            val message = runCatching { restoreNodeVersionUseCase(id) }
                .fold(
                    onSuccess = {
                        if (_uiState.value.hasFullAccess) {
                            R.string.version_restored
                        } else {
                            R.string.version_as_new_file_created
                        }
                    },
                    onFailure = {
                        Timber.e(it, "Failed to restore the version")
                        sharedR.string.general_text_error
                    },
                )
            _uiState.update { it.copy(messageEvent = triggered(VersionsMessage.Text(message))) }
        }
    }

    /**
     * Deletes the versions of the open delete dialog. All deletions run in parallel, and one
     * message shows the result when all of them finish. Each confirmation counts only its own
     * results, so a deletion that starts while another one runs gets its own message.
     */
    fun onDeleteVersionsConfirmed() {
        val dialog = _uiState.value.dialog as? VersionsDialogState.DeleteVersions ?: return
        updateState { it.copy(dialog = VersionsDialogState.None, selectedIds = emptySet()) }
        viewModelScope.launch {
            val results = dialog.ids.map { id ->
                async {
                    catchingOrNull("Failed to delete the version") {
                        deleteNodeVersionUseCase(id)
                    } != null
                }
            }.awaitAll()
            val deletedCount = results.count { it }
            _uiState.update {
                it.copy(
                    messageEvent = triggered(
                        VersionsMessage.DeleteResult(
                            deletedCount = deletedCount,
                            failedCount = results.size - deletedCount,
                        )
                    )
                )
            }
        }
    }

    /**
     * Asks to confirm the deletion of the version history
     */
    fun onDeleteHistoryClicked() {
        updateState { it.copy(dialog = VersionsDialogState.DeleteHistory) }
    }

    /**
     * Deletes the previous versions of the current file and closes the screen. The deletion runs
     * in the application scope because the screen closes before the deletion finishes, and
     * `viewModelScope` would cancel it. The result message goes to [SnackbarEventQueue] so that
     * the screen shown after this one displays the message.
     */
    fun onDeleteHistoryConfirmed() {
        updateState { it.copy(dialog = VersionsDialogState.None) }
        val nodeId = currentNodeId ?: return
        applicationScope.launch {
            val result = runCatching { deleteNodeVersionsUseCase(nodeId) }
                .onFailure { Timber.e(it, "Failed to delete the version history") }
            snackbarEventQueue.queueMessage(
                versionHistoryRemoveMessageMapper(result.exceptionOrNull())
            )
        }
        finish()
    }

    /**
     * Closes the open dialog
     */
    fun onDialogDismissed() {
        updateState { it.copy(dialog = VersionsDialogState.None) }
    }

    /**
     * Consumes [VersionsFileUiState.openFileEvent]
     */
    fun onOpenFileEventConsumed() {
        _uiState.update { it.copy(openFileEvent = consumed()) }
    }

    /**
     * Consumes [VersionsFileUiState.downloadEvent]
     */
    fun onDownloadEventConsumed() {
        _uiState.update { it.copy(downloadEvent = consumed()) }
    }

    /**
     * Consumes [VersionsFileUiState.messageEvent]
     */
    fun onMessageEventConsumed() {
        _uiState.update { it.copy(messageEvent = consumed()) }
    }

    /**
     * Consumes [VersionsFileUiState.finishEvent]
     */
    fun onFinishEventConsumed() {
        _uiState.update { it.copy(finishEvent = consumed) }
    }

    private fun finish() {
        _uiState.update { it.copy(finishEvent = triggered) }
    }

    private fun visibilityFor(
        state: VersionsFileUiState,
        item: VersionItemUiModel,
        versionsCount: Int,
    ) = versionOptionsVisibility(
        isCurrentVersion = item.isCurrentVersion,
        versionsCount = versionsCount,
        accessPermission = state.accessPermission,
        isInBackups = state.isNodeInBackups,
        isInRubbishBin = state.isNodeInRubbishBin,
    )

    private fun VersionsFileUiState.isPreviousVersion(id: NodeId) =
        versions.drop(1).any { it.id == id }

    /**
     * Updates the state and saves the selection, the open dialog and the open sheet in
     * [savedStateHandle], so that they survive the process death
     */
    private fun updateState(transform: (VersionsFileUiState) -> VersionsFileUiState) {
        _uiState.update(transform)
        val state = _uiState.value
        savedStateHandle[KEY_SELECTED_HANDLES] =
            state.selectedIds.map { it.longValue }.toLongArray()
        savedStateHandle[KEY_SHEET_HANDLE] = state.optionsSheet?.id?.longValue ?: pendingSheetId?.longValue
        val (dialogType, dialogHandles) = when (val dialog = state.dialog) {
            VersionsDialogState.None -> null to null
            VersionsDialogState.DeleteHistory -> DIALOG_DELETE_HISTORY to null
            is VersionsDialogState.DeleteVersions ->
                DIALOG_DELETE_VERSIONS to dialog.ids.map { it.longValue }.toLongArray()

            is VersionsDialogState.RevertPermission ->
                DIALOG_REVERT_PERMISSION to longArrayOf(dialog.id.longValue)
        }
        savedStateHandle[KEY_DIALOG_TYPE] = dialogType
        savedStateHandle[KEY_DIALOG_HANDLES] = dialogHandles
    }

    private fun restoreSavedState(): VersionsFileUiState {
        val selected = savedStateHandle.get<LongArray>(KEY_SELECTED_HANDLES)
            ?.map { NodeId(it) }?.toSet().orEmpty()
        val dialogHandles = savedStateHandle.get<LongArray>(KEY_DIALOG_HANDLES)
            ?.map { NodeId(it) }.orEmpty()
        val dialog = when (savedStateHandle.get<String>(KEY_DIALOG_TYPE)) {
            DIALOG_DELETE_HISTORY -> VersionsDialogState.DeleteHistory
            DIALOG_DELETE_VERSIONS -> dialogHandles.takeIf { it.isNotEmpty() }
                ?.let { VersionsDialogState.DeleteVersions(it) }

            DIALOG_REVERT_PERMISSION -> dialogHandles.firstOrNull()
                ?.let { VersionsDialogState.RevertPermission(it) }

            else -> null
        } ?: VersionsDialogState.None
        return VersionsFileUiState(selectedIds = selected, dialog = dialog)
    }

    companion object {
        internal const val KEY_CURRENT_NODE_HANDLE = "VERSIONS_CURRENT_NODE_HANDLE"
        internal const val KEY_SELECTED_HANDLES = "VERSIONS_SELECTED_HANDLES"
        internal const val KEY_SHEET_HANDLE = "VERSIONS_SHEET_HANDLE"
        internal const val KEY_DIALOG_TYPE = "VERSIONS_DIALOG_TYPE"
        internal const val KEY_DIALOG_HANDLES = "VERSIONS_DIALOG_HANDLES"
        private const val DIALOG_DELETE_VERSIONS = "DeleteVersions"
        private const val DIALOG_REVERT_PERMISSION = "RevertPermission"
        private const val DIALOG_DELETE_HISTORY = "DeleteHistory"
    }
}
