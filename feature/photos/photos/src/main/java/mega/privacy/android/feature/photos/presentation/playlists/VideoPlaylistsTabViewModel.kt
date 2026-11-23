package mega.privacy.android.feature.photos.presentation.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.videosection.UserVideoPlaylist
import mega.privacy.android.domain.entity.videosection.VideoPlaylist
import mega.privacy.android.domain.exception.account.PlaylistNameValidationException
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSortCloudOrderUseCase
import mega.privacy.android.domain.usecase.photos.GetNextDefaultAlbumNameUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.videosection.CreateVideoPlaylistUseCase
import mega.privacy.android.domain.usecase.videosection.GetVideoPlaylistsUseCase
import mega.privacy.android.domain.usecase.videosection.MonitorVideoPlaylistSetsUpdateUseCase
import mega.privacy.android.domain.usecase.videosection.RemoveVideoPlaylistsUseCase
import mega.privacy.android.domain.usecase.videosection.UpdateVideoPlaylistTitleUseCase
import mega.privacy.android.feature.photos.mapper.VideoPlaylistTitleValidationErrorMessageMapper
import mega.privacy.android.feature.photos.mapper.VideoPlaylistUiEntityMapper
import mega.privacy.android.feature.photos.presentation.playlists.model.VideoPlaylistUiEntity
import mega.privacy.android.feature_flags.AppFeatures
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.mobile.analytics.event.MediaScreenVideoPlaylistDeletedEvent
import mega.privacy.mobile.analytics.event.MediaScreenVideoPlaylistRenamedEvent
import mega.privacy.mobile.analytics.event.MediaScreenVideoPlaylistsBulkDeletedEvent
import mega.privacy.mobile.analytics.event.PlaylistCreatedSuccessfullyEvent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.network.IsOfflineModeEnabledUseCase
import timber.log.Timber
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class VideoPlaylistsTabViewModel @Inject constructor(
    private val getVideoPlaylistsUseCase: GetVideoPlaylistsUseCase,
    private val videoPlaylistUiEntityMapper: VideoPlaylistUiEntityMapper,
    private val setCloudSortOrderUseCase: SetCloudSortOrder,
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper,
    private val removeVideoPlaylistsUseCase: RemoveVideoPlaylistsUseCase,
    private val monitorNodeUpdatesUseCase: MonitorNodeUpdatesUseCase,
    private val monitorSortCloudOrderUseCase: MonitorSortCloudOrderUseCase,
    private val monitorVideoPlaylistSetsUpdateUseCase: MonitorVideoPlaylistSetsUpdateUseCase,
    private val videoPlaylistTitleValidationErrorMessageMapper: VideoPlaylistTitleValidationErrorMessageMapper,
    private val updateVideoPlaylistTitleUseCase: UpdateVideoPlaylistTitleUseCase,
    private val createVideoPlaylistUseCase: CreateVideoPlaylistUseCase,
    private val getNextDefaultAlbumNameUseCase: GetNextDefaultAlbumNameUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val nodeSourceUiPolicyRegistry: NodeSourceUiPolicyRegistry,
    private val isOfflineModeEnabledUseCase: IsOfflineModeEnabledUseCase,
    private val monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase,
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase,
) : ViewModel() {
    private val selectedVideoPlaylistsFlow =
        MutableStateFlow<Set<VideoPlaylistUiEntity>>(emptySet())
    private val queryFlow = MutableStateFlow<String?>(null)
    private val optimisticallyRemovedIds = MutableStateFlow<Set<NodeId>>(emptySet())
    private val playlistCountFlow = MutableStateFlow<Int?>(null)

    /**
     * The selection slice of [uiState], for the Media screen's top bar and selection mode.
     *
     * Derived only from [selectedVideoPlaylistsFlow] and [queryFlow], so observing it never starts
     * the playlist load. Collecting [uiState] instead would run a full-account video search on every
     * Media screen open, whichever tab is showing.
     */
    internal val selectionUiState: StateFlow<VideoPlaylistsTabUiState.Selection> =
        combine(
            selectedVideoPlaylistsFlow,
            queryFlow,
            playlistCountFlow,
        ) { selectedPlaylists, query, playlistCount ->
            VideoPlaylistsTabUiState.Selection(
                count = selectedPlaylists.size,
                areAllSelected = playlistCount != null
                        && selectedPlaylists.isNotEmpty()
                        && selectedPlaylists.size == playlistCount,
                query = query,
            )
        }.asUiStateFlow(viewModelScope, VideoPlaylistsTabUiState.Selection())

    internal val videoPlaylistEditState: StateFlow<VideoPlaylistEditState>
        field: MutableStateFlow<VideoPlaylistEditState> = MutableStateFlow(VideoPlaylistEditState())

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
        monitorVideoPlaylistSetsUpdateUseCase()
            .filter { updatedSets -> updatedSets.isNotEmpty() }
            .debounce(REFRESH_DEBOUNCE_MS.milliseconds)
            .mapLatest { }
            .catch { Timber.e(it) },
        monitorSortCloudOrderUseCase()
            .filterNotNull()
            .distinctUntilChanged()
            .drop(1)
            .mapLatest { }
            .catch { Timber.e(it) }
    ).onStart { emit(Unit) }

    private fun getVideoPlaylistsFlow(): Flow<Pair<List<VideoPlaylist>, String?>> =
        combinedTriggerFlow().flatMapLatest {
            queryFlow.mapLatest { query ->
                getVideoPlaylistsUseCase() to query
            }
        }

    internal val uiState: StateFlow<VideoPlaylistsTabUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            getVideoPlaylistsFlow(),
            sortOrder,
            selectedVideoPlaylistsFlow,
            optimisticallyRemovedIds,
            combine(
                monitorHiddenNodesEnabledUseCase().catch { Timber.e(it) },
                monitorShowHiddenItemsUseCase().catch { Timber.e(it) },
            ) { isHiddenNodesEnabled, isShowHiddenItems ->
                isHiddenNodesEnabled to isShowHiddenItems
            },
        ) { (videoPlaylists, query), sortOrder, selectedItems, removedIds, (isHiddenNodesEnabled, isShowHiddenItems) ->
            val showHiddenItems = isShowHiddenItems || !isHiddenNodesEnabled
            if (removedIds.isNotEmpty()) {
                val backendIds = videoPlaylists.filterIsInstance<UserVideoPlaylist>()
                    .mapTo(mutableSetOf()) { it.id }
                val pendingIds = removedIds.intersect(backendIds)
                if (pendingIds != removedIds) {
                    optimisticallyRemovedIds.value = pendingIds
                }
            }
            val videoPlaylistEntities = videoPlaylists
                .filter { it !is UserVideoPlaylist || it.id !in removedIds }
                .map { videoPlaylistUiEntityMapper(it, showHiddenItems) }
                .map { it.copy(isSelected = it.id in selectedItems.map { item -> item.id }) }
            val convertedSortOrder = sortOrder.convertPlaylistSortOrder()
            val sortOrderPair = nodeSortConfigurationUiMapper(convertedSortOrder)

            VideoPlaylistsTabUiState.Data(
                videoPlaylistEntities = videoPlaylistEntities,
                selectedSortConfiguration = sortOrderPair,
                sortOptions = nodeSourceUiPolicyRegistry[NodeSourceType.VIDEO_PLAYLISTS].sortOptions,
                selectedPlaylists = selectedItems,
                query = query,
                isHiddenNodesEnabled = isHiddenNodesEnabled,
            )
        }.catch {
            Timber.e(it)
        }.onStart {
            // The list never arrives without a connection, which would leave the screen on
            // the skeleton. The guard keeps a loaded list, because asUiStateFlow restarts this
            // flow when the user returns to the screen.
            if (!hasLoadedPlaylists && isOfflineMode()) emit(emptyPlaylistsState())
        }.onEach {
            if (it is VideoPlaylistsTabUiState.Data) hasLoadedPlaylists = true
        }.asUiStateFlow(
            viewModelScope,
            VideoPlaylistsTabUiState.Loading
        )
    }

    private var hasLoadedPlaylists = false

    private fun emptyPlaylistsState() = VideoPlaylistsTabUiState.Data(
        videoPlaylistEntities = emptyList(),
        // The query is local, so it survives the loss of the connection.
        query = queryFlow.value,
        sortOptions = nodeSourceUiPolicyRegistry[NodeSourceType.VIDEO_PLAYLISTS].sortOptions,
    )


    private fun SortOrder.convertPlaylistSortOrder() =
        when (this) {
            SortOrder.ORDER_DEFAULT_DESC -> SortOrder.ORDER_DEFAULT_DESC
            SortOrder.ORDER_CREATION_ASC -> SortOrder.ORDER_CREATION_ASC
            SortOrder.ORDER_CREATION_DESC -> SortOrder.ORDER_CREATION_DESC
            SortOrder.ORDER_MODIFICATION_ASC -> SortOrder.ORDER_MODIFICATION_ASC
            SortOrder.ORDER_MODIFICATION_DESC -> SortOrder.ORDER_MODIFICATION_DESC
            else -> SortOrder.ORDER_DEFAULT_ASC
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

    internal fun onItemClicked(item: VideoPlaylistUiEntity) {
        if (selectedVideoPlaylistsFlow.value.isNotEmpty() && !item.isSystemVideoPlayer) {
            toggleItemSelection(item)
        }
    }

    internal fun onItemLongClicked(item: VideoPlaylistUiEntity) {
        if (!item.isSystemVideoPlayer) {
            toggleItemSelection(item = item)
        }
    }

    private fun toggleItemSelection(item: VideoPlaylistUiEntity) {
        syncPlaylistCount()
        selectedVideoPlaylistsFlow.update { playlists ->
            val existingItem = playlists.firstOrNull { it.id == item.id }
            if (existingItem == null) playlists + item else playlists - existingItem
        }
    }

    internal fun selectAllVideos() {
        val state = uiState.value as? VideoPlaylistsTabUiState.Data ?: return
        val selectablePlaylists = state.videoPlaylistEntities.filterNot { it.isSystemVideoPlayer }
        playlistCountFlow.value = selectablePlaylists.size
        selectedVideoPlaylistsFlow.update { selectablePlaylists.toSet() }
    }

    internal fun clearSelection() {
        selectedVideoPlaylistsFlow.update { emptySet() }
    }

    /**
     * Keeps the total that [selectionUiState] compares the selection against up to date.
     *
     * The total is a value of its own so that a selection change emits once: were it folded into
     * the selection, the two writes would let [selectionUiState] observe the state between them.
     *
     * The system playlist is left out of the total because it has no checkbox and taps skip it,
     * so it can never be part of a selection the user can see.
     *
     * Selection mode can only be entered from a loaded list, so reading [uiState] here cannot start
     * the playlist load; it is read inside this function alone to keep [selectionUiState]
     * independent of [uiState]. The previous total is kept when the read finds no loaded list,
     * which happens once nothing collects [uiState] any more.
     */
    private fun syncPlaylistCount() {
        playlistCountFlow.update { current ->
            (uiState.value as? VideoPlaylistsTabUiState.Data)
                ?.videoPlaylistEntities?.count { !it.isSystemVideoPlayer } ?: current
        }
    }

    internal fun removeVideoPlaylists(deletedItems: Set<VideoPlaylistUiEntity>) =
        viewModelScope.launch {
            runCatching {
                val ids = deletedItems.map { it.id }
                removeVideoPlaylistsUseCase(ids)
            }.onSuccess { deletedPlaylistIDs ->
                if (deletedPlaylistIDs.isNotEmpty()) {
                    Analytics.tracker.trackEvent(
                        if (deletedItems.size == 1) MediaScreenVideoPlaylistDeletedEvent
                        else MediaScreenVideoPlaylistsBulkDeletedEvent
                    )
                }
                optimisticallyRemovedIds.update { current ->
                    current + deletedPlaylistIDs.map { NodeId(it) }.toSet()
                }
                val deletedTitlesById = deletedItems.associate {
                    it.id.longValue to it.title
                }
                val deletedPlaylistTitles = deletedPlaylistIDs.mapNotNull { id ->
                    deletedTitlesById[id]
                }
                Timber.d("removeVideoPlaylists deletedPlaylistTitles: $deletedPlaylistTitles")
                videoPlaylistEditState.update {
                    it.copy(
                        playlistsRemovedEvent = triggered(deletedPlaylistTitles)
                    )
                }
                clearSelection()
            }.onFailure { exception ->
                Timber.e(exception)
            }
        }

    internal fun resetPlaylistsRemovedEvent() {
        videoPlaylistEditState.update {
            it.copy(
                playlistsRemovedEvent = consumed()
            )
        }
    }

    internal fun searchQuery(queryString: String?) {
        if (queryFlow.value != queryString) {
            queryFlow.update { queryString }
        }
    }

    internal fun updateVideoPlaylistTitle(playlistID: NodeId, newTitle: String) {
        viewModelScope.launch {
            val title = newTitle.trim()
            runCatching {
                updateVideoPlaylistTitleUseCase(playlistID, title)
            }.onSuccess { title ->
                Analytics.tracker.trackEvent(MediaScreenVideoPlaylistRenamedEvent)
                Timber.d("Updated video playlist title: $title")
                videoPlaylistEditState.update { it.copy(updateTitleSuccessEvent = triggered) }
            }.onFailure { exception ->
                Timber.e(exception)
                if (exception is PlaylistNameValidationException) {
                    val errorMessage = videoPlaylistTitleValidationErrorMessageMapper(exception)
                    videoPlaylistEditState.update {
                        it.copy(
                            editVideoPlaylistErrorMessage = errorMessage
                        )
                    }
                }
            }
        }
    }

    internal fun resetUpdateTitleSuccessEvent() {
        videoPlaylistEditState.update {
            it.copy(
                updateTitleSuccessEvent = consumed
            )
        }
    }

    internal fun resetEditVideoPlaylistErrorMessage() {
        videoPlaylistEditState.update {
            it.copy(
                editVideoPlaylistErrorMessage = null
            )
        }
    }

    internal fun showUpdateVideoPlaylistDialog() {
        videoPlaylistEditState.update {
            it.copy(
                showUpdateVideoPlaylist = true
            )
        }
    }

    internal fun resetShowUpdateVideoPlaylist() {
        videoPlaylistEditState.update {
            it.copy(
                showUpdateVideoPlaylist = false
            )
        }
    }

    internal fun showCreateVideoPlaylistDialog() {
        videoPlaylistEditState.update {
            it.copy(showCreateVideoPlaylist = true)
        }
    }

    internal fun getPresetNewVideoPlaylistTitle(placeholderTitle: String): String {
        val playlistTitles =
            (uiState.value as? VideoPlaylistsTabUiState.Data)?.videoPlaylistEntities?.map {
                it.title
            } ?: emptyList()
        return runCatching {
            getNextDefaultAlbumNameUseCase(
                defaultName = placeholderTitle,
                currentNames = playlistTitles
            )
        }.getOrNull() ?: ""
    }

    internal fun resetShowCreateVideoPlaylist() {
        videoPlaylistEditState.update {
            it.copy(
                showCreateVideoPlaylist = false
            )
        }
    }

    internal fun createNewPlaylist(title: String) {
        viewModelScope.launch {
            runCatching {
                createVideoPlaylistUseCase(title.trim())
            }.onSuccess { videoPlaylist ->
                Analytics.tracker.trackEvent(PlaylistCreatedSuccessfullyEvent)
                (videoPlaylist as? UserVideoPlaylist)?.let { playlist ->
                    val isCloudExplorerAvailable = runCatching {
                        getFeatureFlagValueUseCase(AppFeatures.CloudExplorer)
                    }.onFailure { Timber.e(it) }.getOrDefault(false)
                    videoPlaylistEditState.update {
                        it.copy(
                            createVideoPlaylistSuccessEvent = triggered(playlist),
                            isCloudExplorerAvailable = isCloudExplorerAvailable,
                        )
                    }
                    Timber.d("Current video playlist: ${playlist.title}")
                }
            }.onFailure { exception ->
                Timber.e(exception)
                if (exception is PlaylistNameValidationException) {
                    val errorMessage = videoPlaylistTitleValidationErrorMessageMapper(exception)
                    videoPlaylistEditState.update {
                        it.copy(
                            editVideoPlaylistErrorMessage = errorMessage
                        )
                    }
                }
            }
        }
    }

    internal fun resetCreateVideoPlaylistSuccessEvent() {
        videoPlaylistEditState.update {
            it.copy(
                createVideoPlaylistSuccessEvent = consumed()
            )
        }
    }

    private companion object {
        private const val REFRESH_DEBOUNCE_MS = 300L
    }

    private suspend fun isOfflineMode(): Boolean = runCatching { isOfflineModeEnabledUseCase() }
        .logAndSwallowExceptions()
        .getOrDefault(false)

}