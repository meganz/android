package mega.privacy.android.feature.photos.presentation.albums.photosselection

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.media.MediaTimelineFilter
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.photos.Album
import mega.privacy.android.domain.entity.photos.AlbumId
import mega.privacy.android.domain.entity.photos.Photo
import mega.privacy.android.domain.qualifier.DefaultDispatcher
import mega.privacy.android.domain.usecase.AddPhotosToAlbum
import mega.privacy.android.domain.usecase.GetAlbumPhotos
import mega.privacy.android.domain.usecase.GetUserAlbum
import mega.privacy.android.domain.usecase.camerauploads.GetCameraUploadFolderHandlesUseCase
import mega.privacy.android.domain.usecase.media.GetMediaPhotosPageUseCase
import mega.privacy.android.domain.usecase.media.MonitorMediaScopeChangesUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.thumbnailpreview.DownloadThumbnailUseCase
import mega.privacy.android.feature.photos.mapper.PhotoUiStateMapper
import mega.privacy.android.feature.photos.mapper.TimelineFilterUiStateMapper
import mega.privacy.android.feature.photos.model.AlbumFlow
import mega.privacy.android.feature.photos.model.FilterMediaSource
import mega.privacy.android.feature.photos.model.PhotoNodeUiState
import mega.privacy.android.feature.photos.model.PhotoUiState
import mega.privacy.android.feature.photos.model.PhotosNodeContentItem
import mega.privacy.android.feature.photos.model.TimelinePhotosSource
import mega.privacy.android.feature.photos.model.TimelinePhotosSource.ALL_PHOTOS
import mega.privacy.android.feature.photos.model.TimelinePhotosSource.CAMERA_UPLOAD
import mega.privacy.android.feature.photos.model.TimelinePhotosSource.CLOUD_DRIVE
import mega.privacy.android.feature.photos.presentation.timeline.TimelineFilterUiState
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import timber.log.Timber
import java.io.File
import kotlin.math.max

