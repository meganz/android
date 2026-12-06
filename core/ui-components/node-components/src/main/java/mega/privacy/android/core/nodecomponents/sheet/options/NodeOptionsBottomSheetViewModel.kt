package mega.privacy.android.core.nodecomponents.sheet.options

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.android.core.ui.model.SnackbarAttributes
import mega.privacy.android.core.nodecomponents.mapper.NodeBottomSheetActionMapper
import mega.privacy.android.core.nodecomponents.mapper.NodeBottomSheetState
import mega.privacy.android.core.nodecomponents.menu.menuitem.InfoBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.registry.NodeMenuProviderRegistry
import mega.privacy.android.core.nodecomponents.model.NodeActionModeMenuItem
import mega.privacy.android.core.nodecomponents.model.NodeBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.sheet.options.loader.NodeOptionsNode
import mega.privacy.android.core.nodecomponents.sheet.options.loader.NodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.NodeOptionsNodeRequest
import mega.privacy.android.core.nodecomponents.sourcestrategy.NodeSourceStrategies
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailUriRequest
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.node.NodeSourcePolicyRegistry
import mega.privacy.android.domain.usecase.MonitorNodeUpdatesById
import mega.privacy.android.domain.usecase.MonitorOfflineFileAvailabilityUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.node.IsNodeDeletedFromBackupsUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInBackupsUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInRubbishBinUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.offline.MonitorOfflineNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.shares.GetNodeAccessPermission
import mega.privacy.android.domain.usecase.transfers.offline.MonitorOfflineDownloadInProgressUseCase
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import timber.log.Timber

/**
 * Node options bottom sheet view model
 *
 * @property nodeBottomSheetActionMapper
 * @property getNodeAccessPermission
 * @property isNodeInRubbishBinUseCase
 * @property isNodeInBackupsUseCase
 * @property monitorConnectivityUseCase
 * @property monitorHiddenNodesEnabledUseCase
 * @property monitorShowHiddenItemsUseCase
 */
