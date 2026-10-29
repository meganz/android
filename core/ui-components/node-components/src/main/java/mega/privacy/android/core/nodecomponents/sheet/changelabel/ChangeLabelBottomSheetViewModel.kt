package mega.privacy.android.core.nodecomponents.sheet.changelabel

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import mega.privacy.android.core.nodecomponents.mapper.NodeLabelResourceMapper
import mega.privacy.android.core.nodecomponents.model.label.ChangeLabelState
import mega.privacy.android.domain.entity.NodeLabel
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.extension.mapAsync
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.UpdateNodeLabelUseCase
import mega.privacy.android.domain.usecase.node.GetNodeLabelListUseCase
import mega.privacy.android.domain.usecase.node.GetNodeLabelUseCase
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel for change label
 * @property applicationScope [kotlinx.coroutines.CoroutineScope]
 * @property changeLabelUseCase [mega.privacy.android.core.nodecomponents.model.label.ChangeLabelState]
 * @property getNodeLabelListUseCase [mega.privacy.android.domain.usecase.node.GetNodeLabelListUseCase]
 * @property getNodeLabelUseCase [mega.privacy.android.domain.usecase.node.GetNodeLabelUseCase]
 * @property nodeLabelResourceMapper [mega.privacy.android.core.nodecomponents.mapper.NodeLabelResourceMapper]
 */
@HiltViewModel
class ChangeLabelBottomSheetViewModel @Inject constructor(
    @ApplicationScope private val applicationScope: CoroutineScope,
    private val changeLabelUseCase: UpdateNodeLabelUseCase,
    private val getNodeLabelListUseCase: GetNodeLabelListUseCase,
    private val getNodeLabelUseCase: GetNodeLabelUseCase,
    private val nodeLabelResourceMapper: NodeLabelResourceMapper,
    private val getNodeByIdUseCase: GetNodeByIdUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(ChangeLabelState())

    /**
     * Public UI state
     */
    val state: StateFlow<ChangeLabelState> = _state

    /**
     * get label info for a node
     * @param nodeId [NodeId]
     */
    suspend fun loadLabelInfo(nodeId: NodeId) {
        getTypedNode(nodeId)?.let {
            getLabelList(it, null)
        }
    }

    /**
     * get label info for multiple nodes.
     * Uses the first node's label for the current selection display.
     * @param nodeIds [List] of [NodeId]
     */
    suspend fun loadLabelInfo(nodeIds: List<NodeId>) {
        if (nodeIds.isEmpty()) return
        getTypedNode(nodeIds.first())?.let { firstNode ->
            getLabelList(firstNode, nodeIds)
        }
    }

    private fun getLabelList(node: TypedNode, nodeIds: List<NodeId>?) {
        runCatching {
            getNodeLabelListUseCase()
        }.onFailure {
            Timber.e(it)
        }.onSuccess { labelList ->
            val labels = labelList.map {
                nodeLabelResourceMapper(
                    it,
                    getNodeLabelUseCase(node.label)
                )
            }
            _state.update {
                it.copy(
                    labelList = labels,
                    nodeId = if (nodeIds == null) node.id else null,
                    nodeIds = nodeIds
                )
            }
        }
    }

    private suspend fun getTypedNode(nodeId: NodeId) = runCatching {
        getNodeByIdUseCase(nodeId)
    }.onFailure {
        Timber.e(it)
    }.getOrNull()

    /**
     * When label change clicked
     *
     * The sheet is dismissed right after this call, which clears the ViewModel and cancels
     * `viewModelScope`. The label updates run in [applicationScope] so that every node in
     * `nodeIds` is updated.
     */
    fun onLabelSelected(labelColor: NodeLabel?) {
        val nodeIds = state.value.nodeIds ?: listOfNotNull(state.value.nodeId)
        if (nodeIds.isEmpty()) return
        applicationScope.launch {
            supervisorScope {
                nodeIds.mapAsync { nodeId ->
                    runCatching {
                        changeLabelUseCase(nodeId = nodeId, label = labelColor)
                    }.onFailure {
                        Timber.e("Error changing label $it")
                    }
                }
            }
        }
    }
}
