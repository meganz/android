package mega.privacy.android.app.presentation.imagepreview.fetcher

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.media.MediaTimelineFilter
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.photos.FilterMediaType
import mega.privacy.android.domain.entity.photos.ImageNodeInfo
import mega.privacy.android.domain.entity.photos.Sort
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.domain.usecase.GetImageNodeByIdUseCase
import mega.privacy.android.domain.usecase.photos.GetMediaTimelineSectionsUseCase
import mega.privacy.android.domain.usecase.photos.ListTimelineImageNodeInfoByOffsetUseCase
import mega.privacy.android.feature.photos.model.TimelinePhotosSource
import timber.log.Timber
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * The image viewer's paged timeline source. After [initialize] it knows the media count and resolves
 * the node at any global index — paging a lightweight id list on demand — or by id for the tapped
 * anchor. Index-based resolution suspends until [initialize] completes, so callers can query it as
 * soon as the pager renders. A fresh instance per viewer session.
 *
 * A system album (GIFs, RAW, Favourites) uses [initializeAlbum] instead of [initialize].
 */
class TimelineImagePreviewManager @Inject constructor(
    private val getMediaTimelineSectionsUseCase: GetMediaTimelineSectionsUseCase,
    private val listTimelineImageNodeInfoByOffsetUseCase: ListTimelineImageNodeInfoByOffsetUseCase,
    private val getImageNodeByIdUseCase: GetImageNodeByIdUseCase,
    private val timelineMediaFilterBuilder: TimelineMediaFilterBuilder,
    private val getFileTypeInfoByNameUseCase: GetFileTypeInfoByNameUseCase,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    // All session fields are written in initialize() before ready.complete() and only read
    // after ready.await() — the CompletableDeferred provides the happens-before guarantee,
    // so no further synchronization is needed.
    private lateinit var filter: MediaTimelineFilter
    private var mediaSource: TimelinePhotosSource = TimelinePhotosSource.ALL_PHOTOS
    private var hideSensitive: Boolean = false
    private var order: SortOrder = SortOrder.ORDER_MODIFICATION_DESC
    private var total: Int = 0
    private val loadedInfos = mutableMapOf<Int, ImageNodeInfo>()
    private var albumVideoHandles: List<Long>? = null
    private val mutex = Mutex()
    private val ready = CompletableDeferred<Unit>()

    /**
     * Builds the filter/order and resolves the total media count. Runs once per session and unblocks
     * [getImageNodeAtIndex]/[indexOfImageNode]. When [knownTotal] is positive (the grid already
     * summed the sections) it's used directly, skipping the expensive sections aggregate.
     *
     * @param sortOrder must be the ordering the grid queried with, otherwise the anchor index the
     * grid computed points at a different node.
     */
    suspend fun initialize(
        sortOrder: SortOrder,
        mediaType: FilterMediaType,
        source: TimelinePhotosSource,
        hideSensitive: Boolean,
        knownTotal: Int = 0,
    ): Int = withContext(ioDispatcher) {
        try {
            order = sortOrder
            mediaSource = source
            this@TimelineImagePreviewManager.hideSensitive = hideSensitive
            filter = timelineMediaFilterBuilder(mediaType, source, hideSensitive)
            total = if (knownTotal > 0) {
                knownTotal
            } else {
                runCatching { getMediaTimelineSectionsUseCase(filter, order) }
                    .onFailure { Timber.e(it, "Failed to load timeline sections") }
                    .getOrDefault(emptyList())
                    .distinctBy { it.groupId }
                    .sumOf { it.count.toInt() }
            }
            total
        } finally {
            // Completed even on failure so awaiting callers fall through to their
            // empty/null fallbacks instead of suspending forever.
            ready.complete(Unit)
        }
    }

    /**
     * Loads the complete ordering of a system album, such as GIFs, RAW or Favourites, with one
     * query of lightweight node references. The album grid shows the same nodes in the same order,
     * so each index points at the same node as in the grid. Runs once per session instead of
     * [initialize] and unblocks [getImageNodeAtIndex] and [indexOfImageNode].
     *
     * @param filter the album filter, with the sensitivity that the album grid uses
     * @param sortOrder must be the order of the album grid
     * @return the number of nodes in the album
     */
    suspend fun initializeAlbum(
        filter: MediaTimelineFilter,
        sortOrder: SortOrder,
    ): Int = withContext(ioDispatcher) {
        try {
            this@TimelineImagePreviewManager.filter = filter
            order = sortOrder
            val albumInfos = runCatching {
                listTimelineImageNodeInfoByOffsetUseCase(
                    filter = filter,
                    section = null,
                    order = sortOrder,
                    maxElements = 0,
                    offset = 0,
                )
            }.onFailure { Timber.e(it, "Failed to load the album ordering") }
                .getOrDefault(emptyList())
                .map { info -> info to getFileTypeInfoByNameUseCase(info.name) }
            mutex.withLock {
                loadedInfos.clear()
                albumInfos.forEachIndexed { index, (info, _) -> loadedInfos[index] = info }
            }
            albumVideoHandles = albumInfos
                .filter { (_, fileType) -> fileType is VideoFileTypeInfo }
                .map { (info, _) -> info.id.longValue }
            total = albumInfos.size
            total
        } finally {
            ready.complete(Unit)
        }
    }

    /**
     * The full node for [id], resolved directly — used to show the tapped node before the ordering is
     * ready. Null when it can't be resolved.
     */
    suspend fun getImageNode(id: NodeId) =
        runCatching { getImageNodeByIdUseCase(id) }
            .onFailure { Timber.e(it, "Failed to resolve image node $id") }
            .getOrNull()

    /**
     * The node at global [index], paging the id list as needed. Null when out of range or unresolved.
     */
    suspend fun getImageNodeAtIndex(index: Int): ImageNode? {
        ready.await()
        val id = mutex.withLock { getImageNodeInfoAt(index)?.id } ?: return null
        return getImageNode(id)
    }

    /**
     * [preferredIndex] corrected to where [nodeId] actually sits when the tapped node has shifted
     * since the grid computed the index; [preferredIndex] when it can't be located.
     */
    suspend fun indexOfImageNode(preferredIndex: Int, nodeId: NodeId): Int {
        ready.await()
        return mutex.withLock {
            if (getImageNodeInfoAt(preferredIndex)?.id == nodeId) {
                preferredIndex
            } else {
                loadedInfos.entries.firstOrNull { it.value.id == nodeId }?.key ?: preferredIndex
            }
        }
    }

    /**
     * Removes [nodeId] and shifts the loaded entries after it down by one index.
     *
     * @return the removed index, or null when [nodeId] is not loaded.
     */
    suspend fun removeImageNode(nodeId: NodeId): Int? {
        ready.await()
        return mutex.withLock {
            val removedIndex = loadedInfos.entries.firstOrNull { it.value.id == nodeId }?.key
                ?: return@withLock null
            val shiftedInfos = buildMap(loadedInfos.size) {
                loadedInfos.forEach { (index, info) ->
                    when {
                        index < removedIndex -> put(index, info)
                        index > removedIndex -> put(index - 1, info)
                    }
                }
            }
            loadedInfos.clear()
            loadedInfos.putAll(shiftedInfos)
            albumVideoHandles = albumVideoHandles?.minus(nodeId.longValue)
            total -= 1
            removedIndex
        }
    }

    /**
     * All video handles of the current timeline in timeline order, restricting the session's
     * filter to videos — the play queue for a video opened from this viewer. Empty when the
     * ordering failed to load.
     */
    suspend fun getVideoHandlesInOrder(): List<Long> {
        // Guard against a session where initialize never ran — the caller falls back to the
        // default queue instead of suspending forever on a play tap.
        withTimeoutOrNull(ORDERING_READY_TIMEOUT) { ready.await() } ?: run {
            Timber.e("Timeline ordering not ready within $ORDERING_READY_TIMEOUT")
            return emptyList()
        }
        if (total <= 0) return emptyList()
        albumVideoHandles?.let { return it }
        val videoFilter =
            timelineMediaFilterBuilder(FilterMediaType.VIDEOS, mediaSource, hideSensitive)
        return withContext(ioDispatcher) {
            runCatching {
                listTimelineImageNodeInfoByOffsetUseCase(
                    filter = videoFilter,
                    section = null,
                    order = order,
                    maxElements = total,
                    offset = 0,
                )
            }.onFailure { Timber.e(it, "Failed to load timeline video handles") }
                .getOrDefault(emptyList())
                .map { it.id.longValue }
        }
    }

    private suspend fun getImageNodeInfoAt(index: Int): ImageNodeInfo? {
        if (index !in 0 until total) return null
        if (!loadedInfos.containsKey(index)) {
            val pageStart = index - index % PAGE_SIZE
            fetchInfos(pageStart.toLong())
                .forEachIndexed { offset, info -> loadedInfos[pageStart + offset] = info }
        }
        return loadedInfos[index]
    }

    private suspend fun fetchInfos(offset: Long): List<ImageNodeInfo> = withContext(ioDispatcher) {
        runCatching {
            listTimelineImageNodeInfoByOffsetUseCase(
                filter = filter,
                section = null,
                order = order,
                maxElements = PAGE_SIZE,
                offset = offset,
            )
        }.onFailure { Timber.e(it, "Failed to load image node info at offset $offset") }
            .getOrDefault(emptyList())
    }

    companion object {
        private const val PAGE_SIZE = 30

        internal fun Sort.toSortOrder(): SortOrder = when (this) {
            Sort.OLDEST -> SortOrder.ORDER_MODIFICATION_ASC
            else -> SortOrder.ORDER_MODIFICATION_DESC
        }

        // Generous ceiling for awaiting the ordering init before a play tap gives up and
        // falls back to the default queue; init normally completes long before a tap, so the
        // normal path waits zero. Kept generous on purpose: on huge accounts the init
        // aggregate can be slow, and timing out too eagerly would silently fall back to the
        // storage-folder queue — reintroducing the ordering bug intermittently.
        private val ORDERING_READY_TIMEOUT = 10.seconds
    }
}
