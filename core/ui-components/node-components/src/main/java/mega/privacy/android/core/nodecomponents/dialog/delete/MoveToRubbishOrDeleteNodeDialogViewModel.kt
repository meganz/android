package mega.privacy.android.core.nodecomponents.dialog.delete

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.shared.nodes.mapper.message.NodeMoveRequestMessageMapper
import mega.privacy.android.core.sharedcomponents.snackbar.SnackBarHandler
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import mega.privacy.android.domain.usecase.node.DeleteNodesUseCase
import mega.privacy.android.domain.usecase.node.MoveNodesToRubbishUseCase
import timber.log.Timber
import javax.inject.Inject

/**
 * View Model for Move to rubbish or delete view Model
 * @property applicationScope [kotlinx.coroutines.CoroutineScope]
 * @property deleteNodesUseCase [mega.privacy.android.domain.usecase.node.DeleteNodesUseCase]
 * @property moveNodesToRubbishUseCase [mega.privacy.android.domain.usecase.node.MoveNodesToRubbishUseCase]
 * @property nodeMoveRequestMessageMapper [mega.privacy.android.shared.nodes.mapper.message.NodeMoveRequestMessageMapper]
 * @property snackBarHandler [mega.privacy.android.core.sharedcomponents.snackbar.SnackBarHandler]
 * @property monitorStorageStateEventUseCase [mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase]
 */
@HiltViewModel
class MoveToRubbishOrDeleteNodeDialogViewModel @Inject constructor(
    @ApplicationScope private val applicationScope: CoroutineScope,
    private val deleteNodesUseCase: DeleteNodesUseCase,
    private val moveNodesToRubbishUseCase: MoveNodesToRubbishUseCase,
    private val nodeMoveRequestMessageMapper: NodeMoveRequestMessageMapper,
    private val snackBarHandler: SnackBarHandler,
    private val monitorStorageStateEventUseCase: MonitorStorageStateEventUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MoveToRubbishOrDeleteNodeDialogUiState())

    /**
     * UI state
     */
    val uiState: StateFlow<MoveToRubbishOrDeleteNodeDialogUiState> = _uiState.asStateFlow()

    /**
     * Delete nodes permanently
     *
     * @param nodeHandles List of node handles to delete
     */
    fun deleteNodes(nodeHandles: List<Long>) {
        applicationScope.launch {
            val nodeIds = nodeHandles.map { NodeId(it) }
            runCatching {
                deleteNodesUseCase(nodeIds)
            }.onSuccess { result ->
                val message = nodeMoveRequestMessageMapper(result)
                snackBarHandler.postSnackbarMessage(message)
            }.onFailure { exception ->
                Timber.e(exception, "Failed to delete nodes: $nodeHandles")
            }
        }
    }

    /**
     * Move nodes to rubbish bin
     *
     * The move is not started when the storage state is PayWall, because the SDK rejects it.
     * [MoveToRubbishOrDeleteNodeDialogUiState.overDiskQuotaPaywallEvent] is triggered instead.
     *
     * @param nodeHandles List of node handles to move to rubbish
     */
    fun moveNodesToRubbishBin(nodeHandles: List<Long>) {
        if (isStorageStatePayWall()) {
            _uiState.update { it.copy(overDiskQuotaPaywallEvent = triggered) }
            return
        }
        _uiState.update { it.copy(moveToRubbishConfirmedEvent = triggered) }
        applicationScope.launch {
            runCatching {
                moveNodesToRubbishUseCase(nodeHandles)
            }.onSuccess { result ->
                val message = nodeMoveRequestMessageMapper(result)
                snackBarHandler.postSnackbarMessage(message)
            }.onFailure { exception ->
                Timber.e(exception, "Failed to move nodes to rubbish: $nodeHandles")
            }
        }
    }

    private fun isStorageStatePayWall() =
        runCatching { monitorStorageStateEventUseCase().value.storageState }
            .onFailure { Timber.e(it, "Failed to get the storage state") }
            .getOrNull() == StorageState.PayWall

    /**
     * Consume the move to rubbish confirmed event
     */
    fun onMoveToRubbishConfirmedEventConsumed() {
        _uiState.update { it.copy(moveToRubbishConfirmedEvent = consumed) }
    }

    /**
     * Consume the over disk quota paywall event
     */
    fun onOverDiskQuotaPaywallEventConsumed() {
        _uiState.update { it.copy(overDiskQuotaPaywallEvent = consumed) }
    }
}
