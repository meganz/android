package mega.privacy.android.feature.clouddrive.presentation.rubbishbin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.account.business.BusinessAccountStatus
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodesLoadingState
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.usecase.GetBusinessStatusUseCase
import mega.privacy.android.domain.usecase.GetCloudSortOrder
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.GetParentNodeUseCase
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.network.IsConnectedToInternetUseCase
import mega.privacy.android.domain.usecase.network.MonitorOfflineModeEnabledUseCase
import mega.privacy.android.domain.usecase.node.CleanRubbishBinUseCase
import mega.privacy.android.domain.usecase.node.GetNodesByIdInChunkUseCase
import mega.privacy.android.domain.usecase.node.IsNodeDeletedFromBackupsUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.rubbishbin.GetRubbishBinFolderUseCase
import mega.privacy.android.domain.usecase.rubbishbin.GetRubbishBinNodeChildrenUseCase
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.feature.clouddrive.presentation.rubbishbin.model.NewRubbishBinUiState
import mega.privacy.android.feature.clouddrive.presentation.rubbishbin.model.RubbishBinAction
import mega.privacy.android.navigation.destination.RubbishBinNavKey
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import mega.privacy.android.shared.resources.R as sharedR
import nz.mega.sdk.MegaApiJava
import timber.log.Timber

/**
 * M3 ViewModel for RubbishBin
 *
 * @param monitorNodeUpdatesUseCase Monitor node updates
 * @param getParentNodeUseCase [mega.privacy.android.domain.usecase.GetParentNodeUseCase] Fetch parent node
 * @param getNodesByIdInChunkUseCase [mega.privacy.android.domain.usecase.node.GetNodesByIdInChunkUseCase] Fetch list of nodes in chunks for progressive loading
 * @param isNodeDeletedFromBackupsUseCase Checks whether the deleted Node came from Backups or not
 * @param setViewType [mega.privacy.android.domain.usecase.viewtype.SetViewType] to set view type
 * @param monitorViewType [mega.privacy.android.domain.usecase.viewtype.MonitorViewType] check view type
 * @param getRubbishBinFolderUseCase [mega.privacy.android.domain.usecase.rubbishbin.GetRubbishBinFolderUseCase]
 * @param nodeViewItemMapper [mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper] to convert TypedNode to NodeViewItem
 * @param nodeSortConfigurationUiMapper [mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper] for sort configuration mapping
 * @param nodeSourceUiPolicyRegistry Provides the sort options of the rubbish bin
 */
