package mega.privacy.android.feature.photos.presentation.search

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.Lazy
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.account.AccountDetail
import mega.privacy.android.domain.entity.account.business.BusinessAccountStatus
import mega.privacy.android.domain.entity.photos.Photo
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.qualifier.DefaultDispatcher
import mega.privacy.android.domain.usecase.GetBusinessStatusUseCase
import mega.privacy.android.domain.usecase.RetrievePhotosRecentQueriesUseCase
import mega.privacy.android.domain.usecase.SavePhotosRecentQueriesUseCase
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.media.MonitorMediaScopeChangesUseCase
import mega.privacy.android.domain.usecase.media.SearchMediaPhotosPageUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.feature.photos.mapper.AlbumUiStateMapper
import mega.privacy.android.feature.photos.presentation.albums.model.AlbumUiState
import mega.privacy.android.feature.photos.provider.AlbumsDataProvider
import timber.log.Timber
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.milliseconds

@HiltViewModel
class PhotosSearchViewModel @Inject constructor(
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
    private val retrievePhotosRecentQueriesUseCase: RetrievePhotosRecentQueriesUseCase,
    private val savePhotosRecentQueriesUseCase: SavePhotosRecentQueriesUseCase,
    private val monitorAccountDetailUseCase: MonitorAccountDetailUseCase,
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase,
    private val getBusinessStatusUseCase: GetBusinessStatusUseCase,
    private val albumsProvider: Lazy<Set<@JvmSuppressWildcards AlbumsDataProvider>>,
    private val albumUiStateMapper: AlbumUiStateMapper,
    private val searchMediaPhotosPageUseCase: SearchMediaPhotosPageUseCase,
    private val monitorMediaScopeChangesUseCase: MonitorMediaScopeChangesUseCase,
    @ApplicationContext private val context: Context,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : ViewModel() {
    private val _state: MutableStateFlow<PhotosSearchState> = MutableStateFlow(PhotosSearchState())

    private val saveQueriesMutex = Mutex()

    val state: StateFlow<PhotosSearchState> = _state
        .map { it.copy(contentState = computeContentState(it)) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, PhotosSearchState())

    private var showHiddenItems: Boolean = false

    private var photosJob: Job? = null

    private var photosQuery: String = ""

    private var isSensitiveExcluded: Boolean = false

    private var loadedNodeCount: Long = 0L

    private var nextOffset: Long? = null

    private var isLoadMorePending: Boolean = false

    init {
        monitorAccountDetail()
        monitorShowHiddenItems()
        initialize()
    }

    private fun monitorAccountDetail() {
        monitorAccountDetailUseCase()
            .onEach(::handleAccountDetails)
            .launchIn(viewModelScope)
    }

    private fun monitorShowHiddenItems() {
        monitorShowHiddenItemsUseCase()
            .onEach(::handleHiddenItemsVisibility)
            .launchIn(viewModelScope)
    }

    private fun initialize() {
        monitorAlbums()
        monitorMediaChanges()
        retrieveQueries()
    }

    private fun monitorAlbums() {
        monitorAlbumsFlow()
            .map { it.map(albumUiStateMapper::invoke) }
            .onEach(::updateAlbumUi)
            .launchIn(viewModelScope)
    }

    private fun monitorAlbumsFlow() = combine(
        flows = albumsProvider.get()
            .sortedBy { it.order }
            .map { it.monitorAlbums() },
        transform = { albums -> albums.toList().flatten() }
    )

    private fun updateAlbumUi(albums: List<AlbumUiState>) {
        _state.update {
            it.copy(albumSource = albums)
        }
        searchAlbums(query = _state.value.query)
    }

    @OptIn(FlowPreview::class)
    private fun monitorMediaChanges() {
        monitorMediaScopeChangesUseCase()
            .debounce(MEDIA_CHANGE_DEBOUNCE)
            .onEach {
                if (photosQuery.isNotBlank()) {
                    // The photos are read again up to `loadedNodeCount` nodes, so that the user
                    // does not lose the scroll position in the results.
                    searchPhotos(
                        query = photosQuery,
                        minNodeCount = maxOf(PAGE_SIZE.toLong(), loadedNodeCount),
                    )
                }
            }
            .catch { Timber.e(it) }
            .launchIn(viewModelScope)
    }

    fun updateQuery(query: String) {
        _state.update {
            it.copy(query = query)
        }
    }

    fun search(query: String) {
        _state.update {
            it.copy(
                query = query,
                photos = it.photos.takeIf { query.isNotBlank() }.orEmpty(),
                isSearchingPhotos = true,
                albums = it.albums.takeIf { query.isNotBlank() }.orEmpty(),
                isSearchingAlbums = true,
            )
        }

        searchAlbums(query)
        searchPhotos(query)
    }

    private fun searchAlbums(query: String) {
        viewModelScope.launch(defaultDispatcher) {
            val albums = if (query.isBlank()) {
                listOf()
            } else {
                _state.value.albumSource.filter {
                    it.title.get(context).contains(query, ignoreCase = true)
                }
            }

            _state.update {
                it.copy(
                    albums = albums,
                    isSearchingAlbums = false,
                )
            }
        }
    }

    // The paging jobs run on the main dispatcher, so that the paging fields are only changed
    // on one thread and a cancelled job cannot write its result after a newer search started.
    private fun searchPhotos(query: String, minNodeCount: Long = PAGE_SIZE.toLong()) {
        photosJob?.cancel()
        if (query != photosQuery) {
            loadedNodeCount = 0L
            isLoadMorePending = false
        }
        photosQuery = query
        nextOffset = null
        photosJob = viewModelScope.launch {
            if (query.isBlank()) {
                _state.update { it.copy(photos = emptyList(), isSearchingPhotos = false) }
                return@launch
            }
            isSensitiveExcluded = shouldExcludeSensitive()
            loadPages(startOffset = 0L, minNodeCount = minNodeCount, append = false)
        }
    }

    /**
     * Loads the next page of the photos that match the current query.
     */
    fun loadMorePhotos() {
        if (photosJob?.isActive == true) {
            // The load-more request is kept in `isLoadMorePending`, because the list does not
            // call `onLoadMorePhotos` again when the running load ends with the same item count.
            isLoadMorePending = true
            return
        }
        val offset = nextOffset ?: return
        photosJob = viewModelScope.launch {
            loadPages(startOffset = offset, minNodeCount = PAGE_SIZE.toLong(), append = true)
        }
    }

    private suspend fun loadPages(startOffset: Long, minNodeCount: Long, append: Boolean) {
        try {
            val photos = mutableListOf<Photo>()
            var offset = startOffset
            var hasMore: Boolean
            // A page can have no photos when all its nodes are in the Rubbish Bin or are SVG
            // images, so the next page is read until a photo is found or no node is left.
            do {
                val page = searchMediaPhotosPageUseCase(
                    query = photosQuery,
                    excludeSensitive = isSensitiveExcluded,
                    order = SORT_ORDER,
                    offset = offset,
                    pageSize = PAGE_SIZE,
                )
                photos += page.photos
                offset += page.nodeCount
                hasMore = page.hasMore
            } while (hasMore && (photos.isEmpty() || offset - startOffset < minNodeCount))

            loadedNodeCount = offset
            nextOffset = offset.takeIf { hasMore }
            // A node change between two page reads moves the offsets, so the same photo can be
            // in two pages. The list keys are the photo IDs and must be unique.
            _state.update {
                val merged = if (append) it.photos + photos else photos
                it.copy(
                    photos = merged.distinctBy { photo -> photo.id },
                    isSearchingPhotos = false,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to search the photos")
            isLoadMorePending = false
            _state.update {
                it.copy(
                    photos = if (append) it.photos else emptyList(),
                    isSearchingPhotos = false,
                )
            }
            return
        }
        val pendingOffset = nextOffset
        if (isLoadMorePending && pendingOffset != null) {
            isLoadMorePending = false
            loadPages(startOffset = pendingOffset, minNodeCount = PAGE_SIZE.toLong(), append = true)
        }
    }

    private suspend fun shouldExcludeSensitive(): Boolean {
        val isBusinessAccountExpired = getBusinessStatusUseCase() == BusinessAccountStatus.Expired
        val isPaid = _state.value.accountType?.isPaid
        return !(showHiddenItems || isPaid == false || isBusinessAccountExpired)
    }

    fun updateRecentQueries(query: String) {
        if (query.isBlank()) return

        _state.update {
            it.copy(recentQueries = (listOf(query) + it.recentQueries).toSet().take(6))
        }
        // The save reads the newest list under the lock, so that a slower earlier save
        // cannot overwrite a newer list. It runs in applicationScope, so that it completes
        // when the user leaves the search screen.
        applicationScope.launch(defaultDispatcher) {
            saveQueriesMutex.withLock { saveQueries(_state.value.recentQueries) }
        }
    }

    private fun handleHiddenItemsVisibility(isVisible: Boolean) {
        showHiddenItems = isVisible
        search(query = _state.value.query)
    }

    private suspend fun handleAccountDetails(accountDetail: AccountDetail) {
        val isBusinessAccountExpired = getBusinessStatusUseCase() == BusinessAccountStatus.Expired

        _state.update {
            it.copy(
                accountType = accountDetail.levelDetail?.accountType,
                isBusinessAccountExpired = isBusinessAccountExpired,
            )
        }
        if (photosQuery.isNotBlank() && shouldExcludeSensitive() != isSensitiveExcluded) {
            search(query = _state.value.query)
        }
    }

    fun updateSelectedQuery(query: String?) {
        _state.update {
            it.copy(selectedQuery = query)
        }
    }

    private fun retrieveQueries() = viewModelScope.launch {
        runCatching {
            retrievePhotosRecentQueriesUseCase()
        }.onSuccess { queries ->
            _state.update {
                it.copy(
                    isInitializing = false,
                    recentQueries = queries,
                )
            }
        }.onFailure { throwable ->
            _state.update {
                it.copy(isInitializing = false)
            }
            Timber.e(throwable)
        }
    }

    private suspend fun saveQueries(queries: List<String>) {
        runCatching {
            savePhotosRecentQueriesUseCase(queries)
        }.onFailure {
            Timber.e(it)
        }
    }

    /**
     * Computes the content state based on the given state properties.
     * This mirrors the logic in PhotosSearchScreen for consistency.
     */
    private fun computeContentState(state: PhotosSearchState): MediaContentState = when {
        state.isInitializing || state.isSearchingAlbums || state.isSearchingPhotos -> MediaContentState.Loading
        state.query.isBlank() -> {
            if (state.recentQueries.isEmpty()) {
                MediaContentState.WelcomeEmpty
            } else {
                MediaContentState.RecentQueries
            }
        }

        state.photos.isEmpty() && state.albums.isEmpty() -> MediaContentState.NoResults
        else -> MediaContentState.SearchResults
    }

    companion object {
        internal const val PAGE_SIZE = 100
        private val SORT_ORDER = SortOrder.ORDER_MODIFICATION_DESC
        private val MEDIA_CHANGE_DEBOUNCE = 500.milliseconds
    }
}
