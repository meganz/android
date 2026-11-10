package mega.privacy.android.feature.clouddrive.presentation.folderlink

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.folderlink.FolderLoginStatus
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.RecentlyViewedLinkType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.node.ViewedLink
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.exception.FetchFolderNodesException
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.HasCredentialsUseCase
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.StopAudioService
import mega.privacy.android.domain.usecase.advertisements.QueryAdsUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.folderlink.ContainsMediaItemUseCase
import mega.privacy.android.domain.usecase.folderlink.FetchFolderNodesUseCase
import mega.privacy.android.domain.usecase.folderlink.GetFolderLinkChildInfoUseCase
import mega.privacy.android.domain.usecase.folderlink.GetFolderLinkChildrenNodesUseCase
import mega.privacy.android.domain.usecase.folderlink.GetFolderLinkChildrenPageUseCase
import mega.privacy.android.domain.usecase.filelink.GetNewFormatPublicLinkUseCase
import mega.privacy.android.domain.usecase.folderlink.GetFolderParentNodeUseCase
import mega.privacy.android.domain.usecase.folderlink.GetPublicChildNodeFromIdUseCase
import mega.privacy.android.domain.usecase.folderlink.LoginToFolderUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderViewTypeUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderViewTypeUseCase
import mega.privacy.android.domain.usecase.node.HandleToBase64UseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSortCloudOrderUseCase
import mega.privacy.android.domain.usecase.viewedlinks.RemoveViewedLinkByUrlUseCase
import mega.privacy.android.domain.usecase.viewedlinks.SaveViewedLinkUseCase
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.feature.clouddrive.presentation.folderlink.model.FolderLinkAction
import mega.privacy.android.feature.clouddrive.presentation.folderlink.model.FolderLinkContentState
import mega.privacy.android.feature.clouddrive.presentation.folderlink.model.FolderLinkUiState
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.shared.nodes.paging.NodeListPager
import mega.privacy.android.shared.nodes.paging.NodeListPagerInputs
import mega.privacy.android.shared.nodes.paging.PagedLoadState
import mega.privacy.android.shared.nodes.paging.PagedNodes
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import mega.privacy.mobile.analytics.event.ViewModeGridMenuItemEvent
import mega.privacy.mobile.analytics.event.ViewModeListMenuItemEvent
import timber.log.Timber

/**
 * Browses a folder link: one session (login, decryption key, ads) and the folder the user is in.
 *
 * Behind [ApiFeatures.FolderLinkPagination] the folder loads page by page: one [NodeListPager]
 * per (folder, sort order) key, cancelled and started again at page 0 when the folder or the
 * order changes. With the flag off the folder is read in one call, as before.
 */