@HiltViewModel(assistedFactory = NewRubbishBinViewModel.Factory::class)
class NewRubbishBinViewModel @AssistedInject constructor(
    private val monitorNodeUpdatesUseCase: MonitorNodeUpdatesUseCase,
    private val getParentNodeUseCase: GetParentNodeUseCase,
    private val getRubbishBinNodeChildrenUseCase: GetRubbishBinNodeChildrenUseCase,
    private val getNodesByIdInChunkUseCase: GetNodesByIdInChunkUseCase,
    private val isNodeDeletedFromBackupsUseCase: IsNodeDeletedFromBackupsUseCase,
    private val setViewType: SetViewType,
    private val monitorViewType: MonitorViewType,
    private val getCloudSortOrder: GetCloudSortOrder,
    private val setCloudSortOrder: SetCloudSortOrder,
    private val getRubbishBinFolderUseCase: GetRubbishBinFolderUseCase,
    private val monitorAccountDetailUseCase: MonitorAccountDetailUseCase,
    private val getBusinessStatusUseCase: GetBusinessStatusUseCase,
    private val isConnectedToInternetUseCase: IsConnectedToInternetUseCase,
    private val monitorOfflineModeEnabledUseCase: MonitorOfflineModeEnabledUseCase,
    private val getNodeByIdUseCase: GetNodeByIdUseCase,
    private val cleanRubbishBinUseCase: CleanRubbishBinUseCase,
    private val nodeViewItemMapper: NodeViewItemMapper,
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper,
    nodeSourceUiPolicyRegistry: NodeSourceUiPolicyRegistry,
    @Assisted private val navKey: RubbishBinNavKey,
) : ViewModel() {
    private val args = navKey
    private val highlightedNodeId = navKey.highlightedNodeHandle?.let { NodeId(it) }

    /**
     * The RubbishBin UI State
     */
    private val _uiState = MutableStateFlow(
        NewRubbishBinUiState(
            sortOptions = nodeSourceUiPolicyRegistry[NodeSourceType.RUBBISH_BIN].sortOptions,
        )
    )

    /**
     * The RubbishBin UI State accessible outside the ViewModel
     */
    val uiState: StateFlow<NewRubbishBinUiState> = _uiState

    val isConnected: Boolean
        get() = isConnectedToInternetUseCase()

    private var loadNodeChunksJob: Job? = null

    init {
        setupNodesLoading()
        nodeUpdates()
        monitorViewTypeChanges()
        getCloudSortOrderAndRefresh()
        monitorAccountDetail()
        monitorOfflineMode()
    }

    private fun monitorOfflineMode() {
        monitorOfflineModeEnabledUseCase()
            .catch { Timber.e(it) }
            .onEach { isOfflineMode ->
                _uiState.update { it.copy(isOfflineMode = isOfflineMode) }
            }
            .launchIn(viewModelScope)
    }

    private fun setupNodesLoading() {
        loadNodeChunksJob = viewModelScope.launch {
            val handle = args.handle
            val folderOrRootNodeId = if (handle == null) {
                getRubbishBinFolderUseCase()?.let { NodeId(it.id.longValue) } ?: NodeId(-1L)
            } else {
                NodeId(handle)
            }
            val title = if (handle == null) {
                LocalizedText.StringRes(sharedR.string.general_section_rubbish_bin)
            } else {
                val currentNode = getNodeByIdUseCase(folderOrRootNodeId)
                LocalizedText.Literal(currentNode?.name.orEmpty())
            }
            _uiState.update { it.copy(title = title, currentFolderId = folderOrRootNodeId) }
            getNodesByIdInChunkUseCase(folderOrRootNodeId)
                .catch { error ->
                    Timber.e(error)
                    _uiState.update {
                        it.copy(
                            nodesLoadingState = NodesLoadingState.Failed
                        )
                    }
                }
                .collect { (nodes, hasMore) ->
                    val items = mapItems(nodes)
                    _uiState.update { state ->
                        state.copy(
                            items = items,
                            nodesLoadingState = if (hasMore) {
                                NodesLoadingState.PartiallyLoaded
                            } else {
                                NodesLoadingState.FullyLoaded
                            },
                            currentFolderId = folderOrRootNodeId,
                        )
                    }
                }
        }
    }

    private suspend fun mapItems(nodes: List<TypedNode>): List<NodeViewItem<TypedNode>> =
        nodeViewItemMapper(
            nodeList = nodes,
            nodeSourceType = NodeSourceType.RUBBISH_BIN,
            highlightedNodeId = highlightedNodeId,
            isHiddenNodesEnabled = uiState.value.isHiddenNodesEnabled,
            highlightedNames = null,
            isContactVerificationOn = false,
        )

    /**
     * This method will monitor view type and update it on state
     */
    private fun monitorViewTypeChanges() {
        viewModelScope.launch {
            monitorViewType().collect { viewType ->
                _uiState.update { it.copy(currentViewType = viewType) }
            }
        }
    }

    private fun getCloudSortOrderAndRefresh() {
        viewModelScope.launch {
            runCatching {
                getCloudSortOrder()
            }.onSuccess { sortOrder ->
                val sortConfiguration = nodeSortConfigurationUiMapper(sortOrder)
                _uiState.update { it.copy(sortConfiguration = sortConfiguration) }
            }.onFailure {
                Timber.e(it, "Failed to get cloud sort order")
            }
        }
    }

    /**
     * @param action the UI action to handle
     */
    fun processAction(action: RubbishBinAction) {
        when (action) {
            is RubbishBinAction.ChangeViewTypeClicked -> onChangeViewTypeClicked()
            is RubbishBinAction.SetSortOrder -> setSortConfiguration(action.sortConfiguration)
            is RubbishBinAction.ClearRubbishBinClicked -> clearRubbishBin()
            is RubbishBinAction.MessageShown -> onMessageShown()
        }
    }

    /**
     * Set sort configuration and refresh nodes
     */
    private fun setSortConfiguration(sortConfiguration: NodeSortConfiguration) {
        viewModelScope.launch {
            val sortOrder = nodeSortConfigurationUiMapper(sortConfiguration)
            runCatching {
                setCloudSortOrder(sortOrder)
            }.onFailure {
                Timber.e(it, "Failed to set sort order")
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        sortConfiguration = sortConfiguration,
                        sortOrder = sortOrder
                    )
                }
                refreshNodes()
            }
        }
    }

    /**
     * Uses MonitorNodeUpdates to observe any Node updates
     * A received Node update will refresh the list of nodes
     */
    private fun nodeUpdates() {
        viewModelScope.launch {
            monitorNodeUpdatesUseCase().collect {
                checkForDeletedNodes(it.changes)
            }
        }
    }

    private fun monitorAccountDetail() {
        monitorAccountDetailUseCase()
            .onEach { accountDetail ->
                val accountType = accountDetail.levelDetail?.accountType
                val businessStatus =
                    if (accountType?.isBusinessAccount == true) {
                        getBusinessStatusUseCase()
                    } else null
                val isHiddenNodesEnabled =
                    accountType?.isPaid == true && businessStatus != BusinessAccountStatus.Expired
                if (isHiddenNodesEnabled == uiState.value.isHiddenNodesEnabled) return@onEach

                _uiState.update { it.copy(isHiddenNodesEnabled = isHiddenNodesEnabled) }
                // Remap because the current items were mapped with the previous value
                val current = uiState.value.items
                val remapped = mapItems(current.map { it.node })
                // The chunk loader can replace the items while this remap runs. Its list is
                // newer, so the remap is discarded instead of overwriting it.
                _uiState.update { if (it.items === current) it.copy(items = remapped) else it }
            }.catch { Timber.e(it) }
            .launchIn(viewModelScope)
    }

    /**
     * Set the current rubbish bin handle to the UI state
     */
    fun setRubbishBinHandle(handle: Long) = viewModelScope.launch {
        val nodeHandle =
            if (handle == _uiState.value.currentFolderId.longValue) MegaApiJava.INVALID_HANDLE else handle
        _uiState.update {
            it.copy(
                currentFolderId = NodeId(nodeHandle),
                items = emptyList(),
                nodesLoadingState = NodesLoadingState.Loading,
            )
        }
        setupNodesLoading()
    }

    /**
     * Retrieves the list of Nodes and converts them to NodeViewItems
     */
    fun refreshNodes() {
        loadNodeChunksJob?.cancel()
        viewModelScope.launch {
            runCatching {
                val currentNode = getNodeByIdUseCase(_uiState.value.currentFolderId)
                val nodeList =
                    getRubbishBinNodeChildrenUseCase(_uiState.value.currentFolderId.longValue)
                val parentNode = getParentNodeUseCase(_uiState.value.currentFolderId)

                val items = mapItems(nodeList)

                // Update title
                val title = currentNode?.name?.let { LocalizedText.Literal(it) }
                    ?: LocalizedText.Literal("")

                _uiState.update {
                    it.copy(
                        parentFolderId = parentNode?.id,
                        title = title,
                        items = items,
                        nodesLoadingState = NodesLoadingState.FullyLoaded,
                    )
                }
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    /**
     * This will update handle for rubbishBin if any node is deleted from browser and
     * we are in same screen else will simply refresh nodes with parentID
     * if restored and we are inside folder, it will simply refresh rubbish node
     */
    private fun checkForDeletedNodes(changes: Map<Node, List<NodeChanges>>) {
        changes.forEach { (key, value) ->
            if (value.contains(NodeChanges.Remove) && _uiState.value.currentFolderId.longValue == key.id.longValue) {
                setRubbishBinHandle(key.parentId.longValue)
                return@forEach
            } else if (value.contains(NodeChanges.Parent) && _uiState.value.currentFolderId.longValue == key.id.longValue) {
                setRubbishBinHandle(-1)
                return@forEach
            }
        }
        refreshNodes()
    }

    /**
     * This method will toggle view type
     */
    private fun onChangeViewTypeClicked() {
        viewModelScope.launch {
            when (_uiState.value.currentViewType) {
                ViewType.LIST -> setViewType(ViewType.GRID)
                ViewType.GRID -> setViewType(ViewType.LIST)
            }
        }
    }

    /**
     * Clear/Empty the rubbish bin
     */
    private fun clearRubbishBin() = viewModelScope.launch {
        runCatching {
            cleanRubbishBinUseCase()
        }.onFailure { throwable ->
            Timber.e(throwable)
            setMessage(LocalizedText.StringRes(sharedR.string.empty_rubbish_bin_error_message))
        }.onSuccess {
            setMessage(LocalizedText.StringRes(sharedR.string.empty_rubbish_bin_success_message))
            refreshNodes()
        }
    }

    fun setMessage(message: LocalizedText) {
        _uiState.update {
            it.copy(messageEvent = triggered(message))
        }
    }

    private fun onMessageShown() {
        _uiState.update {
            it.copy(messageEvent = consumed())
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(navKey: RubbishBinNavKey): NewRubbishBinViewModel
    }
}