@HiltViewModel(assistedFactory = AlbumPhotosSelectionViewModel.Factory::class)
@OptIn(ExperimentalCoroutinesApi::class)
class AlbumPhotosSelectionViewModel @AssistedInject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val getUserAlbum: GetUserAlbum,
    private val getAlbumPhotos: GetAlbumPhotos,
    private val getMediaPhotosPageUseCase: GetMediaPhotosPageUseCase,
    private val getCameraUploadFolderHandlesUseCase: GetCameraUploadFolderHandlesUseCase,
    private val monitorMediaScopeChangesUseCase: MonitorMediaScopeChangesUseCase,
    private val monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase,
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase,
    private val timelineFilterUiStateMapper: TimelineFilterUiStateMapper,
    private val downloadThumbnailUseCase: DownloadThumbnailUseCase,
    private val addPhotosToAlbum: AddPhotosToAlbum,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
    private val photoUiStateMapper: PhotoUiStateMapper,
    private val fileTypeIconMapper: FileTypeIconMapper,
    @Assisted private val albumId: Long?,
    @Assisted private val selectionMode: Int?,
) : ViewModel() {
    private val _state = MutableStateFlow(AlbumPhotosSelectionState())
    val state: StateFlow<AlbumPhotosSelectionState> = _state

    private var cameraUploadFolderHandles: List<NodeId> = emptyList()

    private var isHiddenNodesEnabled: Boolean = false

    private var sensitivity: MediaTimelineFilter.Sensitivity? = null

    private var pageJob: Job? = null

    /**
     * The number of nodes that the loaded pages read from the SDK, so that a reload after a media
     * change reads the same window and keeps the photos that the user already scrolled to.
     */
    private var loadedNodeCount: Int = 0

    /**
     * The offset of the next page, or null when the SDK returned all the nodes of the filter.
     */
    private var nextOffset: Long? = null

    init {
        extractAlbumFlow()
        fetchAlbum()

        viewModelScope.launch {
            updateCameraUploadFolderHandles()
            monitorSensitivity()
            monitorMediaChanges()
        }
    }

    private suspend fun updateCameraUploadFolderHandles() {
        cameraUploadFolderHandles = runCatching { getCameraUploadFolderHandlesUseCase() }
            .getOrElse {
                if (it is CancellationException) throw it
                Timber.e(it, "Failed to get the camera upload folder handles")
                emptyList()
            }
    }

    private fun extractAlbumFlow() = savedStateHandle
        .getStateFlow("album_flow", selectionMode ?: 0)
        .onEach(::updateAlbumFlow)
        .catch { exception -> Timber.e(exception) }
        .launchIn(viewModelScope)

    private fun updateAlbumFlow(type: Int) {
        _state.update {
            it.copy(albumFlow = AlbumFlow.entries[type])
        }
    }

    private fun fetchAlbum() = savedStateHandle
        .getStateFlow("album_id", albumId)
        .filterNotNull()
        .flatMapLatest { id -> getUserAlbum(albumId = AlbumId(id)) }
        .onEach(::updateAlbum)
        .filterNotNull()
        .flatMapLatest { album -> getAlbumPhotos(album.id) }
        .onEach(::updateAlbumPhotos)
        .catch { exception -> Timber.e(exception) }
        .launchIn(viewModelScope)

    private fun updateAlbum(album: Album.UserAlbum?) {
        _state.update {
            it.copy(
                album = album,
                isInvalidAlbum = album == null,
            )
        }
    }

    private suspend fun updateAlbumPhotos(albumPhotos: List<Photo>) {
        val albumPhotoIds = withContext(defaultDispatcher) {
            albumPhotos.map { photo -> photo.id }.toSet()
        }
        _state.update { it.copy(albumPhotoIds = albumPhotoIds) }
    }

    /**
     * The SDK leaves out the hidden photos when the hidden-nodes feature is enabled and
     * "Show hidden items" is off. A change of either value loads the photos again from the start.
     *
     * [MonitorHiddenNodesEnabledUseCase] emits only after the account details are loaded, which can
     * take long or never happen offline. The flow starts with false, so the first page loads at once
     * with all photos, as the full-list version did, and a later true value loads the photos again.
     */
    private fun monitorSensitivity() = combine(
        monitorHiddenNodesEnabledUseCase()
            .onStart { emit(false) }
            .catch { Timber.e(it); emit(false) },
        monitorShowHiddenItemsUseCase().catch { Timber.e(it); emit(false) },
    ) { hiddenNodesEnabled, showHiddenItems ->
        hiddenNodesEnabled to showHiddenItems
    }
        .distinctUntilChanged()
        .onEach { (hiddenNodesEnabled, showHiddenItems) ->
            isHiddenNodesEnabled = hiddenNodesEnabled
            sensitivity = if (hiddenNodesEnabled && !showHiddenItems) {
                MediaTimelineFilter.Sensitivity.HideSensitive
            } else {
                MediaTimelineFilter.Sensitivity.ShowAll
            }
            determineLocation()
            reloadPhotos(nodeCount = PAGE_SIZE, pruneSelection = true)
        }
        .catch { Timber.e(it) }
        .launchIn(viewModelScope)

    /**
     * A media change can add the first Camera Uploads media, or empty the selected location, so the
     * location is decided again before the photos load again. The selection stays, because the
     * reload reads only the loaded photos of one location, and the user can select photos in other
     * locations or outside the loaded photos.
     */
    @OptIn(FlowPreview::class)
    private fun monitorMediaChanges() = monitorMediaScopeChangesUseCase()
        .debounce(MEDIA_CHANGE_DEBOUNCE_MS)
        .onEach {
            updateCameraUploadFolderHandles()
            val locationChanged = determineLocation()
            reloadPhotos(
                nodeCount = if (locationChanged) PAGE_SIZE else max(PAGE_SIZE, loadedNodeCount),
                pruneSelection = false,
            )
        }
        .catch { Timber.e(it) }
        .launchIn(viewModelScope)

    /**
     * Shows the location filter only when both Cloud Drive and Camera Uploads have media. A page of
     * one node per location is enough to know whether that location has media, so the SDK does not
     * read all the media.
     *
     * @return true when the selected location changed
     */
    private suspend fun determineLocation(): Boolean {
        val hasCloudDriveMedia = hasMedia(CLOUD_DRIVE)
        val hasCameraUploadMedia = hasMedia(CAMERA_UPLOAD)

        val currentLocation = _state.value.selectedLocation
        val (candidateLocation, showFilterMenu) = when {
            hasCloudDriveMedia && hasCameraUploadMedia -> ALL_PHOTOS to true
            hasCloudDriveMedia -> CLOUD_DRIVE to false
            hasCameraUploadMedia -> CAMERA_UPLOAD to false
            else -> ALL_PHOTOS to false
        }
        val newLocation = when {
            currentLocation == ALL_PHOTOS && !(hasCloudDriveMedia && hasCameraUploadMedia) -> candidateLocation
            currentLocation == CLOUD_DRIVE && !hasCloudDriveMedia -> candidateLocation
            currentLocation == CAMERA_UPLOAD && !hasCameraUploadMedia -> candidateLocation
            else -> currentLocation
        }

        _state.update {
            it.copy(
                selectedLocation = newLocation,
                isLocationDetermined = candidateLocation != ALL_PHOTOS || showFilterMenu,
                showFilterMenu = showFilterMenu,
            )
        }
        return newLocation != currentLocation
    }

    private suspend fun hasMedia(location: TimelinePhotosSource): Boolean {
        if (location == CAMERA_UPLOAD && cameraUploadFolderHandles.isEmpty()) return false
        return runCatching {
            getMediaPhotosPageUseCase(
                filter = filterFor(location),
                order = SORT_ORDER,
                offset = 0,
                pageSize = 1,
            ).nodeCount > 0
        }.getOrElse {
            if (it is CancellationException) throw it
            Timber.e(it)
            false
        }
    }

    /**
     * Changes the location. The photos of the old location leave the grid at once, so that the
     * user does not select them under the new location.
     */
    fun updateLocation(location: TimelinePhotosSource) {
        pageJob?.cancel()
        loadedNodeCount = 0
        nextOffset = null
        _state.update {
            it.copy(
                selectedLocation = location,
                photos = emptyList(),
                photosNodeContentItems = emptyList(),
                isLoading = true,
            )
        }
        reloadPhotos(nodeCount = PAGE_SIZE, pruneSelection = false)
    }

    /**
     * Reads the first [nodeCount] nodes again and replaces the photos.
     *
     * @param pruneSelection true to unselect the photos that are not in the new photos. Only a
     * change of the hidden-items settings must unselect photos, because the new filter can leave
     * out photos that the user selected.
     */
    private fun reloadPhotos(nodeCount: Int, pruneSelection: Boolean) {
        if (sensitivity == null) return
        pageJob?.cancel()
        pageJob = viewModelScope.launch {
            runCatching {
                loadPages(
                    offset = 0,
                    pageSize = nodeCount,
                    loadedPhotos = emptyList(),
                    pruneSelection = pruneSelection,
                )
            }.onFailure(::logLoadFailure)
        }
    }

    private fun logLoadFailure(throwable: Throwable) {
        if (throwable is CancellationException) throw throwable
        Timber.e(throwable)
    }

    /**
     * Loads the next page. The screen calls it when the user scrolls near the end of the loaded
     * photos. It does nothing while a page is loading or when all the photos are loaded.
     */
    fun loadMorePhotos() {
        val offset = nextOffset ?: return
        if (pageJob?.isActive == true) return

        pageJob = viewModelScope.launch {
            runCatching {
                loadPages(
                    offset = offset,
                    pageSize = PAGE_SIZE,
                    loadedPhotos = _state.value.photos,
                    pruneSelection = false,
                )
            }.onFailure(::logLoadFailure)
        }
    }

    /**
     * Reads [pageSize] nodes from [offset]. If the page contains no photos, it reads the next page of
     * [PAGE_SIZE] nodes at once, and continues until a page contains photos or no nodes remain,
     * because the screen asks for more photos only when the grid gets new items.
     */
    private suspend fun loadPages(
        offset: Long,
        pageSize: Int,
        loadedPhotos: List<Photo>,
        pruneSelection: Boolean,
    ) {
        val filter = filterFor(_state.value.selectedLocation)
        var pageOffset = offset
        var size = pageSize
        var photos = loadedPhotos
        var hasMore: Boolean
        do {
            val page = getMediaPhotosPageUseCase(
                filter = filter,
                order = SORT_ORDER,
                offset = pageOffset,
                pageSize = size,
            )
            pageOffset += page.nodeCount
            hasMore = page.hasMore
            size = PAGE_SIZE
            // A photo can move from one page to the next when media changes between the queries.
            // The grid uses the photo as its item key, so a photo must not appear twice.
            photos = (photos + page.photos).distinctBy { it.id }
        } while (hasMore && page.photos.isEmpty())

        loadedNodeCount = pageOffset.toInt()
        nextOffset = pageOffset.takeIf { hasMore }

        val loadedIds = photos.mapTo(HashSet()) { it.id }
        val items = photos.toUIPhotos()
        _state.update {
            it.copy(
                photos = photos,
                photosNodeContentItems = items,
                selectedPhotoIds = if (pruneSelection) {
                    it.selectedPhotoIds.filterTo(HashSet()) { id -> id in loadedIds }
                } else {
                    it.selectedPhotoIds
                },
                isLoading = false,
            )
        }
    }

    private fun filterFor(location: TimelinePhotosSource): MediaTimelineFilter {
        val mediaSource = when (location) {
            ALL_PHOTOS -> FilterMediaSource.AllPhotos
            CLOUD_DRIVE -> FilterMediaSource.CloudDrive
            CAMERA_UPLOAD -> FilterMediaSource.CameraUpload
        }
        return timelineFilterUiStateMapper(
            filterUiState = TimelineFilterUiState(mediaSource = mediaSource),
            cameraUploadFolderHandles = cameraUploadFolderHandles,
        ).copy(sensitivity = sensitivity ?: MediaTimelineFilter.Sensitivity.ShowAll)
    }

    private suspend fun List<Photo>.toUIPhotos(): List<PhotosNodeContentItem> =
        withContext(defaultDispatcher) {
            flatMapIndexed { index, photo ->
                val comparePeriods = {
                    val currentDate = photo.modificationTime.toLocalDate()
                    val previousDate = get(index - 1).modificationTime.toLocalDate()
                    currentDate.month == previousDate.month
                }
                val showDateSeparator = index == 0 || !comparePeriods()

                listOfNotNull(
                    PhotosNodeContentItem.HeaderItem(
                        time = photo.modificationTime
                    ).takeIf { showDateSeparator },
                    PhotosNodeContentItem.PhotoNodeItem(
                        node = PhotoNodeUiState(
                            photo = photoUiStateMapper(photo),
                            isSensitive = isHiddenNodesEnabled && (photo.isSensitive || photo.isSensitiveInherited),
                            defaultIcon = fileTypeIconMapper(photo.fileTypeInfo.extension),
                        )
                    ),
                )
            }
        }

    suspend fun downloadPhoto(
        photo: Photo,
        callback: (Boolean) -> Unit,
    ) = withContext(defaultDispatcher) {
        val thumbnailFilePath = photo.thumbnailFilePath ?: return@withContext

        if (File(thumbnailFilePath).exists()) callback(true)
        else {
            runCatching { downloadThumbnailUseCase(photo.id) }
                .onSuccess { callback(true) }
                .onFailure { callback(false) }
        }
    }

    fun clearSelection() {
        _state.update { it.copy(selectedPhotoIds = setOf()) }
    }

    fun selectPhoto(photo: PhotoUiState) {
        _state.update {
            if (it.selectedPhotoIds.size < MAX_SELECTION_NUM) {
                it.copy(selectedPhotoIds = it.selectedPhotoIds + photo.id)
            } else {
                it
            }
        }
    }

    fun unselectPhoto(photo: PhotoUiState) {
        _state.update { it.copy(selectedPhotoIds = it.selectedPhotoIds - photo.id) }
    }

    fun addPhotos(album: Album.UserAlbum, selectedPhotoIds: Set<Long>) {
        viewModelScope.launch {
            val photoIds = selectedPhotoIds - _state.value.albumPhotoIds

            if (photoIds.isEmpty()) return@launch

            runCatching {
                addPhotosToAlbum(
                    albumId = album.id,
                    photoIds = photoIds.map { NodeId(it) },
                    isAsync = false,
                )
            }.onSuccess {
                _state.update {
                    it.copy(photosSelectionCompletedEvent = triggered(photoIds.size))
                }
            }
        }
    }

    fun resetPhotosSelectionCompletedEvent() {
        _state.update {
            it.copy(photosSelectionCompletedEvent = consumed())
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(albumId: Long?, selectionMode: Int?): AlbumPhotosSelectionViewModel
    }

    companion object {
        /** Max selection number **/
        const val MAX_SELECTION_NUM = 150

        /**
         * The number of nodes per page. The value is the same as the page size of the system albums
         * in the album content screen.
         */
        internal const val PAGE_SIZE = 500

        private val SORT_ORDER = SortOrder.ORDER_MODIFICATION_DESC

        /**
         * Camera Uploads can report many media changes in a short time. One reload after the last
         * change is enough.
         */
        internal const val MEDIA_CHANGE_DEBOUNCE_MS = 500L
    }
}
