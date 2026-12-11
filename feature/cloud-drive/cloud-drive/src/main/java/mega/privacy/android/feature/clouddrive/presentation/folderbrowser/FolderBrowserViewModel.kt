package mega.privacy.android.feature.clouddrive.presentation.folderbrowser

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.launch
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.node.NodeSourcePolicyRegistry
import mega.privacy.android.domain.usecase.GetNodeInfoByIdUseCase
import mega.privacy.android.domain.usecase.RootNodeExistsUseCase
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.contact.AreCredentialsVerifiedUseCase
import mega.privacy.android.domain.usecase.contact.GetContactVerificationWarningUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderViewTypeUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderViewTypeUseCase
import mega.privacy.android.domain.usecase.login.IsMegaApiLoggedInUseCase
import mega.privacy.android.domain.usecase.login.MonitorFetchNodesFinishUseCase
import mega.privacy.android.domain.usecase.network.MonitorOfflineModeEnabledUseCase
import mega.privacy.android.domain.usecase.node.GetFolderChildInfoUseCase
import mega.privacy.android.domain.usecase.node.backup.GetDeviceFolderNameUseCase
import mega.privacy.android.domain.usecase.node.GetNodeListPageUseCase
import mega.privacy.android.domain.usecase.node.GetNodeSourceParentIdUseCase
import mega.privacy.android.domain.usecase.node.HandleToBase64UseCase
import mega.privacy.android.domain.usecase.node.IsNodeInBackupsUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesByIdUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSortCloudOrderUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.shares.GetIncomingShareParentUserEmailUseCase
import mega.privacy.android.domain.usecase.shares.GetNodeAccessPermission
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.feature.clouddrive.presentation.folderbrowser.FolderBrowserViewModel.Companion.HIGHLIGHT_PAGE_CAP
import mega.privacy.android.feature.clouddrive.presentation.folderbrowser.model.FolderBrowserAction
import mega.privacy.android.feature.clouddrive.presentation.folderbrowser.model.FolderBrowserUiState
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.paging.NodeListPager
import mega.privacy.android.shared.nodes.paging.NodeListPagerInputs
import mega.privacy.android.shared.nodes.paging.PagedLoadState
import mega.privacy.android.shared.nodes.paging.PagedNodes
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.ViewModeGridMenuItemEvent
import mega.privacy.mobile.analytics.event.ViewModeListMenuItemEvent
import timber.log.Timber