@HiltViewModel(assistedFactory = FolderLinkViewModel.Factory::class)
internal class FolderLinkViewModel @AssistedInject constructor(
    private val loginToFolderUseCase: LoginToFolderUseCase,
    private val hasCredentialsUseCase: HasCredentialsUseCase,
    private val fetchFolderNodesUseCase: FetchFolderNodesUseCase,
    private val getFolderLinkChildrenNodesUseCase: GetFolderLinkChildrenNodesUseCase,
    private val getFolderLinkChildrenPageUseCase: GetFolderLinkChildrenPageUseCase,
    private val getFolderLinkChildInfoUseCase: GetFolderLinkChildInfoUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val getFolderParentNodeUseCase: GetFolderParentNodeUseCase,
    private val getPublicChildNodeFromIdUseCase: GetPublicChildNodeFromIdUseCase,
    private val containsMediaItemUseCase: ContainsMediaItemUseCase,
    private val nodeViewItemMapper: NodeViewItemMapper,
    private val monitorSortCloudOrderUseCase: MonitorSortCloudOrderUseCase,
    private val setCloudSortOrderUseCase: SetCloudSortOrder,
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper,
    private val monitorViewTypeUseCase: MonitorViewType,
    private val setViewTypeUseCase: SetViewType,
    private val stopAudioService: StopAudioService,
    private val saveViewedLinkUseCase: SaveViewedLinkUseCase,
    private val removeViewedLinkByUrlUseCase: RemoveViewedLinkByUrlUseCase,
    private val queryAdsUseCase: QueryAdsUseCase,
    private val handleToBase64UseCase: HandleToBase64UseCase,
    private val getNewFormatPublicLinkUseCase: GetNewFormatPublicLinkUseCase,
    private val monitorFolderViewTypeUseCase: MonitorFolderViewTypeUseCase,
    private val monitorFolderSortOrderUseCase: MonitorFolderSortOrderUseCase,
    private val setFolderViewTypeUseCase: SetFolderViewTypeUseCase,
    private val setFolderSortOrderUseCase: SetFolderSortOrderUseCase,
    @ApplicationScope private val applicationScope: CoroutineScope,
    nodeSourceUiPolicyRegistry: NodeSourceUiPolicyRegistry,
    @Assisted private val args: Args,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        FolderLinkUiState(
            url = args.uriString,
            shareUrl = args.uriString?.let { getNewFormatPublicLinkUseCase(it) },
            isOpenedAtEntryFolder = args.entryFolderHandle != null,
            sortOptions = nodeSourceUiPolicyRegistry[NodeSourceType.FOLDER_LINK].sortOptions,
        )
    )
    val uiState: StateFlow<FolderLinkUiState> = _uiState.asStateFlow()
    private var browseFolderJob: Job? = null
    private val pagerInputs = NodeListPagerInputs()

    /**
     * Whether the folder loads page by page. Resolved beside the login rather than before it,
     * because a guest opens a link from a cold start, where the API flags can still be loading;
     * it is awaited only where the two load paths part, after the login has answered.
     */
    private val isPaged: Deferred<Boolean> = viewModelScope.async {
        runCatching { getFeatureFlagValueUseCase(ApiFeatures.FolderLinkPagination) }
            .logAndSwallowExceptions()
            .getOrDefault(false)
    }

    /**
     * The current folder's node handle, or null before a folder has loaded. Per-folder sort and
     * view mode re-key off this so navigating into a subfolder applies that folder's preference.
     */
    private val currentFolderHandleFlow =
        _uiState.map { it.currentFolderNode?.id?.longValue }.distinctUntilChanged()

    init {
        monitorViewType()
        monitorSortOrder()
        viewModelScope.launch {
            if (isPaged.await()) {
                _uiState.update { it.copy(isPaged = true) }
                observePages()
            }
        }
        viewModelScope.launch {
            checkCredentials()
            when {
                args.entryFolderHandle != null -> openEntryFolder(args.entryFolderHandle)
                args.uriString != null -> loginToFolder(args.uriString)
            }
        }
    }

    /**
     * Open a folder of an already opened folder link directly, reusing the existing folder
     * session instead of logging into the link again. Falls back to a fresh folder login when
     * the session is gone (e.g. after process death).
     */
    private suspend fun openEntryFolder(entryFolderHandle: Long) {
        _uiState.update { it.copy(contentState = FolderLinkContentState.Loading) }
        val childFolder = runCatching {
            getPublicChildNodeFromIdUseCase(NodeId(entryFolderHandle)) as? TypedFolderNode
        }.onFailure { Timber.e(it) }.getOrNull()
        when {
            childFolder != null -> {
                _uiState.update {
                    it.copy(
                        isFolderLoggedIn = true,
                        currentFolderNode = childFolder,
                    )
                }
                refreshCurrentFolder()
                queryAds(entryFolderHandle)
            }

            args.uriString != null -> loginToFolder(args.uriString)

            else -> _uiState.update { it.copy(contentState = FolderLinkContentState.Unavailable) }
        }
    }

    fun processAction(action: FolderLinkAction) {
        when (action) {
            is FolderLinkAction.DecryptionKeyEntered -> onDecryptionKeyEntered(action.key)
            FolderLinkAction.DecryptionKeyDialogDismissed -> onDecryptionKeyDialogDismissed()
            is FolderLinkAction.ItemClicked -> onItemClicked(action.node)
            FolderLinkAction.BackPressed -> handleBackPress()
            FolderLinkAction.NavigateBackEventConsumed -> onNavigateBackEventConsumed()
            FolderLinkAction.OpenedFileNodeHandled -> onOpenedFileNodeHandled()
            FolderLinkAction.OpenDeepLinkedFileEventConsumed -> onOpenDeepLinkedFileEventConsumed()
            is FolderLinkAction.SortOrderChanged -> setSortOrder(action.sortConfiguration)
            FolderLinkAction.ChangeViewTypeClicked -> onChangeViewTypeClicked()
            FolderLinkAction.GuestBannerDismissed -> onGuestBannerDismissed()
            is FolderLinkAction.VisibleRangeChanged -> pagerInputs.onVisibleRangeChanged(action.range)
            FolderLinkAction.RetryLoadClicked -> pagerInputs.retry()
        }
    }

    /**
     * The pager follows the folder and the sort order in the state, so a folder opened in place
     * and a sort order change go through one path; the media flag follows the folder only
     */
    private suspend fun observePages(): Unit = coroutineScope {
        launch {
            currentFolderHandleFlow.filterNotNull().collectLatest { refreshChildInfo(NodeId(it)) }
        }
        _uiState
            .map { state ->
                state.currentFolderNode?.id?.let { PagerKey(it, state.selectedSortOrder) }
            }
            .filterNotNull()
            .distinctUntilChanged()
            .collectLatest { key -> runPagerSession(key) }
    }

    /**
     * One pager for one key: runs it, mirrors its state, and suspends until the session is
     * cancelled by the next key
     */
    private suspend fun runPagerSession(key: PagerKey): Unit = coroutineScope {
        val pager = NodeListPager(
            pageSize = PAGE_SIZE,
            load = { page ->
                getFolderLinkChildrenPageUseCase(
                    parentId = key.folderId,
                    sortOrder = key.sortOrder,
                    page = page,
                )
            },
            map = { nodes -> mapItems(nodes) },
        )
        launch {
            // A public folder gets no node updates, so nothing re-reads the loaded rows
            pager.run(
                changes = emptyFlow(),
                inputs = pagerInputs,
                observers = _uiState.subscriptionCount,
            )
        }
        // A new pager starts empty; the rows shown stay until its first page lands
        pager.state.filterNot { it.loadState == PagedLoadState.FirstPage }.collect { paged ->
            _uiState.update {
                it.copy(
                    paged = paged,
                    contentState = if (paged.loadState == PagedLoadState.FirstPageFailed) {
                        FolderLinkContentState.Unavailable
                    } else {
                        FolderLinkContentState.Loaded
                    },
                )
            }
        }
    }

    private suspend fun refreshChildInfo(folderId: NodeId) {
        val info = runCatching {
            getFolderLinkChildInfoUseCase(nodeId = folderId, includeMediaCount = true)
        }.logAndSwallowExceptions().getOrNull()
        _uiState.update { it.copy(hasMediaItems = info?.hasMedia == true, total = info?.total) }
    }

    private suspend fun mapItems(nodes: List<TypedNode>) = nodeViewItemMapper(
        nodeList = nodes,
        highlightedNodeId = null,
        isHiddenNodesEnabled = false,
        highlightedNames = null,
        isContactVerificationOn = false,
        isPublicNodes = true,
    )

    private fun onGuestBannerDismissed() {
        _uiState.update { it.copy(isGuestBannerDismissed = true) }
    }

    private fun onNavigateBackEventConsumed() {
        _uiState.update {
            it.copy(navigateBackEvent = consumed)
        }
    }

    private fun onChangeViewTypeClicked() {
        viewModelScope.launch {
            runCatching {
                val state = _uiState.value
                val toggledViewType = when (state.currentViewType) {
                    ViewType.LIST -> ViewType.GRID
                    ViewType.GRID -> ViewType.LIST
                }
                val folderKey = state.currentFolderNode?.id?.longValue
                    ?.let { handleToBase64UseCase(it) }
                if (folderKey == null) {
                    setViewTypeUseCase(toggledViewType)
                } else {
                    setFolderViewTypeUseCase(
                        folderKey = folderKey,
                        viewType = toggledViewType,
                        currentSortOrder = state.selectedSortOrder,
                        orElse = { setViewTypeUseCase(it) },
                    )
                }
                val event = when (toggledViewType) {
                    ViewType.LIST -> ViewModeListMenuItemEvent
                    ViewType.GRID -> ViewModeGridMenuItemEvent
                }
                Analytics.tracker.trackEvent(event)
            }.onFailure {
                Timber.e(it, "Failed to change view type")
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun monitorViewType() {
        viewModelScope.launch {
            currentFolderHandleFlow
                .flatMapLatest { handle ->
                    val orElse = monitorViewTypeUseCase()
                    if (handle == null) orElse
                    else monitorFolderViewTypeUseCase(
                        folderKey = handleToBase64UseCase(handle),
                        orElse = orElse,
                    )
                }
                .catch { Timber.e(it) }
                .collect { viewType ->
                    _uiState.update { it.copy(currentViewType = viewType) }
                }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun monitorSortOrder() {
        currentFolderHandleFlow
            .flatMapLatest { handle ->
                val orElse = monitorSortCloudOrderUseCase().filterNotNull()
                if (handle == null) orElse
                else monitorFolderSortOrderUseCase(
                    folderKey = handleToBase64UseCase(handle),
                    orElse = orElse,
                )
            }
            .catch { Timber.e(it) }
            .onEach { order ->
                val changed = _uiState.value.selectedSortOrder != order
                updateSortOrder(order)
                if (changed) refreshCurrentFolder()
            }
            .launchIn(viewModelScope)
    }

    private fun updateSortOrder(sortOrder: SortOrder) {
        val sortConfiguration = nodeSortConfigurationUiMapper(sortOrder)
        _uiState.update {
            it.copy(
                selectedSortOrder = sortOrder,
                selectedSortConfiguration = sortConfiguration,
            )
        }
    }

    fun setSortOrder(sortConfiguration: NodeSortConfiguration) {
        viewModelScope.launch {
            runCatching {
                val state = _uiState.value
                val order = nodeSortConfigurationUiMapper(sortConfiguration)
                val folderKey = state.currentFolderNode?.id?.longValue
                    ?.let { handleToBase64UseCase(it) }
                if (folderKey == null) {
                    setCloudSortOrderUseCase(order)
                } else {
                    setFolderSortOrderUseCase(
                        folderKey = folderKey,
                        sortOrder = order,
                        currentViewType = state.currentViewType,
                        orElse = { setCloudSortOrderUseCase(it) },
                    )
                }
            }.onFailure {
                Timber.e(it, "Failed to set sort order")
            }
        }
    }

    /**
     * Reads the whole folder; with paging the pager follows the folder and the sort order instead
     */
    private suspend fun refreshCurrentFolder() {
        val currentFolder = _uiState.value.currentFolderNode ?: return
        if (isPaged.await()) return

        runCatching {
            val children = getFolderLinkChildrenNodesUseCase(
                parentHandle = currentFolder.id.longValue,
                order = _uiState.value.selectedSortOrder,
            )
            val hasMediaItems = containsMediaItemUseCase(children)
            val items = mapItems(children)
            _uiState.update {
                it.copy(
                    contentState = FolderLinkContentState.Loaded,
                    paged = items.asSinglePage(),
                    hasMediaItems = hasMediaItems,
                )
            }
        }.onFailure { error ->
            Timber.e(error)
            _uiState.update { it.copy(contentState = FolderLinkContentState.Unavailable) }
        }
    }

    private suspend fun checkCredentials() {
        val hasCredentials = runCatching {
            hasCredentialsUseCase()
        }.onFailure {
            Timber.e(it)
        }.getOrDefault(false)
        _uiState.update {
            it.copy(hasCredentials = hasCredentials)
        }
    }

    private suspend fun loginToFolder(url: String) {
        _uiState.update { it.copy(contentState = FolderLinkContentState.Loading) }
        runCatching { loginToFolderUseCase(url) }
            .onSuccess { status ->
                when (status) {
                    FolderLoginStatus.SUCCESS -> {
                        // For a link opened without its decryption key, [url] is the full one
                        // rebuilt from the typed key, so it replaces the url in state.
                        _uiState.update {
                            it.copy(
                                url = url,
                                shareUrl = getNewFormatPublicLinkUseCase(url),
                                isFolderLoggedIn = true,
                            )
                        }
                        fetchNodes(parseFolderSubHandle(url))
                    }

                    FolderLoginStatus.API_INCOMPLETE ->
                        _uiState.update {
                            it.copy(
                                contentState = FolderLinkContentState.DecryptionKeyRequired(
                                    url = url
                                )
                            )
                        }

                    FolderLoginStatus.INCORRECT_KEY ->
                        _uiState.update {
                            it.copy(
                                contentState = FolderLinkContentState.DecryptionKeyRequired(
                                    url = url,
                                    isKeyIncorrect = true
                                )
                            )
                        }

                    FolderLoginStatus.ERROR ->
                        _uiState.update { it.copy(contentState = FolderLinkContentState.Unavailable) }
                }

                if (status != FolderLoginStatus.SUCCESS) {
                    removeViewedFolderLinkEntry(url)
                }
            }
            .onFailure { error ->
                Timber.e(error)
                _uiState.update { it.copy(contentState = FolderLinkContentState.Unavailable) }
                removeViewedFolderLinkEntry(url)
            }
    }

    private fun removeViewedFolderLinkEntry(url: String) {
        viewModelScope.launch {
            runCatching { removeViewedLinkByUrlUseCase(url) }
                .onFailure { Timber.e(it, "Failed to remove viewed folder link") }
        }
    }

    private fun onDecryptionKeyEntered(key: String) {
        val currentState = _uiState.value.contentState
        if (currentState !is FolderLinkContentState.DecryptionKeyRequired) return
        val trimmedKey = key.trim()
        val url = currentState.url
        val urlWithKey = when {
            url.contains("#F!") -> {
                // Old folder link format: append key with "!" separator
                if (trimmedKey.startsWith("!")) "$url$trimmedKey" else "$url!$trimmedKey"
            }

            else -> {
                // New folder link format: append key with "#" separator
                if (trimmedKey.startsWith("#")) "$url$trimmedKey" else "$url#$trimmedKey"
            }
        }
        viewModelScope.launch {
            loginToFolder(urlWithKey)
        }
    }

    private fun onDecryptionKeyDialogDismissed() {
        // Exist folder link screen
        _uiState.update {
            it.copy(
                contentState = FolderLinkContentState.Loading,
                navigateBackEvent = triggered
            )
        }
    }

    private fun fetchNodes(folderSubHandle: String?) {
        viewModelScope.launch {
            runCatching {
                val isPaged = isPaged.await()
                val result = fetchFolderNodesUseCase(
                    folderSubHandle = folderSubHandle,
                    order = _uiState.value.selectedSortOrder,
                    loadChildren = !isPaged,
                )
                if (isPaged) {
                    _uiState.update {
                        it.copy(rootNode = result.rootNode, currentFolderNode = result.parentNode)
                    }
                } else {
                    val nodeItems = mapItems(result.childrenNodes)
                    val hasMediaItems = containsMediaItemUseCase(result.childrenNodes)
                    _uiState.update {
                        it.copy(
                            contentState = FolderLinkContentState.Loaded,
                            paged = nodeItems.asSinglePage(),
                            rootNode = result.rootNode,
                            currentFolderNode = result.parentNode,
                            hasMediaItems = hasMediaItems,
                        )
                    }
                }
                _uiState.value.url?.let { url ->
                    result.rootNode?.let { rootNode ->
                        saveViewedFolderLink(url, rootNode)
                    }
                }
                val adsQuery = result.currentNodeId?.let { queryAds(it.longValue) }
                // A screen opened at an entry folder shows that folder, not the link's file
                result.subHandleFileNode?.takeIf { args.entryFolderHandle == null }?.let { file ->
                    // The rewarded ad gate reads shouldShowAdsForLink, so it must be known first
                    adsQuery?.join()
                    _uiState.update { it.copy(openDeepLinkedFileEvent = triggered(file)) }
                }
                // Reached only on the openEntryFolder fallback: after logging in again,
                // continue into the requested child folder
                args.entryFolderHandle?.let { entryFolderHandle ->
                    runCatching {
                        getPublicChildNodeFromIdUseCase(NodeId(entryFolderHandle)) as? TypedFolderNode
                    }.getOrNull()?.let { openFolder(it) }
                }
            }.onFailure { throwable ->
                if (throwable is FetchFolderNodesException.Expired) {
                    _uiState.update { it.copy(contentState = FolderLinkContentState.Expired) }
                } else {
                    _uiState.update { it.copy(contentState = FolderLinkContentState.Unavailable) }
                }
                _uiState.value.url?.let { removeViewedFolderLinkEntry(it) }
            }
        }
    }

    private fun saveViewedFolderLink(link: String, rootNode: TypedFolderNode) {
        viewModelScope.launch {
            runCatching {
                saveViewedLinkUseCase(
                    ViewedLink(
                        nodeHandle = rootNode.id.longValue,
                        name = rootNode.name,
                        linkUrl = link,
                        type = RecentlyViewedLinkType.FolderLink,
                    )
                )
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    /**
     * Query whether ads should be shown for this folder link. A link created by a Pro user is
     * not eligible for ads, so the result gates both the banner and the rewarded ad gate.
     */
    private fun queryAds(handle: Long) =
        viewModelScope.launch {
            runCatching { queryAdsUseCase(handle) }
                .onSuccess { shouldShow ->
                    _uiState.update { it.copy(shouldShowAdsForLink = shouldShow) }
                }
                .onFailure { Timber.e(it) }
        }

    private fun onItemClicked(node: TypedNode) {
        when (node) {
            is TypedFolderNode -> openFolder(node)
            is TypedFileNode -> onFileClicked(node)
            else -> Unit
        }
    }

    private fun onFileClicked(fileNode: TypedFileNode) {
        _uiState.update { it.copy(openedFileNode = fileNode) }
    }

    private fun onOpenedFileNodeHandled() {
        _uiState.update { it.copy(openedFileNode = null) }
    }

    private fun onOpenDeepLinkedFileEventConsumed() {
        _uiState.update { it.copy(openDeepLinkedFileEvent = consumed()) }
    }

    private fun openFolder(folder: TypedFolderNode) {
        browseFolderJob?.cancel()
        browseFolderJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    currentFolderNode = folder,
                    contentState = FolderLinkContentState.Loading,
                )
            }
            refreshCurrentFolder()
        }
    }

    private fun handleBackPress() {
        browseFolderJob?.cancel()
        browseFolderJob = viewModelScope.launch {
            val currentFolderNode = _uiState.value.currentFolderNode
            if (currentFolderNode == null || currentFolderNode.id.longValue == args.entryFolderHandle) {
                // Pressed back before loading link folder, or on the folder this screen was
                // opened with (e.g. from search results) — leave the screen instead of
                // climbing to its parent
                _uiState.update { it.copy(navigateBackEvent = triggered) }
                return@launch
            }
            _uiState.update { it.copy(contentState = FolderLinkContentState.Loading) }

            val newParentNode = runCatching {
                getFolderParentNodeUseCase(currentFolderNode.id)
            }.getOrElse {
                // In the root folder, navigate back
                _uiState.update { it.copy(navigateBackEvent = triggered) }
                return@launch
            }
            _uiState.update { it.copy(currentFolderNode = newParentNode) }

            refreshCurrentFolder()
        }
    }

    private fun parseFolderSubHandle(url: String): String? {
        SUB_LINK_REGEX.find(url)?.let { return it.groupValues[1] }
        val parts = url.split("!")
        return when {
            parts.size > 3 -> parts[3] // Old format: #F!handle!key!subhandle
            parts.size == 2 -> parts[1] // New format: /folder/handle#key!subhandle
            else -> null
        }
    }

    public override fun onCleared() {
        super.onCleared()
        // Stop audio service for non-logged user
        if (!_uiState.value.hasCredentials) {
            applicationScope.launch { stopAudioService() }
        }
    }

    /**
     * Everything that changes the rows of the folder link: one pager runs per key
     */
    private data class PagerKey(
        val folderId: NodeId,
        val sortOrder: SortOrder,
    )

    @AssistedFactory
    interface Factory {
        fun create(args: Args): FolderLinkViewModel
    }

    data class Args(
        val uriString: String?,
        val entryFolderHandle: Long? = null,
    )

    companion object {
        internal const val PAGE_SIZE = 500

        /**
         * A link to a node inside a folder link: /folder/handle#key/file/subhandle or
         * /folder/handle#key/folder/subhandle
         */
        private val SUB_LINK_REGEX = Regex("#[^/]+/(?:file|folder)/([^/?#!]+)")
    }
}

private fun List<NodeViewItem<TypedNode>>.asSinglePage() = PagedNodes(
    items = this,
    loadState = PagedLoadState.Idle,
    hasMore = false,
)
