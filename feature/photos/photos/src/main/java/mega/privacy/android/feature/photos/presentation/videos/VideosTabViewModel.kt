package mega.privacy.android.feature.photos.presentation.videos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import jakarta.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.core.nodecomponents.mapper.NodeSourceTypeToViewTypeMapper
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FileNodeContent
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.qualifier.DefaultDispatcher
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.network.IsOfflineModeEnabledUseCase
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedVideoNode
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.node.GetNodeContentUriByHandleUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSortCloudOrderUseCase
import mega.privacy.android.domain.usecase.offline.MonitorOfflineNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.videosection.GetAllVideosUseCase
import mega.privacy.android.domain.usecase.videosection.GetSyncUploadsFolderIdsUseCase
import mega.privacy.android.feature.photos.mapper.VideoUiEntityMapper
import mega.privacy.android.feature.photos.presentation.videos.model.VideoUiEntity
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.navigation.destination.LegacyMediaPlayerNavKey
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class VideosTabViewModel @Inject constructor(
    private val getAllVideosUseCase: GetAllVideosUseCase,
    private val videoUiEntityMapper: VideoUiEntityMapper,
    private val getSyncUploadsFolderIdsUseCase: GetSyncUploadsFolderIdsUseCase,
    private val setCloudSortOrderUseCase: SetCloudSortOrder,
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper,
    private val monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase,
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase,
    private val monitorNodeUpdatesUseCase: MonitorNodeUpdatesUseCase,
    private val monitorOfflineNodeUpdatesUseCase: MonitorOfflineNodeUpdatesUseCase,
    private val monitorSortCloudOrderUseCase: MonitorSortCloudOrderUseCase,
    private val nodeSourceTypeToViewTypeMapper: NodeSourceTypeToViewTypeMapper,
    private val getNodeContentUriByHandleUseCase: GetNodeContentUriByHandleUseCase,
    private val getFileTypeInfoByNameUseCase: GetFileTypeInfoByNameUseCase,
    private val nodeSourceUiPolicyRegistry: NodeSourceUiPolicyRegistry,
    private val isOfflineModeEnabledUseCase: IsOfflineModeEnabledUseCase,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {
    private val queryFlow = MutableStateFlow<String?>(null)
    private val selectedVideoIdsFlow = MutableStateFlow<Set<Long>>(emptySet())
    private val videoCountFlow = MutableStateFlow<Int?>(null)
    private val isLoadRequested = MutableStateFlow(false)

    internal val selectionUiState: StateFlow<VideosTabUiState.Selection> =
        combine(selectedVideoIdsFlow, videoCountFlow) { ids, videoCount ->
            VideosTabUiState.Selection(
                count = ids.size,
                areAllSelected = videoCount != null && ids.isNotEmpty() && ids.size == videoCount
            )
        }.asUiStateFlow(
            viewModelScope,
            VideosTabUiState.Selection(
                count = 0,
                areAllSelected = false
            )
        )

    private val navigateToVideoPlayerFlow =
        MutableStateFlow<StateEventWithContent<NavKey>>(consumed())
    internal val navigateToVideoPlayerEvent: StateFlow<StateEventWithContent<NavKey>>
            by lazy(LazyThreadSafetyMode.NONE) {
                navigateToVideoPlayerFlow
            }

    private val sortOrder: StateFlow<SortOrder> by lazy {
        monitorSortCloudOrderUseCase()
            .mapLatest { it ?: SortOrder.ORDER_DEFAULT_ASC }
            .catch { Timber.e(it) }
            .asUiStateFlow(
                viewModelScope,
                SortOrder.ORDER_DEFAULT_ASC
            )
    }

    private fun combinedTriggerFlow(): Flow<Unit> = merge(
        monitorNodeUpdatesUseCase().filter {
            it.changes.keys.any { node ->
                node is FileNode && node.type is VideoFileTypeInfo
            }
        }.mapLatest { }
            .catch { Timber.e(it) },
        monitorOfflineNodeUpdatesUseCase()
            .map { offlineNodes ->
                offlineNodes
                    .filter { getFileTypeInfoByNameUseCase(it.name) is VideoFileTypeInfo }
                    .toSet()
            }
            .distinctUntilChanged()
            .drop(1)
            .debounce(REFRESH_DEBOUNCE_MS.milliseconds)
            .mapLatest { }
            .catch { Timber.e(it) },
        monitorSortCloudOrderUseCase()
            .filterNotNull()
            .distinctUntilChanged()
            .drop(1)
            .mapLatest { }
            .catch { Timber.d(it) }
    ).onStart { emit(Unit) }

    /**
     * Allows the video load to start. The Media pager also composes the tab next to the selected
     * tab, so the load must wait until the Videos tab is selected. On a large account, the load
     * searches every video and holds the SDK lock, which delays the loads of the other tabs.
     */
    internal fun initialize() {
        isLoadRequested.value = true
    }

    private fun getVideoListFlow(): Flow<Pair<List<TypedVideoNode>, String?>> = flow {
        isLoadRequested.first { it }
        emitAll(
            combinedTriggerFlow().flatMapLatest {
                queryFlow.mapLatest { query ->
                    getAllVideosUseCase(
                        searchQuery = query.orEmpty(),
                        tag = query?.removePrefix("#"),
                        description = query
                    ) to query
                }
            }
        )
    }

    private fun getShowHiddenItemsFlow(): Flow<Boolean> = combine(
        monitorHiddenNodesEnabledUseCase().catch { Timber.e(it) },
        monitorShowHiddenItemsUseCase().catch { Timber.e(it) },
    ) { isHiddenNodesEnabled, isShowHiddenItems ->
        isShowHiddenItems || !isHiddenNodesEnabled
    }

    /**
     * Returns the videos mapped to [VideoUiEntity]. The flow does not depend on
     * [selectedVideoIdsFlow] or on [sortOrder], so that a selection change, or the first value of
     * [sortOrder], does not map every video again. [getAllVideosUseCase] returns the list already
     * sorted, and a sort order change loads the list again through [combinedTriggerFlow].
     */
    private fun getVideoEntitiesFlow(): Flow<VideoEntities> = combine(
        getVideoListFlow(),
        getShowHiddenItemsFlow(),
        flow { emit(getSyncUploadsFolderIdsUseCase()) },
    ) { (videoList, query), showHiddenItems, syncUploadsFolderIds ->
        val videoNodes = videoList.filterNonSensitiveItems(showHiddenItems)
        VideoEntities(
            videoNodes = videoNodes,
            uiEntities = videoNodes.map { videoUiEntityMapper(it, syncUploadsFolderIds) },
            query = query,
            showHiddenItems = showHiddenItems,
        )
    }

    internal val uiState: StateFlow<VideosTabUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            getVideoEntitiesFlow(),
            sortOrder,
            selectedVideoIdsFlow,
        ) { videoEntities, sortOrder, selectedIds ->
            VideosTabUiState.Data(
                allVideoEntities = videoEntities.uiEntities,
                query = videoEntities.query,
                selectedSortConfiguration = nodeSortConfigurationUiMapper(sortOrder),
                sortOptions = nodeSourceUiPolicyRegistry[NodeSourceType.VIDEOS].sortOptions,
                showHiddenItems = videoEntities.showHiddenItems,
                selectedVideoIds = selectedIds,
                selectedTypedNodes = if (selectedIds.isEmpty()) {
                    emptyList()
                } else {
                    videoEntities.videoNodes.filter { it.id.longValue in selectedIds }
                },
            )
        }.flowOn(defaultDispatcher).onStart {
            // The list never arrives without a connection, which would leave the screen on
            // the skeleton. The guard keeps a loaded list, because asUiStateFlow restarts this
            // flow when the user returns to the screen.
            if (!hasLoadedVideos && isOfflineMode()) emit(emptyVideosState())
        }.onEach {
            if (it is VideosTabUiState.Data) hasLoadedVideos = true
        }.asUiStateFlow(
            viewModelScope,
            VideosTabUiState.Loading
        )
    }

    private var hasLoadedVideos = false

    private fun emptyVideosState() = VideosTabUiState.Data(
        allVideoEntities = emptyList(),
        // The sort order and the query are local, so they survive the loss of the connection.
        query = queryFlow.value,
        selectedSortConfiguration = nodeSortConfigurationUiMapper(sortOrder.value),
        sortOptions = nodeSourceUiPolicyRegistry[NodeSourceType.VIDEOS].sortOptions,
    )


    private fun List<TypedVideoNode>.filterNonSensitiveItems(showHiddenItems: Boolean) =
        if (showHiddenItems) {
            this
        } else {
            filterNot { it.isMarkedSensitive || it.isSensitiveInherited }
        }

    internal fun getCurrentSearchQuery() = queryFlow.value.orEmpty()

    internal fun searchQuery(queryString: String?) {
        if (queryFlow.value != queryString) {
            queryFlow.update { queryString }
        }
    }

    internal fun setCloudSortOrder(sortConfiguration: NodeSortConfiguration) {
        viewModelScope.launch {
            runCatching {
                val order = nodeSortConfigurationUiMapper(sortConfiguration)
                setCloudSortOrderUseCase(order)
            }.onFailure {
                Timber.e(it, "Failed to set cloud sort order")
            }
        }
    }

    internal fun onItemClicked(item: VideoUiEntity) {
        if (selectedVideoIdsFlow.value.isNotEmpty()) {
            toggleItemSelection(item)
        } else {
            navigateToVideoPlayer(item)
        }
    }

    private fun navigateToVideoPlayer(item: VideoUiEntity) {
        viewModelScope.launch {
            val uri = runCatching {
                getNodeContentUriByHandleUseCase(item.id.longValue)
            }.onFailure { Timber.e(it) }.getOrNull() ?: return@launch

            val content = FileNodeContent.AudioOrVideo(uri = uri)

            val isSearchMode = !queryFlow.value.isNullOrEmpty()

            val navKey = LegacyMediaPlayerNavKey(
                nodeHandle = item.id.longValue,
                nodeContentUri = content.uri,
                nodeSourceType = nodeSourceTypeToViewTypeMapper(
                    if (isSearchMode) {
                        NodeSourceType.SEARCH
                    } else {
                        NodeSourceType.VIDEOS
                    }
                ),
                sortOrder = sortOrder.value,
                isFolderLink = false,
                fileName = item.name,
                parentHandle = item.parentId.longValue,
                fileHandle = item.id.longValue,
                fileTypeInfo = item.fileTypeInfo,
                searchedItems = if (isSearchMode) {
                    (uiState.value as? VideosTabUiState.Data)?.allVideoEntities?.map { it.id.longValue }
                } else {
                    null
                },
                nodeHandles = null,
            )

            navigateToVideoPlayerFlow.update { triggered(navKey) }

        }
    }

    internal fun resetNavigateToVideoPlayer() {
        navigateToVideoPlayerFlow.update { consumed() }
    }

    internal fun onItemLongClicked(item: VideoUiEntity) {
        toggleItemSelection(item = item)
    }

    private fun toggleItemSelection(item: VideoUiEntity) {
        syncVideoCount()
        selectedVideoIdsFlow.update { ids ->
            if (item.id.longValue in ids) ids - item.id.longValue else ids + item.id.longValue
        }
    }

    internal fun selectAllVideos() {
        val state = uiState.value as? VideosTabUiState.Data ?: return
        val allIds = state.allVideoEntities.mapTo(HashSet(state.allVideoEntities.size)) {
            it.id.longValue
        }
        videoCountFlow.value = state.allVideoEntities.size
        selectedVideoIdsFlow.update { allIds }
    }

    internal fun clearSelection() {
        selectedVideoIdsFlow.update { emptySet() }
    }

    /**
     * Keeps the total that [selectionUiState] compares the selection against up to date.
     *
     * The total is a value of its own so that a selection change emits once: were it folded into
     * the selection, the two writes would let [selectionUiState] observe the state between them.
     *
     * Selection mode can only be entered from a loaded list, so reading [uiState] here cannot start
     * the video load; it is read inside this function alone to keep [selectionUiState] independent
     * of [uiState]. The previous total is kept when the read finds no loaded list, which happens
     * once nothing collects [uiState] any more.
     */
    private fun syncVideoCount() {
        videoCountFlow.update { current ->
            (uiState.value as? VideosTabUiState.Data)?.allVideoEntities?.size ?: current
        }
    }

    private data class VideoEntities(
        val videoNodes: List<TypedVideoNode>,
        val uiEntities: List<VideoUiEntity>,
        val query: String?,
        val showHiddenItems: Boolean,
    )

    private companion object {
        private const val REFRESH_DEBOUNCE_MS = 300L
    }

    private suspend fun isOfflineMode(): Boolean = runCatching { isOfflineModeEnabledUseCase() }
        .logAndSwallowExceptions()
        .getOrDefault(false)

}