/**
 * Browses one folder of a node source page by page.
 *
 * One [NodeListPager] per (sort order, hidden nodes) key: a key change cancels the pager session
 * and starts a new pager at page 0. Settings that never change while the folder is open are read
 * once up front; title, permission, banner and view type are their own subscriptions writing their
 * own fields of [uiState]. What differs between sources is read from their policies, so the class
 * compares the source with no [NodeSourceType] value.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = FolderBrowserViewModel.Factory::class)
class FolderBrowserViewModel @AssistedInject constructor(
    private val getNodeInfoByIdUseCase: GetNodeInfoByIdUseCase,
    private val getNodeListPageUseCase: GetNodeListPageUseCase,
    private val getFolderChildInfoUseCase: GetFolderChildInfoUseCase,
    private val setViewTypeUseCase: SetViewType,
    private val monitorViewTypeUseCase: MonitorViewType,
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase,
    private val monitorNodeUpdatesByIdUseCase: MonitorNodeUpdatesByIdUseCase,
    private val monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase,
    private val nodeViewItemMapper: NodeViewItemMapper,
    private val getNodeSourceParentIdUseCase: GetNodeSourceParentIdUseCase,
    private val rootNodeExistsUseCase: RootNodeExistsUseCase,
    private val monitorFetchNodesFinishUseCase: MonitorFetchNodesFinishUseCase,
    private val setCloudSortOrderUseCase: SetCloudSortOrder,
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper,
    private val getContactVerificationWarningUseCase: GetContactVerificationWarningUseCase,
    private val areCredentialsVerifiedUseCase: AreCredentialsVerifiedUseCase,
    private val getIncomingShareParentUserEmailUseCase: GetIncomingShareParentUserEmailUseCase,
    private val getNodeAccessPermission: GetNodeAccessPermission,
    private val isNodeInBackupsUseCase: IsNodeInBackupsUseCase,
    private val monitorSortCloudOrderUseCase: MonitorSortCloudOrderUseCase,
    private val handleToBase64UseCase: HandleToBase64UseCase,
    private val monitorFolderViewTypeUseCase: MonitorFolderViewTypeUseCase,
    private val monitorFolderSortOrderUseCase: MonitorFolderSortOrderUseCase,
    private val setFolderViewTypeUseCase: SetFolderViewTypeUseCase,
    private val setFolderSortOrderUseCase: SetFolderSortOrderUseCase,
    private val savedStateHandle: SavedStateHandle,
    private val monitorOfflineModeEnabledUseCase: MonitorOfflineModeEnabledUseCase,
    private val isMegaApiLoggedInUseCase: IsMegaApiLoggedInUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    nodeSourceUiPolicyRegistry: NodeSourceUiPolicyRegistry,
    nodeSourcePolicyRegistry: NodeSourcePolicyRegistry,
    private val getDeviceFolderNameUseCase: GetDeviceFolderNameUseCase,
    @Assisted private val args: Args,
) : ViewModel() {

    private val uiPolicy = nodeSourceUiPolicyRegistry[args.nodeSourceType]
    private val sourcePolicy = nodeSourcePolicyRegistry[args.nodeSourceType]

    val uiState: StateFlow<FolderBrowserUiState>
        field = MutableStateFlow(
            FolderBrowserUiState(
                title = args.title,
                nodeSourceType = args.nodeSourceType,
                sortOptions = uiPolicy.folderSortOptions,
                isRoot = args.isRootNode(),
                allowsUpload = uiPolicy.allowsUpload,
                offersMediaDiscovery = uiPolicy.offersMediaDiscovery,
                optionsSheetExpandsPartially = uiPolicy.optionsSheetExpandsPartially,
            )
        )

    private val pagerInputs = NodeListPagerInputs()

    init {
        viewModelScope.launch { observeFolder() }
        viewModelScope.launch { observeOfflineMode() }
        viewModelScope.launch { loadImportFromAnotherCloud() }
    }

    // The migration tool imports into the Cloud Drive, not into the current folder, so only the
    // root offers it
    private suspend fun loadImportFromAnotherCloud() {
        if (!args.isRootNode() || !uiPolicy.offersImportFromAnotherCloud) return
        val isEnabled = runCatching { getFeatureFlagValueUseCase(ApiFeatures.MigrationTool) }
            .logAndSwallowExceptions()
            .getOrDefault(false)
        uiState.update { it.copy(showsImportFromAnotherCloud = isEnabled) }
    }

    private suspend fun observeOfflineMode() {
        monitorOfflineModeEnabledUseCase()
            .catch { Timber.e(it) }
            .collect { isOfflineMode ->
                val areNodesUnavailableOffline = isOfflineMode && !isMegaApiLoggedIn()
                uiState.update {
                    it.copy(
                        isOfflineMode = isOfflineMode,
                        areNodesUnavailableOffline = areNodesUnavailableOffline,
                    )
                }
            }
    }

    private suspend fun isMegaApiLoggedIn(): Boolean =
        runCatching { isMegaApiLoggedInUseCase() }
            .logAndSwallowExceptions()
            .getOrDefault(false)

    private suspend fun observeFolder(): Unit = coroutineScope {
        val folderId = resolveFolderId()
        val isNodeInBackups = isNodeInBackups(folderId)
        uiState.update { it.copy(currentFolderId = folderId, isNodeInBackups = isNodeInBackups) }
        val nodeUpdates: SharedFlow<NodeChanges> = monitorNodeUpdatesByIdUseCase(
            nodeId = folderId,
            nodeSourceType = args.nodeSourceType,
        )
            .catch { Timber.e(it) }
            .shareIn(this, SharingStarted.Eagerly)
        val folderChanges: Flow<Unit> = nodeUpdates
            .filterNot { it == NodeChanges.Remove }
            .map { }
        val folderKey = folderKey(folderId)
        // Only drives the verified badge of shared nodes, so other sources never ask the SDK
        val isContactVerificationOn = sourcePolicy.showsContactVerification && runCatching {
            getContactVerificationWarningUseCase()
        }.logAndSwallowExceptions().getOrDefault(false)
        // Media counts cost extra in the SDK, so they are only asked for where the Media Discovery
        // entry can appear
        val checksMedia = uiPolicy.offersMediaDiscovery && !args.isRootNode() && !isNodeInBackups
        val sortOrders = monitorFolderSortOrderUseCase(
            folderKey = folderKey,
            orElse = monitorSortCloudOrderUseCase().filterNotNull(),
        ).catch { Timber.e(it) }
        val hiddenNodes = hiddenNodesSettings().shareIn(this, SharingStarted.Eagerly, replay = 1)

        launch {
            folderChanges.onStart { emit(Unit) }.collectLatest {
                refreshFolderDetails(folderId, isContactVerificationOn)
            }
        }
        launch {
            // The counts are of the rows the list can reach, so they follow the same filter, and
            // they are read beside the pages rather than after them
            combine(
                hiddenNodes.map { (_, excludeSensitives) -> excludeSensitives }
                    .distinctUntilChanged(),
                folderChanges.onStart { emit(Unit) },
            ) { excludeSensitives, _ -> excludeSensitives }
                .collectLatest { refreshChildInfo(folderId, it, checksMedia) }
        }
        launch {
            monitorFolderViewTypeUseCase(folderKey = folderKey, orElse = monitorViewTypeUseCase())
                .catch { Timber.e(it) }
                .collect { viewType -> uiState.update { it.copy(currentViewType = viewType) } }
        }
        launch {
            nodeUpdates.filter { it == NodeChanges.Remove }.collect {
                uiState.update { it.copy(navigateBack = triggered) }
            }
        }

        // After process death the first session reloads as many rows as were loaded before, so the
        // list's restored scroll position has items under it; a later key change starts at page 0
        val restoredCount = savedStateHandle.get<Int>(LOADED_COUNT_KEY) ?: 0
        pagerKeys(sortOrders, hiddenNodes).withIndex().collectLatest { (index, key) ->
            val initialCount = if (index == 0) restoredCount else 0
            runPagerSession(folderId, key, initialCount, isContactVerificationOn, folderChanges)
        }
    }

    /**
     * The root of the source at the invalid handle, so the rubbish bin and the Cloud Drive both
     * open their own root; the given folder otherwise
     */
    private suspend fun resolveFolderId(): NodeId = if (args.isRootNode()) {
        awaitNodesFetched()
        runCatching { getNodeSourceParentIdUseCase(args.nodeSourceType, args.currentFolderId) }
            .logAndSwallowExceptions()
            .getOrNull() ?: args.currentFolderId
    } else {
        args.currentFolderId
    }

    // The nodes do not exist while the app is offline, so the folder resolves only after they
    // are fetched. The screen leaves its folder id unresolved until then, which is the state
    // the offline layout of both stacks renders.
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

    private suspend fun refreshFolderDetails(folderId: NodeId, isContactVerificationOn: Boolean) {
        val title = getLatestTitle(folderId)
        val hasWritePermission = hasWritePermission(folderId)
        val showContactNotVerifiedBanner =
            shouldShowContactNotVerifiedBanner(folderId, isContactVerificationOn)
        uiState.update {
            it.copy(
                title = title,
                hasWritePermission = hasWritePermission,
                showContactNotVerifiedBanner = showContactNotVerifiedBanner,
            )
        }
    }

    /**
     * Whether hidden nodes are enabled for the account, and whether they must be left out of the
     * folder queries.
     */
    private fun hiddenNodesSettings(): Flow<Pair<Boolean, Boolean>> = combine(
        monitorHiddenNodesEnabledUseCase().catch { Timber.e(it) },
        monitorShowHiddenItemsUseCase().catch { Timber.e(it) },
    ) { isHiddenNodesEnabled, showHiddenNodes ->
        isHiddenNodesEnabled to
                (isHiddenNodesEnabled && !showHiddenNodes && sourcePolicy.excludesHiddenNodes)
    }

    private fun pagerKeys(
        sortOrders: Flow<SortOrder>,
        hiddenNodes: Flow<Pair<Boolean, Boolean>>,
    ): Flow<PagerKey> = combine(
        sortOrders,
        hiddenNodes,
    ) { sortOrder, (isHiddenNodesEnabled, excludeSensitives) ->
        PagerKey(sortOrder, isHiddenNodesEnabled, excludeSensitives)
    }.distinctUntilChanged()

    /**
     * One pager for one key: runs it, mirrors its state, and suspends until the session is
     * cancelled by the next key
     */
    private suspend fun runPagerSession(
        folderId: NodeId,
        key: PagerKey,
        initialCount: Int,
        isContactVerificationOn: Boolean,
        folderChanges: Flow<Unit>,
    ): Unit = coroutineScope {
        uiState.update {
            it.copy(
                selectedSortOrder = key.sortOrder,
                selectedSortConfiguration = nodeSortConfigurationUiMapper(key.sortOrder),
            )
        }

        val pager = createPager(
            folderId = folderId,
            key = key,
            initialCount = initialCount,
            isContactVerificationOn = isContactVerificationOn
        )

        launch {
            pager.run(
                changes = folderChanges,
                inputs = pagerInputs,
                observers = uiState.subscriptionCount,
            )
        }

        var searchingHighlight =
            args.highlightedNodeId != null || !args.highlightedNodeNames.isNullOrEmpty()

        // A new pager starts empty; the previous items stay until its first page lands
        pager.state.filterNot { it.loadState == PagedLoadState.FirstPage }.collect { paged ->
            if (paged.loadState == PagedLoadState.Idle) {
                if (searchingHighlight) searchingHighlight = pager.loadMoreForHighlight(paged)
                savedStateHandle[LOADED_COUNT_KEY] = paged.items.size
            }
            uiState.update { it.copy(paged = paged) }
        }
    }

    private fun createPager(
        folderId: NodeId,
        key: PagerKey,
        initialCount: Int,
        isContactVerificationOn: Boolean,
    ) = NodeListPager(
        pageSize = PAGE_SIZE,
        initialCount = initialCount,
        load = { page ->
            getNodeListPageUseCase(
                nodeSourceType = args.nodeSourceType,
                parentId = folderId,
                sortOrder = key.sortOrder,
                excludeSensitives = key.excludeSensitives,
                page = page,
            )
        },
        map = { nodes ->
            nodeViewItemMapper(
                nodeList = nodes,
                nodeSourceType = args.nodeSourceType,
                highlightedNodeId = args.highlightedNodeId,
                highlightedNames = args.highlightedNodeNames,
                isHiddenNodesEnabled = key.isHiddenNodesEnabled,
                isContactVerificationOn = isContactVerificationOn,
            )
        },
    )

    /**
     * Asked once the filter is known and again whenever the folder changes, so the app bar total
     * and the Media Discovery entry follow the folder without inspecting the loaded rows
     */
    private suspend fun refreshChildInfo(
        folderId: NodeId,
        excludeSensitives: Boolean,
        checksMedia: Boolean,
    ) {
        val info = runCatching {
            getFolderChildInfoUseCase(
                nodeId = folderId,
                excludeSensitives = excludeSensitives,
                includeMediaCount = checksMedia,
            )
        }.logAndSwallowExceptions().getOrNull()
        uiState.update {
            it.copy(total = info?.total, hasMediaItems = info?.hasMedia == true)
        }
    }

    /**
     * Requests the next page while the highlighted node is not in the list, up to
     * [HIGHLIGHT_PAGE_CAP] pages; past that the search stops silently, as "Locate" does today for
     * a node it cannot find
     *
     * @return whether the search goes on
     */
    private fun NodeListPager<TypedNode>.loadMoreForHighlight(
        paged: PagedNodes<TypedNode>,
    ): Boolean {
        val found = paged.items.any { it.isHighlighted }
        val exhausted = !paged.hasMore || paged.items.size >= HIGHLIGHT_PAGE_CAP * PAGE_SIZE
        if (found || exhausted) return false
        ensureLoaded(paged.items.size + PAGE_SIZE - 1)
        return true
    }

    private suspend fun hasWritePermission(folderId: NodeId): Boolean = runCatching {
        when (getNodeAccessPermission(folderId)) {
            AccessPermission.OWNER, AccessPermission.READWRITE, AccessPermission.FULL -> true
            else -> false
        }
    }.logAndSwallowExceptions().getOrDefault(false)

    private suspend fun isNodeInBackups(folderId: NodeId): Boolean = runCatching {
        isNodeInBackupsUseCase(folderId.longValue)
    }.logAndSwallowExceptions().getOrDefault(false)

    /**
     * The folder's current name; the title already shown stays when the node cannot be read
     */
    private suspend fun getLatestTitle(folderId: NodeId): LocalizedText = runCatching {
        getNodeInfoByIdUseCase(folderId)
    }.logAndSwallowExceptions().getOrNull()?.let { nodeInfo ->
        if (nodeInfo.isNodeKeyDecrypted) {
            LocalizedText.Literal(getDeviceFolderName(folderId) ?: nodeInfo.name)
        } else {
            LocalizedText.StringRes(resId = sharedR.string.shared_items_verify_credentials_undecrypted_folder)
        }
    } ?: uiState.value.title

    private suspend fun getDeviceFolderName(folderId: NodeId): String? = runCatching {
        getDeviceFolderNameUseCase(folderId)
    }.logAndSwallowExceptions().getOrNull()

    private suspend fun shouldShowContactNotVerifiedBanner(
        folderId: NodeId,
        isContactVerificationOn: Boolean,
    ) = runCatching {
        if (uiPolicy.showsContactVerificationBanner && isContactVerificationOn) {
            getIncomingShareParentUserEmailUseCase(folderId)?.let { email ->
                !areCredentialsVerifiedUseCase(email)
            } ?: false
        } else {
            false
        }
    }.logAndSwallowExceptions().getOrDefault(false)

    internal fun setCloudSortOrder(sortConfiguration: NodeSortConfiguration) {
        viewModelScope.launch {
            runCatching {
                setFolderSortOrderUseCase(
                    folderKey = folderKey(currentFolderId()),
                    sortOrder = nodeSortConfigurationUiMapper(sortConfiguration),
                    currentViewType = uiState.value.currentViewType,
                    orElse = { setCloudSortOrderUseCase(it) },
                )
            }.onFailure {
                Timber.e(it, "Failed to set cloud sort order")
            }
        }
    }

    private fun currentFolderId(): NodeId = uiState.value.currentFolderId ?: args.currentFolderId

    /**
     * A category lists the whole account at the invalid handle, so there is no folder to key a
     * preference on
     */
    private suspend fun folderKey(folderId: NodeId): String? =
        folderId.takeIf { !it.isInvalid() }?.let { handleToBase64UseCase(it.longValue) }

    /**
     * @param action the UI action to handle
     */
    fun processAction(action: FolderBrowserAction) {
        when (action) {
            is FolderBrowserAction.ChangeViewTypeClicked -> onChangeViewTypeClicked(action.newViewType)
            is FolderBrowserAction.NavigateBackEventConsumed ->
                uiState.update { it.copy(navigateBack = consumed) }

            is FolderBrowserAction.VisibleRangeChanged ->
                pagerInputs.onVisibleRangeChanged(action.range)

            is FolderBrowserAction.RetryLoadClicked -> pagerInputs.retry()
        }
    }

    private fun onChangeViewTypeClicked(newViewType: ViewType) {
        viewModelScope.launch {
            runCatching {
                setFolderViewTypeUseCase(
                    folderKey = folderKey(currentFolderId()),
                    viewType = newViewType,
                    currentSortOrder = uiState.value.selectedSortOrder,
                    orElse = { setViewTypeUseCase(it) },
                )
            }.onFailure {
                Timber.e(it, "Failed to change view type")
            }.onSuccess {
                Analytics.tracker.trackEvent(
                    when (newViewType) {
                        ViewType.LIST -> ViewModeListMenuItemEvent
                        ViewType.GRID -> ViewModeGridMenuItemEvent
                    }
                )
            }
        }
    }

    private data class PagerKey(
        val sortOrder: SortOrder,
        val isHiddenNodesEnabled: Boolean,
        val excludeSensitives: Boolean,
    )

    /**
     * Factory
     */
    @AssistedFactory
    interface Factory {
        /**
         * @param args the folder to browse
         */
        fun create(args: Args): FolderBrowserViewModel
    }

    /**
     * @property currentFolderId the folder to browse, -1 for the Cloud Drive root
     * @property title the title to show until the folder name is known
     * @property nodeSourceType
     * @property highlightedNodeId the node to scroll to, if any
     * @property highlightedNodeNames the node names to highlight, if any
     */
    data class Args(
        val currentFolderId: NodeId,
        val title: LocalizedText,
        val nodeSourceType: NodeSourceType,
        val highlightedNodeId: NodeId?,
        val highlightedNodeNames: List<String>?,
    ) {
        fun isRootNode() = currentFolderId.isInvalid()
    }

    companion object {
        internal const val PAGE_SIZE = 500
        internal const val HIGHLIGHT_PAGE_CAP = 20
        internal const val LOADED_COUNT_KEY = "folder_browser_loaded_count"
    }
}
