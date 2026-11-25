package mega.privacy.android.feature.clouddrive.presentation.clouddrive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.core.coroutine.takeWhileInclusive
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.account.AccountInactivity
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodesLoadingState
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.node.clouddrive.NodeFetchResult
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.GetNodeInfoByIdUseCase
import mega.privacy.android.domain.usecase.node.backup.GetDeviceFolderNameUseCase
import mega.privacy.android.domain.usecase.GetRootNodeIdUseCase
import mega.privacy.android.domain.usecase.RootNodeExistsUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.login.MonitorFetchNodesFinishUseCase
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.account.AcknowledgeLastPurgeUseCase
import mega.privacy.android.domain.usecase.account.MonitorAccountInactivityUseCase
import mega.privacy.android.domain.usecase.account.SuppressPurgeTimestampUseCase
import mega.privacy.android.domain.usecase.contact.AreCredentialsVerifiedUseCase
import mega.privacy.android.domain.usecase.contact.GetContactVerificationWarningUseCase
import mega.privacy.android.domain.usecase.filebrowser.GetFileBrowserNodeChildrenUseCase
import mega.privacy.android.domain.usecase.folderlink.ContainsMediaItemUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderViewTypeUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderViewTypeUseCase
import mega.privacy.android.domain.usecase.node.HandleToBase64UseCase
import mega.privacy.android.domain.usecase.node.IsNodeInBackupsUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesByIdUseCase
import mega.privacy.android.domain.usecase.node.clouddrive.FetchNodesByIdInChunkUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.network.MonitorOfflineModeEnabledUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSortCloudOrderUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.shares.GetIncomingShareParentUserEmailUseCase
import mega.privacy.android.domain.usecase.shares.GetNodeAccessPermission
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.feature.clouddrive.presentation.clouddrive.model.CloudDriveAction
import mega.privacy.android.feature.clouddrive.presentation.clouddrive.model.CloudDriveUiState
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.TypedNodeItem
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.InactivityPurgeBannerCloseButtonPressedEvent
import mega.privacy.mobile.analytics.event.InactivityPurgeBannerDisplayedEvent
import mega.privacy.mobile.analytics.event.ViewModeGridMenuItemEvent
import mega.privacy.mobile.analytics.event.ViewModeListMenuItemEvent
import timber.log.Timber