@HiltViewModel(assistedFactory = NodeOptionsBottomSheetViewModel.Factory::class)
class NodeOptionsBottomSheetViewModel @AssistedInject constructor(
    private val nodeBottomSheetActionMapper: NodeBottomSheetActionMapper,
    private val getNodeAccessPermission: GetNodeAccessPermission,
    private val isNodeInRubbishBinUseCase: IsNodeInRubbishBinUseCase,
    private val isNodeInBackupsUseCase: IsNodeInBackupsUseCase,
    private val isNodeDeletedFromBackupsUseCase: IsNodeDeletedFromBackupsUseCase,
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    private val nodeViewItemMapper: NodeViewItemMapper,
    private val monitorOfflineNodeUpdatesUseCase: MonitorOfflineNodeUpdatesUseCase,
    private val monitorOfflineDownloadInProgressUseCase: MonitorOfflineDownloadInProgressUseCase,
    private val monitorOfflineFileAvailabilityUseCase: MonitorOfflineFileAvailabilityUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val monitorNodeUpdatesById: MonitorNodeUpdatesById,
    private val monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase,
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase,
    private val snackbarEventQueue: SnackbarEventQueue,
    private val nodeMenuProviderRegistry: NodeMenuProviderRegistry,
    nodeSourcePolicyRegistry: NodeSourcePolicyRegistry,
    nodeSourceUiPolicyRegistry: NodeSourceUiPolicyRegistry,
    nodeOptionsNodeLoaders: Set<@JvmSuppressWildcards NodeOptionsNodeLoader>,
    @Assisted private val nodeId: Long,
    @Assisted private val nodeSourceType: NodeSourceType,
    @Assisted private val partiallyExpand: Boolean,
    @Assisted("chatId") private val chatId: Long?,
    @Assisted("msgId") private val msgId: Long?,
    @Assisted("publicLinkUrl") private val publicLinkUrl: String?,
    @Assisted("localFilePath") private val localFilePath: String?,
    @Assisted("serializedData") private val serializedData: String?,
    @Assisted("zipFilePath") private val zipFilePath: String?,
    @Assisted("zipEntryPath") private val zipEntryPath: String?,
) : ViewModel() {

    private val loaders = NodeSourceStrategies(nodeOptionsNodeLoaders, "NodeOptionsNodeLoader")

    private val policy = nodeSourcePolicyRegistry[nodeSourceType]

    private val monitorsOfflineDownloads =
        publicLinkUrl.isNullOrBlank() && policy.tracksOfflineAvailability

    private var offlineMonitorJob: Job? = null
    private var offlineDownloadMonitorJob: Job? = null
    private var monitoredOfflineDownloadNodeId: NodeId? = null
    private var bottomSheetOptionsJob: Job? = null

    internal val uiState: StateFlow<NodeBottomSheetState>
        field = MutableStateFlow(
            NodeBottomSheetState(
                nodeId = nodeId,
                nodeSourceType = nodeSourceType,
                // NodeSourceUiPolicy.optionsSheetExpandsPartially can only turn partial expansion
                // off. Sources with few options turn it off, because the partially expanded state
                // is removed when options shorter than half the screen load, and the sheet
                // crashes if it opened in that state.
                partiallyExpand = partiallyExpand &&
                        nodeSourceUiPolicyRegistry[nodeSourceType].optionsSheetExpandsPartially,
            )
        )

    init {
        // Some items (Send to chat, Sync) are only offered while online, so the actions are built
        // once the connectivity state is known and rebuilt whenever it changes.
        viewModelScope.launch {
            monitorConnectivityUseCase()
                .catch {
                    Timber.e(it)
                    emit(uiState.value.isOnline)
                }
                .distinctUntilChanged()
                .collect { isConnected ->
                    uiState.update { it.copy(isOnline = isConnected) }
                    getBottomSheetOptions()
                }
        }
        if (policy.nodesAreOfflineCopies) {
            monitorOfflineNodeAvailability(nodeId)
        }
        if (monitorsOfflineDownloads) {
            viewModelScope.launch {
                monitorNodeUpdatesById(NodeId(nodeId))
                    .catch { Timber.e(it) }
                    .collectLatest { getBottomSheetOptions() }
            }
        }
    }

    suspend fun showSnackbar(attributes: SnackbarAttributes) =
        snackbarEventQueue.queueMessage(attributes)

    private fun getBottomSheetOptions() {
        bottomSheetOptionsJob?.cancel()
        bottomSheetOptionsJob = viewModelScope.launch {
            val nodeId = NodeId(nodeId)
            val options = nodeMenuProviderRegistry.getBottomSheetOptions(nodeSourceType)
            val deferredNode = async { loadNode(nodeId, excludesHiddenNodes()) }
            val deferredPermission = async {
                runCatching { getNodeAccessPermission(nodeId) }.getOrNull()
            }
            val isInRubbish = runCatching { isNodeInRubbishBinUseCase(nodeId) }.getOrDefault(false)
            val deferredInBackups = async { loadIsInBackups(nodeId, isInRubbish) }
            val loadedNode = deferredNode.await()

            if (loadedNode == null) {
                uiState.update { it.copy(error = triggered(Exception("Node is null"))) }
                return@launch
            }
            val effectiveNode = loadedNode.node

            if (monitorsOfflineDownloads) {
                monitorOfflineDownloadProgress(effectiveNode)
            }

            val bottomSheetItems = buildBottomSheetItems(
                options = options,
                node = effectiveNode,
                isInRubbish = isInRubbish,
                permission = deferredPermission.await(),
                isInBackUps = deferredInBackups.await(),
                isOwnedByAnotherUser = loadedNode.isOwnedByAnotherUser,
            )
            val nodeItem = nodeViewItemMapper(
                nodeList = listOf(effectiveNode),
                nodeSourceType = nodeSourceType,
                highlightedNodeId = null,
                // The sheet shows the node's own sensitivity whatever the hidden nodes setting is
                isHiddenNodesEnabled = true,
                highlightedNames = null,
                isContactVerificationOn = false,
            ).firstOrNull()?.withPublicLinkPreview(effectiveNode)

            uiState.update {
                it.copy(
                    actions = bottomSheetItems,
                    node = nodeItem,
                    error = if (bottomSheetItems.isEmpty()) {
                        triggered(Exception("No actions available"))
                    } else {
                        consumed()
                    },
                )
            }
        }
    }

    private suspend fun loadNode(
        nodeId: NodeId,
        excludeSensitives: Boolean,
    ): NodeOptionsNode? = runCatching {
        loaders[nodeSourceType].load(
            NodeOptionsNodeRequest(
                nodeId = nodeId,
                chatId = chatId,
                msgId = msgId,
                publicLinkUrl = publicLinkUrl,
                localFilePath = localFilePath,
                serializedData = serializedData,
                zipFilePath = zipFilePath,
                zipEntryPath = zipEntryPath,
                excludeSensitives = excludeSensitives,
            )
        )
    }.getOrNull()

    /**
     * The same rule the node lists apply, so that the folder counts in the sheet header match the
     * row the sheet was opened from. Read once per load, because the sheet is dismissed long before
     * the user changes the setting.
     */
    private suspend fun excludesHiddenNodes(): Boolean = policy.excludesHiddenNodes &&
            runCatching { monitorHiddenNodesEnabledUseCase().first() }.getOrDefault(false) &&
            !runCatching { monitorShowHiddenItemsUseCase().first() }.getOrDefault(true)

    private suspend fun loadIsInBackups(nodeId: NodeId, isInRubbish: Boolean): Boolean =
        runCatching {
            if (isInRubbish) {
                isNodeDeletedFromBackupsUseCase(nodeId)
            } else {
                isNodeInBackupsUseCase(nodeId.longValue)
            }
        }.getOrDefault(false)

    private suspend fun buildBottomSheetItems(
        options: Set<@JvmSuppressWildcards NodeBottomSheetMenuItem<*>>,
        node: TypedNode,
        isInRubbish: Boolean,
        permission: AccessPermission?,
        isInBackUps: Boolean,
        isOwnedByAnotherUser: Boolean,
    ): List<List<NodeActionModeMenuItem>> {
        val effectiveOptions = if (isOwnedByAnotherUser) {
            options.filterNot { it is InfoBottomSheetMenuItem }.toSet()
        } else {
            options
        }
        return nodeBottomSheetActionMapper(
            toolbarOptions = effectiveOptions,
            selectedNode = node,
            isNodeInRubbish = isInRubbish,
            accessPermission = permission,
            isInBackUps = isInBackUps,
            isConnected = uiState.value.isOnline,
            nodeSourceType = nodeSourceType,
        )
            .groupBy { it.group }
            .toSortedMap()
            .mapValues { (_, list) -> list.sortedBy { it.orderInGroup } }
            .values
            .toList()
    }

    private fun NodeViewItem<TypedNode>.withPublicLinkPreview(
        source: TypedNode,
    ): NodeViewItem<TypedNode> {
        if (publicLinkUrl.isNullOrBlank()) return this
        val previewPath = (source as? TypedFileNode)?.previewPath ?: return this
        return copy(thumbnailData = ThumbnailUriRequest(UriPath(previewPath)))
    }

    /**
     * Monitor offline node availability and dismiss the bottom sheet when the node is removed.
     */
    private fun monitorOfflineNodeAvailability(nodeId: Long) {
        offlineMonitorJob?.cancel()
        offlineMonitorJob = viewModelScope.launch {
            monitorOfflineNodeUpdatesUseCase()
                .catch { Timber.e(it) }
                .collect { offlineList ->
                    val handle = nodeId.toString()
                    val stillAvailable = offlineList.any { it.handle == handle }
                    if (!stillAvailable) {
                        uiState.update {
                            it.copy(error = triggered(Exception("Offline node removed")))
                        }
                    }
                }
        }
    }

    /**
     * Rebuilds the options when the offline download of the node starts or stops, and when its
     * offline information is finally saved, so the offline action reflects the actual state while
     * the bottom sheet stays open. It needs the node itself, so it can only be started once the
     * node is loaded.
     */
    private fun monitorOfflineDownloadProgress(node: TypedNode) {
        if (monitoredOfflineDownloadNodeId == node.id) return
        monitoredOfflineDownloadNodeId = node.id
        offlineDownloadMonitorJob?.cancel()
        offlineDownloadMonitorJob = viewModelScope.launch {
            if (!getFeatureFlagValueUseCase(ApiFeatures.OfflineDownloadInProgressState)) {
                return@launch
            }
            merge(
                monitorOfflineDownloadInProgressUseCase(node)
                    .drop(1) // the options were already built with the current value
                    .map { },
                monitorOfflineFileAvailabilityUseCase()
                    .filter { it == nodeId }
                    .map { },
            )
                .catch { Timber.e(it) }
                .collect { getBottomSheetOptions() }
        }
    }

    /**
     * When error consumed
     */
    fun onConsumeErrorState() {
        uiState.update { it.copy(error = consumed()) }
    }

    @AssistedFactory
    interface Factory {
        fun create(
            nodeId: Long,
            nodeSourceType: NodeSourceType,
            partiallyExpand: Boolean,
            @Assisted("chatId") chatId: Long?,
            @Assisted("msgId") msgId: Long?,
            @Assisted("publicLinkUrl") publicLinkUrl: String?,
            @Assisted("localFilePath") localFilePath: String?,
            @Assisted("serializedData") serializedData: String?,
            @Assisted("zipFilePath") zipFilePath: String?,
            @Assisted("zipEntryPath") zipEntryPath: String?,
        ): NodeOptionsBottomSheetViewModel
    }
}