/**
 * Cloud drive view model
 *
 * @property getNodeInfoByIdUseCase
 * @property getFileBrowserNodeChildrenUseCase
 * @property setViewTypeUseCase
 * @property monitorViewTypeUseCase
 * @property monitorShowHiddenItemsUseCase
 * @property monitorNodeUpdatesByIdUseCase
 * @property monitorHiddenNodesEnabledUseCase
 * @property nodeViewItemMapper
 * @property getRootNodeIdUseCase
 * @property rootNodeExistsUseCase
 * @property monitorFetchNodesFinishUseCase
 * @property fetchNodesByIdInChunkUseCase
 * @property setCloudSortOrderUseCase
 * @property nodeSortConfigurationUiMapper
 * @property getContactVerificationWarningUseCase
 * @property areCredentialsVerifiedUseCase
 * @property getIncomingShareParentUserEmailUseCase
 * @property getNodeAccessPermission
 * @property monitorSortCloudOrderUseCase
 * @property containsMediaItemUseCase
 * @property nodeSourceUiPolicyRegistry
 * @property args
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = CloudDriveViewModel.Factory::class)
class CloudDriveViewModel @AssistedInject constructor(
    private val getNodeInfoByIdUseCase: GetNodeInfoByIdUseCase,
    private val getFileBrowserNodeChildrenUseCase: GetFileBrowserNodeChildrenUseCase,
    private val setViewTypeUseCase: SetViewType,
    private val monitorViewTypeUseCase: MonitorViewType,
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase,
    private val monitorNodeUpdatesByIdUseCase: MonitorNodeUpdatesByIdUseCase,
    private val monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase,
    private val nodeViewItemMapper: NodeViewItemMapper,
    private val getRootNodeIdUseCase: GetRootNodeIdUseCase,
    private val rootNodeExistsUseCase: RootNodeExistsUseCase,
    private val monitorFetchNodesFinishUseCase: MonitorFetchNodesFinishUseCase,
    private val fetchNodesByIdInChunkUseCase: FetchNodesByIdInChunkUseCase,
    private val setCloudSortOrderUseCase: SetCloudSortOrder,
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper,
    private val getContactVerificationWarningUseCase: GetContactVerificationWarningUseCase,
    private val areCredentialsVerifiedUseCase: AreCredentialsVerifiedUseCase,
    private val getIncomingShareParentUserEmailUseCase: GetIncomingShareParentUserEmailUseCase,
    private val getNodeAccessPermission: GetNodeAccessPermission,
    private val isNodeInBackupsUseCase: IsNodeInBackupsUseCase,
    private val monitorSortCloudOrderUseCase: MonitorSortCloudOrderUseCase,
    private val containsMediaItemUseCase: ContainsMediaItemUseCase,
    private val monitorAccountInactivityUseCase: MonitorAccountInactivityUseCase,
    private val acknowledgeLastPurgeUseCase: AcknowledgeLastPurgeUseCase,
    private val suppressPurgeTimestampUseCase: SuppressPurgeTimestampUseCase,
    private val handleToBase64UseCase: HandleToBase64UseCase,
    private val monitorFolderViewTypeUseCase: MonitorFolderViewTypeUseCase,
    private val monitorFolderSortOrderUseCase: MonitorFolderSortOrderUseCase,
    private val setFolderViewTypeUseCase: SetFolderViewTypeUseCase,
    private val setFolderSortOrderUseCase: SetFolderSortOrderUseCase,
    private val nodeSourceUiPolicyRegistry: NodeSourceUiPolicyRegistry,
    private val monitorOfflineModeEnabledUseCase: MonitorOfflineModeEnabledUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val getDeviceFolderNameUseCase: GetDeviceFolderNameUseCase,
    @Assisted private val args: Args,
) : ViewModel() {

    internal val uiState: StateFlow<CloudDriveUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            monitorContentState().onStart { emit(loadingState) },
            monitorOfflineMode(),
        ) { state, isOfflineMode ->
            state.withOfflineMode(isOfflineMode)
        }.asUiStateFlow(
            scope = viewModelScope,
            initialValue = loadingState,
        )
    }

    private val loadingState = CloudDriveUiState.Loading(
        title = args.title,
        currentViewType = ViewType.LIST,
        nodeSourceType = args.nodeSourceType,
        isCloudDriveRoot = args.isRootNode(),
    )

    private fun monitorOfflineMode(): Flow<Boolean> =
        monitorOfflineModeEnabledUseCase().catch { Timber.e(it) }

    private fun monitorContentState(): Flow<CloudDriveUiState> =
        combine(
            stateDataFlow(),
            stateUpdatesFlow(),
            accountInactivityFlow,
            flow { emit(showsImportFromAnotherCloud()) }.onStart { emit(false) },
        ) { stateData, stateUpdates, accountInactivity, showsImportFromAnotherCloud ->
            CloudDriveUiState.Data(
                isCloudDriveRoot = args.isRootNode(),
                nodeSourceType = args.nodeSourceType,
                title = stateData.title,
                currentFolderId = stateData.currentFolderId,
                currentViewType = stateUpdates.currentViewType,
                hasWritePermission = stateData.hasWritePermission,
                isNodeInBackups = stateData.isNodeInBackups,
                nodesLoadingState = stateData.loadingState,
                items = stateData.nodeUiItems,
                hasMediaItems = stateData.hasMediaItems,
                showContactNotVerifiedBanner = stateUpdates.showContactNotVerifiedBanner,
                navigateBack = stateUpdates.navigateBackEvent,
                selectedSortOrder = stateUpdates.sortOrder,
                selectedSortConfiguration = stateUpdates.sortConfiguration,
                sortOptions = folderSortOptions,
                inactivityMonths = accountInactivity?.inactivityMonths,
                purgeTimestamp = accountInactivity?.purgeTimestamp,
                showsImportFromAnotherCloud = showsImportFromAnotherCloud,
                optionsSheetExpandsPartially = optionsSheetExpandsPartially,
            )
        }

    // The migration tool imports into the Cloud Drive, not into the current folder, so only the
    // root offers it
    private suspend fun showsImportFromAnotherCloud(): Boolean {
        val offered = nodeSourceUiPolicyRegistry[args.nodeSourceType].offersImportFromAnotherCloud
        if (!args.isRootNode() || !offered) return false
        return runCatching { getFeatureFlagValueUseCase(ApiFeatures.MigrationTool) }
            .logAndSwallowExceptions()
            .getOrDefault(false)
    }

    private val folderSortOptions = nodeSourceUiPolicyRegistry[args.nodeSourceType].folderSortOptions

    private val optionsSheetExpandsPartially =
        nodeSourceUiPolicyRegistry[args.nodeSourceType].optionsSheetExpandsPartially

    private fun stateDataFlow(): Flow<StateData> = currentFolderIdFlow.flatMapLatest { folderId ->
        val nodeInBackups = isNodeInBackups(folderId)
        getHiddenNodesSettingsFlow()
            .map { (isHiddenNodesEnabled, showHiddenNodes) ->
                isHiddenNodesEnabled to (isHiddenNodesEnabled && !showHiddenNodes && !isSharedSourceType) // Hidden nodes are shown in shares screen
            }
            .distinctUntilChanged()
            .flatMapLatest { (isHiddenNodesEnabled, excludeSensitives) ->
                monitorSortOrderFlow.flatMapLatest { sortOrder ->
                    combine(
                        monitorNodeUpdatesFlow.filterNot { it == NodeChanges.Remove }
                            .map { getLatestTitle() to hasWritePermission(folderId) }
                            .onStart { emit(getLatestTitle() to hasWritePermission(folderId)) },
                        fetchNodesByIdInChunkUseCase(
                            folderId,
                            excludeSensitives = excludeSensitives,
                            sortOrder = sortOrder,
                        )
                            .catch { Timber.e(it) }
                            .takeWhileInclusive { it.loadingState == NodesLoadingState.PartiallyLoaded }
                            .onCompletion {
                                emitAll(getMonitoredNodesFlow(folderId, excludeSensitives, sortOrder))
                            },
                        flowOf(runCatching { getContactVerificationWarningUseCase() }.getOrDefault(false))
                    ) { (title, hasWritePermission), fetchResult, contactVerificationEnabled ->
                        val nodeUiItems = nodeViewItemMapper(
                            nodeList = fetchResult.typedNodes,
                            nodeSourceType = args.nodeSourceType,
                            highlightedNodeId = args.highlightedNodeId,
                            highlightedNames = args.highlightedNodeNames,
                            isHiddenNodesEnabled = isHiddenNodesEnabled,
                            isContactVerificationOn = contactVerificationEnabled,
                        )

                        StateData(
                            currentFolderId = folderId,
                            title = title,
                            hasWritePermission = hasWritePermission,
                            isNodeInBackups = nodeInBackups,
                            loadingState = fetchResult.loadingState,
                            hasMediaItems = fetchResult.hasMediaItems,
                            nodeUiItems = nodeUiItems
                        )
                    }
                }
            }
    }

    private val currentFolderIdFlow: Flow<NodeId> by lazy(LazyThreadSafetyMode.NONE) {
        flow { emit(currentFolderId()) }
            .shareIn(viewModelScope, SharingStarted.Eagerly, replay = 1)
    }

    private suspend fun currentFolderId(): NodeId = if (args.isRootNode()) {
        awaitNodesFetched()
        getRootNodeIdUseCase() ?: args.currentFolderId
    } else {
        args.currentFolderId
    }

    private suspend fun awaitNodesFetched() {
        channelFlow {
            launch(start = CoroutineStart.UNDISPATCHED) {
                monitorFetchNodesFinishUseCase().collect { send(Unit) }
            }
            send(Unit)
        }.conflate()
            .map {
                runCatching { rootNodeExistsUseCase() }
                    .logAndSwallowExceptions()
                    .getOrDefault(false)
            }
            .first { it }
    }

    /**
     * The view type to apply to the current folder: the per-folder value when the feature is on,
     * otherwise the global view type.
     */
    private fun effectiveViewTypeFlow(folderKey: String): Flow<ViewType> =
        monitorFolderViewTypeUseCase(folderKey, orElse = monitorViewTypeUseCase())

    /**
     * The effective sort order for this (fixed) folder as state: the per-folder value when the
     * feature is on, otherwise the global cloud sort order. Exposes [StateFlow.value] for the fetch.
     */
    private val monitorSortOrderFlow: StateFlow<SortOrder> by lazy(LazyThreadSafetyMode.NONE) {
        currentFolderIdFlow
            .flatMapLatest { folderId ->
                monitorFolderSortOrderUseCase(
                    folderKey = handleToBase64UseCase(folderId.longValue),
                    orElse = monitorSortCloudOrderUseCase().filterNotNull(),
                )
            }
            .distinctUntilChanged()
            .catch { Timber.e(it) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, SortOrder.ORDER_DEFAULT_ASC)
    }

    private fun stateUpdatesFlow(): Flow<StateUpdates> =
        currentFolderIdFlow.flatMapLatest { folderId ->
            val folderKey = handleToBase64UseCase(folderId.longValue)
            combine(
                effectiveViewTypeFlow(folderKey)
                    .catch { Timber.e(it) },
                monitorFolderUpdatesFlow.mapLatest {
                    shouldShowContactNotVerifiedBanner(folderId)
                },
                monitorSortOrderFlow
                    .map { sortOrder ->
                        sortOrder to nodeSortConfigurationUiMapper(sortOrder)
                    },
                deletedFlow
            ) { viewType, shouldShowContactNotVerifiedBanner, (sortOrder, sortConfiguration), navigateBackEvent ->
                StateUpdates(
                    currentViewType = viewType,
                    sortOrder = sortOrder,
                    sortConfiguration = sortConfiguration,
                    navigateBackEvent = navigateBackEvent,
                    showContactNotVerifiedBanner = shouldShowContactNotVerifiedBanner,
                )
            }
        }

    private val monitorNodeUpdatesFlow: SharedFlow<NodeChanges> by lazy(LazyThreadSafetyMode.NONE) {
        monitorNodeUpdatesByIdUseCase(
            nodeId = args.currentFolderId,
            nodeSourceType = args.nodeSourceType
        ).catch { Timber.e(it) }
            .shareIn(viewModelScope, SharingStarted.WhileSubscribed())
    }

    private val backNavigationHandledChannel =
        Channel<Boolean>(onBufferOverflow = BufferOverflow.DROP_OLDEST)

    private val deletedFlow = merge(
        monitorNodeUpdatesFlow.filter { it == NodeChanges.Remove }
            .map { triggered },
        backNavigationHandledChannel.receiveAsFlow().map { consumed }
    ).stateIn(viewModelScope, SharingStarted.Eagerly, consumed)

    private val accountInactivityFlow: Flow<AccountInactivity?> =
        monitorAccountInactivityUseCase().catch { Timber.e(it) }

    init {
        viewModelScope.launch {
            accountInactivityFlow.filterNotNull().take(1).collect {
                Analytics.tracker.trackEvent(InactivityPurgeBannerDisplayedEvent)
            }
        }
    }

    private val monitorFolderUpdatesFlow by lazy(LazyThreadSafetyMode.NONE) {
        monitorNodeUpdatesFlow
            .filterNot { it == NodeChanges.Remove }
            .map { Unit }
            .onStart { emit(Unit) }
            .shareIn(viewModelScope, SharingStarted.WhileSubscribed())
    }

    private suspend fun hasWritePermission(
        folderId: NodeId,
    ): Boolean = runCatching {
        val accessPermission = getNodeAccessPermission(folderId)
        accessPermission == AccessPermission.OWNER ||
                accessPermission == AccessPermission.READWRITE ||
                accessPermission == AccessPermission.FULL
    }.onFailure {
        Timber.e(it, "Failed to check write permission")
    }.getOrDefault(false)

    private suspend fun isNodeInBackups(
        folderId: NodeId,
    ): Boolean = runCatching {
        isNodeInBackupsUseCase(folderId.longValue)
    }.onFailure {
        Timber.e(it, "Failed to check if node is in backups")
    }.getOrDefault(false)

    private val isSharedSourceType: Boolean
        get() = args.nodeSourceType == NodeSourceType.INCOMING_SHARES ||
                args.nodeSourceType == NodeSourceType.OUTGOING_SHARES

    private suspend fun getLatestTitle() = runCatching {
        getNodeInfoByIdUseCase(args.currentFolderId)
    }.mapCatching { nodeInfo ->
        if (nodeInfo?.isNodeKeyDecrypted == false) {
            LocalizedText.StringRes(resId = sharedR.string.shared_items_verify_credentials_undecrypted_folder)
        } else {
            LocalizedText.Literal(getDeviceFolderName() ?: nodeInfo?.name ?: "")
        }
    }.onFailure {
        Timber.e(it, "Failed to get node name for title update")
    }.getOrDefault(
        LocalizedText.Literal("")
    )

    private suspend fun getDeviceFolderName(): String? = runCatching {
        getDeviceFolderNameUseCase(args.currentFolderId)
    }.onFailure {
        Timber.e(it, "Failed to get the device name for the title")
    }.getOrNull()

    private fun getHiddenNodesSettingsFlow(): Flow<Pair<Boolean, Boolean>> = combine(
        monitorHiddenNodesEnabledUseCase()
            .catch { Timber.e(it) },
        monitorShowHiddenItemsUseCase()
            .catch { Timber.e(it) },
        ::Pair
    )

    private fun getMonitoredNodesFlow(
        folderId: NodeId,
        excludeSensitives: Boolean,
        sortOrder: SortOrder,
    ) = monitorFolderUpdatesFlow
        .mapLatest {
            val nodes = getFileBrowserNodeChildrenUseCase(
                parentHandle = folderId.longValue,
                excludeSensitives = excludeSensitives,
                sortOrder = sortOrder,
            )
            val hasMediaItems = containsMediaItemUseCase(nodes)

            NodeFetchResult(
                loadingState = NodesLoadingState.FullyLoaded,
                hasMediaItems = hasMediaItems,
                typedNodes = nodes
            )
        }

    private suspend fun shouldShowContactNotVerifiedBanner(folderId: NodeId) = runCatching {
        return if (isSharedSourceType
            && args.nodeSourceType == NodeSourceType.INCOMING_SHARES
            && getContactVerificationWarningUseCase()
        ) {
            getIncomingShareParentUserEmailUseCase(folderId)?.let { email ->
                !areCredentialsVerifiedUseCase(email)
            } ?: false
        } else false
    }.onFailure { Timber.e(it) }
        .getOrDefault(false)

    internal fun setCloudSortOrder(sortConfiguration: NodeSortConfiguration) {
        viewModelScope.launch {
            runCatching {
                val order = nodeSortConfigurationUiMapper(sortConfiguration)
                setFolderSortOrderUseCase(
                    folderKey = handleToBase64UseCase(currentFolderId().longValue),
                    sortOrder = order,
                    currentViewType = currentViewType(),
                    orElse = { setCloudSortOrderUseCase(it) },
                )
            }.onFailure {
                Timber.e(it, "Failed to set cloud sort order")
            }
        }
    }

    private fun currentViewType(): ViewType =
        (uiState.value as? CloudDriveUiState.Data)?.currentViewType ?: ViewType.LIST

    /**
     * Process CloudDriveAction and call relevant methods
     * @param action
     */
    fun processAction(action: CloudDriveAction) {
        when (action) {
            is CloudDriveAction.ChangeViewTypeClicked -> onChangeViewTypeClicked(action.newViewType)
            is CloudDriveAction.NavigateBackEventConsumed -> onNavigateBackEventConsumed()
            is CloudDriveAction.InactivityBannerDismissed ->
                onInactivityBannerDismissed(action.purgeTimestamp)
        }
    }

    private fun onInactivityBannerDismissed(purgeTimestamp: Long) {
        Analytics.tracker.trackEvent(InactivityPurgeBannerCloseButtonPressedEvent)
        // Optimistically hide the banner app-wide for the rest of the session, then acknowledge
        // on the server. On failure the event simply re-fires on the next session.
        suppressPurgeTimestampUseCase(purgeTimestamp)
        viewModelScope.launch {
            runCatching {
                acknowledgeLastPurgeUseCase(purgeTimestamp)
            }.onSuccess {
                Timber.d("InactiveBanner setLastPurgeAcknowledged success, purgeTs=$purgeTimestamp")
            }.onFailure {
                Timber.e(it, "InactiveBanner setLastPurgeAcknowledged failed, purgeTs=$purgeTimestamp")
            }
        }
    }

    private fun onChangeViewTypeClicked(newViewType: ViewType) {
        viewModelScope.launch {
            runCatching {
                setFolderViewTypeUseCase(
                    folderKey = handleToBase64UseCase(currentFolderId().longValue),
                    viewType = newViewType,
                    currentSortOrder = monitorSortOrderFlow.value,
                    orElse = { setViewTypeUseCase(it) },
                )
            }.onFailure {
                Timber.e(it, "Failed to change view type")
            }.onSuccess {
                val event = when (newViewType) {
                    ViewType.LIST -> ViewModeListMenuItemEvent
                    ViewType.GRID -> ViewModeGridMenuItemEvent
                }
                Analytics.tracker.trackEvent(event)
            }
        }
    }

    private fun onNavigateBackEventConsumed() {
        viewModelScope.launch { backNavigationHandledChannel.send(true) }
    }

    /**
     * Factory
     */
    @AssistedFactory
    interface Factory {
        /**
         * Create
         *
         * @param args
         * @return CloudDriveViewModel instance
         */
        fun create(args: Args): CloudDriveViewModel
    }

    /**
     * Args
     *
     * @property currentFolderId
     * @property title
     * @property nodeSourceType
     * @property highlightedNodeId
     * @property highlightedNodeNames
     *
     */
    data class Args(
        val currentFolderId: NodeId,
        val title: LocalizedText,
        val nodeSourceType: NodeSourceType,
        val highlightedNodeId: NodeId?,
        val highlightedNodeNames: List<String>?,
    ) {
        /**
         * Is root node
         */
        fun isRootNode() = currentFolderId.longValue == -1L
    }
}

/**
 * State data
 *
 * @property currentFolderId
 * @property title
 * @property hasWritePermission
 * @property loadingState
 * @property hasMediaItems
 * @property nodeUiItems
 */
private data class StateData(
    val currentFolderId: NodeId,
    val title: LocalizedText,
    val hasWritePermission: Boolean,
    val isNodeInBackups: Boolean,
    val loadingState: NodesLoadingState,
    val hasMediaItems: Boolean,
    val nodeUiItems: List<TypedNodeItem<TypedNode>>,
)

/**
 * State updates
 *
 * @property sortOrder
 * @property sortConfiguration
 * @property navigateBackEvent
 * @property currentViewType
 * @property showContactNotVerifiedBanner
 */
private data class StateUpdates(
    val sortOrder: SortOrder,
    val sortConfiguration: NodeSortConfiguration,
    val navigateBackEvent: StateEvent,
    val currentViewType: ViewType,
    val showContactNotVerifiedBanner: Boolean,
)
