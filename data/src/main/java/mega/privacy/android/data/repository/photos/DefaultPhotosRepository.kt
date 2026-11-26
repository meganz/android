package mega.privacy.android.data.repository.photos

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import mega.privacy.android.data.extensions.decodeBase64
import mega.privacy.android.data.extensions.failWithError
import mega.privacy.android.data.extensions.failWithException
import mega.privacy.android.data.extensions.getRequestListener
import mega.privacy.android.data.extensions.getValueFor
import mega.privacy.android.data.extensions.toException
import mega.privacy.android.data.gateway.DeviceGateway
import mega.privacy.android.data.gateway.FileGateway
import mega.privacy.android.data.gateway.api.MegaApiFolderGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.gateway.api.MegaChatApiGateway
import mega.privacy.android.data.gateway.preferences.CameraUploadsSettingsPreferenceGateway
import mega.privacy.android.data.gateway.preferences.MediaTimelinePreferencesGateway
import mega.privacy.android.data.gateway.preferences.UIPreferencesGateway
import mega.privacy.android.data.listener.OptionalMegaRequestListenerInterface
import mega.privacy.android.data.mapper.FileTypeInfoMapper
import mega.privacy.android.data.mapper.PhotoMapper
import mega.privacy.android.data.mapper.SortOrderIntMapper
import mega.privacy.android.data.mapper.node.ImageNodeFileMapper
import mega.privacy.android.data.mapper.node.ImageNodeMapper
import mega.privacy.android.data.mapper.node.MegaNodeFromChatMessageMapper
import mega.privacy.android.data.mapper.node.TypedFileNodeToImageNodeMapper
import mega.privacy.android.data.mapper.node.TypedNodeMapper
import mega.privacy.android.data.mapper.photos.ContentConsumptionMegaStringMapMapper
import mega.privacy.android.data.mapper.photos.MediaTimelineFilterMapper
import mega.privacy.android.data.mapper.photos.MediaTimelineListFilterMapper
import mega.privacy.android.data.mapper.photos.MediaTimelineSectionMapper
import mega.privacy.android.data.mapper.photos.MegaStringMapSensitivesMapper
import mega.privacy.android.data.mapper.photos.MegaStringMapSensitivesRetriever
import mega.privacy.android.data.mapper.photos.TimelineFilterPreferencesJSONMapper
import mega.privacy.android.data.mapper.search.MegaSearchFilterMapper
import mega.privacy.android.data.mapper.search.MegaSearchPageMapper
import mega.privacy.android.data.repository.CancelTokenProvider
import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.Offline
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.SvgFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.imageviewer.ImageResult
import mega.privacy.android.domain.entity.media.MediaTimelineFilter
import mega.privacy.android.domain.entity.media.MediaTimelineSection
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.photos.AlbumId
import mega.privacy.android.domain.entity.photos.AlbumPhotoId
import mega.privacy.android.domain.entity.photos.Photo
import mega.privacy.android.domain.entity.photos.PhotosPage
import mega.privacy.android.domain.entity.photos.ImageNodeInfo
import mega.privacy.android.domain.entity.photos.TimelinePreferencesJSON
import mega.privacy.android.domain.entity.search.SearchCategory
import mega.privacy.android.domain.entity.search.SearchTarget
import mega.privacy.android.domain.entity.search.SensitivityFilterOption
import mega.privacy.android.domain.extension.getNodeMappingStrategy
import mega.privacy.android.domain.extension.mapAsync
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.repository.PhotosRepository
import mega.privacy.android.domain.usecase.login.MonitorFetchNodesFinishUseCase
import nz.mega.sdk.MegaApiAndroid
import nz.mega.sdk.MegaApiJava
import nz.mega.sdk.MegaCancelToken
import nz.mega.sdk.MegaError
import nz.mega.sdk.MegaNode
import nz.mega.sdk.MegaSearchFilter
import nz.mega.sdk.MegaSearchPage
import timber.log.Timber
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
internal class DefaultPhotosRepository @Inject constructor(
    private val nodeRepository: NodeRepository,
    private val megaApiFacade: MegaApiGateway,
    private val megaApiFolder: MegaApiFolderGateway,
    private val megaChatApiGateway: MegaChatApiGateway,
    @ApplicationScope private val appScope: CoroutineScope,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val fileGateway: FileGateway,
    private val fileTypeInfoMapper: FileTypeInfoMapper,
    private val imageNodeFileMapper: ImageNodeFileMapper,
    private val timelineFilterPreferencesJSONMapper: TimelineFilterPreferencesJSONMapper,
    private val contentConsumptionMegaStringMapMapper: ContentConsumptionMegaStringMapMapper,
    private val sensitivesMapper: MegaStringMapSensitivesMapper,
    private val sensitivesRetriever: MegaStringMapSensitivesRetriever,
    private val imageNodeMapper: ImageNodeMapper,
    private val megaNodeFromChatMessageMapper: MegaNodeFromChatMessageMapper,
    private val cameraUploadsSettingsPreferenceGateway: CameraUploadsSettingsPreferenceGateway,
    private val sortOrderIntMapper: SortOrderIntMapper,
    private val megaSearchFilterMapper: MegaSearchFilterMapper,
    private val megaSearchPageMapper: MegaSearchPageMapper,
    private val cancelTokenProvider: CancelTokenProvider,
    private val monitorFetchNodesFinishUseCase: MonitorFetchNodesFinishUseCase,
    private val uiPreferencesGateway: UIPreferencesGateway,
    private val mediaTimelinePreferencesGateway: MediaTimelinePreferencesGateway,
    private val photoMapper: PhotoMapper,
    private val typedNodeMapper: TypedNodeMapper,
    private val typedFileNodeToImageNodeMapper: TypedFileNodeToImageNodeMapper,
    private val mediaTimelineSectionMapper: MediaTimelineSectionMapper,
    private val mediaTimelineFilterMapper: MediaTimelineFilterMapper,
    private val mediaTimelineListFilterMapper: MediaTimelineListFilterMapper,
    private val deviceGateway: DeviceGateway,
) : PhotosRepository {
    @Volatile
    private var isInitialized: Boolean = false

    private val monitorPhotosMutex = Mutex()

    private var page = 0L

    private val paginatedPhotosCache: LinkedHashMap<NodeId, Photo> = LinkedHashMap()

    private val paginatedPhotosFlow: MutableStateFlow<List<Photo>?> = MutableStateFlow(null)

    private val photosFlow: MutableStateFlow<List<Photo>?> = MutableStateFlow(null)

    private val imageNodesFlow: MutableStateFlow<List<ImageNode>?> = MutableStateFlow(null)

    private val photosCache: MutableMap<NodeId, Photo> = mutableMapOf()

    private val imageNodesCache: MutableMap<NodeId, ImageNode> = mutableMapOf()

    /**
     * A null value means that the download stopped before the image loaded, so that a collector
     * of [monitorImageResult] stops waiting for it.
     */
    private val imageResultCache: MutableMap<NodeId, MutableStateFlow<ImageResult?>> = mutableMapOf()

    @Volatile
    private var offlineNodesCache: Map<String, Offline> = mapOf()

    private val photosDispatcher: CoroutineDispatcher = ioDispatcher.limitedParallelism(1)

    private val imageNodesDispatcher: CoroutineDispatcher = ioDispatcher.limitedParallelism(1)

    private var populateNodesJob: Job? = null

    private var monitorNodeUpdatesJob: Job? = null

    private var monitorOfflineNodeJob: Job? = null

    init {
        appScope.launch {
            monitorFetchNodesFinishUseCase().collect {
                monitorOfflineNodes()
            }
        }
    }

    private fun getCategoryFilter(category: SearchCategory) =
        megaSearchFilterMapper(
            parentHandle = null,
            searchQuery = "",
            searchTarget = SearchTarget.ROOT_NODES,
            searchCategory = category,
        )

    /**
     * TODO: Not perfect.
     *
     * This pagination logic still needs further improvements:
     * 1. Managing offset shifts when new photos are added or removed
     * 2. Handling cases where photos are deleted or moved
     * 3. Implementing a more robust pagination mechanism
     * 4. Stopping further fetches when no new photos are found
     */
    override suspend fun loadNextPageOfPhotos() {
        withContext(ioDispatcher) {
            Timber.d("DefaultPhotosRepository::Loading page $page, Current photos: ${paginatedPhotosCache.size}")
            val offset = page * PHOTOS_FETCH_LIMIT
            val searchPage = megaSearchPageMapper(offset, PHOTOS_FETCH_LIMIT)
            var newPhotosAvailable = false
            awaitAll(
                async {
                    getNodeByCategorySearch(
                        recursive = true,
                        filter = getCategoryFilter(SearchCategory.IMAGES),
                        token = cancelTokenProvider.getOrCreateCancelToken(),
                        megaSearchPage = searchPage
                    ).mapAsync { mapMegaNodeToPhotoItem(it) }
                },
                async {
                    getNodeByCategorySearch(
                        recursive = true,
                        filter = getCategoryFilter(SearchCategory.VIDEO),
                        token = cancelTokenProvider.getOrCreateCancelToken(),
                        megaSearchPage = searchPage
                    ).mapAsync { mapMegaNodeToPhotoItem(it) }
                }
            ).flatten()
                .filterNotNull()
                .filterNot { NodeId(it.id) in paginatedPhotosCache.keys }
                .sortedByDescending { it.modificationTime }
                .forEach { photo ->
                    paginatedPhotosCache[NodeId(photo.id)] = photo
                    newPhotosAvailable = true
                }

            if (newPhotosAvailable) {
                Timber.d("DefaultPhotosRepository::Updated photos count: ${paginatedPhotosCache.size}")
                val sortedPhotos = paginatedPhotosCache
                    .values
                    .toList()

                paginatedPhotosFlow
                    .update { sortedPhotos }
                    .also { page++ }
            } else {
                Timber.d("DefaultPhotosRepository::no new photos found.")
            }
        }
    }

    override fun monitorPaginatedPhotos(): Flow<List<Photo>> =
        paginatedPhotosFlow
            .filterNotNull()
            .onStart { Timber.d("DefaultPhotosRepository::monitorPaginatedPhotos") }
            .flowOn(ioDispatcher)

    override suspend fun getMediaTypedNodes(): List<TypedNode> = withContext(ioDispatcher) {
        val nodes = getMegaNodeByCategory(searchCategory = SearchCategory.ALL_MEDIA)
        nodes.mapNotNull { node ->
            if (!node.isFile) return@mapNotNull null
            if (megaApiFacade.isInRubbish(node)) return@mapNotNull null

            typedNodeMapper(
                megaNode = node,
                folderTypeData = null,
                offline = offlineNodesCache[node.handle.toString()]
            )
        }
    }

    /**
     * The media nodes of one account session. [clearCache] cancels [scope] and replaces the
     * session, so that the next account does not get the list that [nodes] replays for the
     * previous account, and the media search and the node update collector of the previous session
     * stop.
     */
    private class MediaTypedNodesSession(
        val scope: CoroutineScope,
        val nodes: SharedFlow<List<TypedNode>>,
    )

    private val mediaTypedNodesSession = MutableStateFlow(createMediaTypedNodesSession())

    override val monitorMediaTypedNodes: Flow<List<TypedNode>> =
        mediaTypedNodesSession.flatMapLatest { it.nodes }

    private fun createMediaTypedNodesSession(): MediaTypedNodesSession {
        val scope = CoroutineScope(
            appScope.coroutineContext + SupervisorJob(appScope.coroutineContext[Job])
        )
        val nodes = mediaTypedNodesFlow().shareIn(
            scope = scope,
            // Keep the media nodes warm briefly after the grid stops collecting, so
            // opening the image viewer (a separate Activity) reuses the cached list via
            // replay instead of re-running a full-account media search.
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = MEDIA_TYPED_NODES_KEEP_ALIVE_MS),
            replay = 1
        )
        return MediaTypedNodesSession(scope = scope, nodes = nodes)
    }

    @OptIn(FlowPreview::class)
    private fun mediaTypedNodesFlow(): Flow<List<TypedNode>> = flow {
        val initialNodes = getMediaTypedNodes()
        val currentNodes = LinkedHashMap<NodeId, TypedNode>(initialNodes.size)
        initialNodes.forEach { currentNodes[it.id] = it }
        emit(currentNodes.values.toList())

        nodeRepository.monitorNodeUpdates()
            .debounce(300L)
            .conflate()
            .collect { nodeUpdate ->
                var changed = false
                nodeUpdate.changes.forEach { (node, _) ->
                    if (node !is FileNode ||
                        nodeRepository.isNodeInRubbishBin(node.id) ||
                        !checkMediaNode(node) ||
                        !checkCloudDriveNode(node)
                    ) {
                        if (currentNodes.remove(node.id) != null) {
                            changed = true
                        }
                        return@forEach
                    }

                    val megaNode = getMegaNode(node.id) ?: run {
                        if (currentNodes.remove(node.id) != null) changed = true
                        return@forEach
                    }

                    val mapped = typedNodeMapper(
                        megaNode = megaNode,
                        folderTypeData = null,
                        offline = offlineNodesCache[megaNode.handle.toString()]
                    ) ?: return@forEach
                    val existing = currentNodes[node.id]
                    if (existing != mapped) {
                        currentNodes[node.id] = mapped
                        changed = true
                    }
                }

                if (changed) {
                    emit(currentNodes.values.toList())
                }
            }
    }
        .flowOn(ioDispatcher)

    override suspend fun getMediaTimelineSections(
        filter: MediaTimelineFilter,
        order: SortOrder,
    ) = withContext(ioDispatcher) {
        val timezoneOffset = deviceGateway.getCurrentTimezoneOffset().also {
            Timber.d("Timezone: $it")
        }
        val sections = megaApiFacade
            .groupAllNodesByDate(
                mediaTimelineFilterMapper(filter, timezoneOffset),
                sortOrderIntMapper(order),
                MegaCancelToken.createInstance()
            ) ?: return@withContext emptyList()

        mediaTimelineSectionMapper(sections)
    }

    override suspend fun listMediaNodesByPage(
        filter: MediaTimelineFilter,
        section: MediaTimelineSection?,
        order: SortOrder,
        maxElements: Int,
        offset: Long,
    ): List<TypedFileNode> = withContext(ioDispatcher) {
        // Scope the query to this section's date range so pagination stays within the section.
        val sdkFilter = mediaTimelineListFilterMapper(filter).also { sdkFilter ->
            section?.let {
                sdkFilter.byTimestampAnchor(it.startDate, it.endDate, sortOrderIntMapper(order))
            }
        }
        val nodeList = megaApiFacade.listAllNodesByPageAtOffset(
            filter = sdkFilter,
            order = sortOrderIntMapper(order),
            cancelToken = cancelTokenProvider.getOrCreateCancelToken(),
            maxElements = maxElements,
            offset = offset,
        ) ?: return@withContext emptyList()

        megaApiFacade.getNodesFromMegaNodeList(nodeList)
            .mapNotNull { node ->
                typedNodeMapper(
                    megaNode = node,
                    folderTypeData = null,
                    offline = offlineNodesCache[node.handle.toString()],
                )
            }
            .filterIsInstance<TypedFileNode>()
    }

    override suspend fun listImageNodeInfoByPage(
        filter: MediaTimelineFilter,
        section: MediaTimelineSection?,
        order: SortOrder,
        maxElements: Int,
        offset: Long,
    ): List<ImageNodeInfo> = withContext(ioDispatcher) {
        val sdkFilter = mediaTimelineListFilterMapper(filter).also { sdkFilter ->
            section?.let {
                sdkFilter.byTimestampAnchor(it.startDate, it.endDate, sortOrderIntMapper(order))
            }
        }
        val nodeList = megaApiFacade.listAllNodesByPageAtOffset(
            filter = sdkFilter,
            order = sortOrderIntMapper(order),
            cancelToken = cancelTokenProvider.getOrCreateCancelToken(),
            maxElements = maxElements,
            offset = offset,
        ) ?: return@withContext emptyList()

        megaApiFacade.getNodesFromMegaNodeList(nodeList)
            .map { ImageNodeInfo(id = NodeId(it.handle), name = it.name) }
    }

    override suspend fun listPhotosByPage(
        filter: MediaTimelineFilter,
        order: SortOrder,
        maxElements: Int,
        offset: Long,
    ): PhotosPage = withContext(ioDispatcher) {
        val nodeList = megaApiFacade.listAllNodesByPageAtOffset(
            filter = mediaTimelineListFilterMapper(filter),
            order = sortOrderIntMapper(order),
            cancelToken = cancelTokenProvider.getOrCreateCancelToken(),
            maxElements = maxElements,
            offset = offset,
        ) ?: return@withContext PhotosPage(photos = emptyList(), nodeCount = 0, hasMore = false)
        val nodes = megaApiFacade.getNodesFromMegaNodeList(nodeList)
        PhotosPage(
            photos = nodes.mapNotNull { mapMegaNodeToPhotoItem(it) },
            nodeCount = nodes.size,
            hasMore = nodes.size == maxElements,
        )
    }

    override suspend fun searchPhotosByPage(
        query: String,
        excludeSensitive: Boolean,
        order: SortOrder,
        maxElements: Int,
        offset: Long,
    ): PhotosPage = withContext(ioDispatcher) {
        // `useAndForTextQuery = false` combines the text fields with OR, so that a node matches
        // when its name, description or tags contain the query.
        val filter = megaSearchFilterMapper(
            searchQuery = query,
            searchTarget = SearchTarget.ROOT_NODES,
            searchCategory = SearchCategory.ALL_MEDIA,
            description = query,
            tag = query,
            useAndForTextQuery = false,
            sensitivityFilter = SensitivityFilterOption.NonSensitiveOnly.takeIf { excludeSensitive },
        )
        val nodes = megaApiFacade.searchWithFilter(
            filter = filter,
            order = sortOrderIntMapper(order),
            megaCancelToken = cancelTokenProvider.getOrCreateCancelToken(),
            megaSearchPage = megaSearchPageMapper(offset = offset, limit = maxElements.toLong()),
        )
        PhotosPage(
            photos = nodes
                .filter { isImageNodeValid(it) || isVideoNodeValid(it) }
                .mapNotNull { mapMegaNodeToPhotoItem(it) },
            nodeCount = nodes.size,
            hasMore = nodes.size == maxElements,
        )
    }

    @Deprecated("Please consider using monitorMediaTypedNodes")
    override fun monitorPhotos(): Flow<List<Photo>> {
        Timber.d("DefaultPhotosRepository::monitorPhotos")
        initialize()
        return photosFlow
            .filterNotNull()
            .distinctUntilChanged()
    }

    private fun initialize() {
        if (isInitialized) return
        isInitialized = true

        populateNodes()
        monitorNodeUpdates()
    }

    private fun monitorOfflineNodes() {
        monitorOfflineNodeJob?.cancel()
        monitorOfflineNodeJob = nodeRepository.monitorOfflineNodeUpdates()
            .onEach(::handleOfflineNodes)
            .launchIn(appScope)
    }

    private fun handleOfflineNodes(offlineNodes: List<Offline>) {
        try {
            offlineNodesCache = offlineNodes.associateBy { it.handle }
        } catch (_: Throwable) {
        }
    }

    private fun populateNodes() {
        populateNodesJob?.cancel()
        populateNodesJob = appScope.launch {
            monitorPhotosMutex.withLock {
                val mediaNodes = fetchMedia()
                updatePhotos(mediaNodes)
                launch { updateImageNodes(mediaNodes) }
            }
        }
    }

    private suspend fun fetchMedia(): List<MegaNode> =
        withContext(ioDispatcher) {
            val nodes = getMegaNodeByCategory(searchCategory = SearchCategory.ALL_MEDIA)
            nodes.mapNotNull { node ->
                if (!node.isFile) return@mapNotNull null

                val isNodeInRubbishBin = nodeRepository.isNodeInRubbishBin(NodeId(node.handle))
                if (isNodeInRubbishBin) return@mapNotNull null

                val fileName = node.name ?: return@mapNotNull null
                val fileType = fileTypeInfoMapper(
                    fileName = fileName,
                    duration = node.duration
                )
                if (
                    (fileType is ImageFileTypeInfo && fileType !is SvgFileTypeInfo) ||
                    fileType is VideoFileTypeInfo
                ) {
                    node
                } else null
            }
        }

    private suspend fun isImageNodeValid(
        node: MegaNode,
        filterSvg: Boolean = true,
        includeRubbishBin: Boolean = false,
    ): Boolean {
        val fileType = fileTypeInfoMapper(node.name, node.duration)
        return node.isFile
                && fileType is ImageFileTypeInfo
                && (fileType !is SvgFileTypeInfo || !filterSvg)
                && (!nodeRepository.isNodeInRubbishBin(NodeId(node.handle)) || includeRubbishBin)
    }

    private suspend fun isVideoNodeValid(
        node: MegaNode,
        includeRubbishBin: Boolean = false,
    ): Boolean {
        val fileType = fileTypeInfoMapper(node.name, node.duration)
        return node.isFile
                && fileType is VideoFileTypeInfo
                && (!nodeRepository.isNodeInRubbishBin(NodeId(node.handle)) || includeRubbishBin)
    }

    private suspend fun updatePhotos(mediaNodes: List<MegaNode>) {
        withContext(ioDispatcher) {
            val photos = mediaNodes.mapAsync(getNodeMappingStrategy(mediaNodes.size)) { node ->
                mapMegaNodeToPhotoItem(megaNode = node)
            }.filterNotNull()

            withContext(photosDispatcher) {
                photos.forEach { photosCache[NodeId(it.id)] = it }
                photosFlow.value = photosCache.values.toList()
            }
        }
    }

    private suspend fun updateImageNodes(mediaNodes: List<MegaNode>) {
        withContext(ioDispatcher) {
            val nodes = mediaNodes.mapAsync(getNodeMappingStrategy(mediaNodes.size)) { node ->
                imageNodeMapper(
                    megaNode = node,
                    requireSerializedData = true,
                    offline = offlineNodesCache[node.handle.toString()],
                    numVersion = megaApiFacade::getNumVersions
                )
            }

            withContext(imageNodesDispatcher) {
                nodes.forEach { imageNodesCache[it.id] = it }
                imageNodesFlow.value = imageNodesCache.values.toList()
            }
        }
    }

    private fun monitorNodeUpdates() {
        monitorNodeUpdatesJob?.cancel()
        monitorNodeUpdatesJob = nodeRepository.monitorNodeUpdates()
            .onEach {
                monitorPhotosMutex.withLock {
                    handleNodeUpdate(nodeUpdate = it)
                }
            }
            .launchIn(appScope)
    }

    private suspend fun handleNodeUpdate(nodeUpdate: NodeUpdate) {
        val nodesToUpdate = mutableListOf<Node>()
        val nodesToRemove = mutableListOf<NodeId>()
        var shouldRefreshSensitiveContent = false
        for ((node, changes) in nodeUpdate.changes) {
            if (node is FolderNode && changes.contains(NodeChanges.Sensitive)) {
                shouldRefreshSensitiveContent = true
            } else {
                val isPotentialNode = checkMediaNode(node) && checkCloudDriveNode(node)
                if (!isPotentialNode) {
                    nodesToRemove += node.id
                } else {
                    nodesToUpdate += node
                }
            }
        }
        handlePhotosUpdate(
            nodesToUpdate = nodesToUpdate,
            nodesToRemove = nodesToRemove,
            shouldRefreshSensitiveContent = shouldRefreshSensitiveContent
        )
        handleImageNodesUpdate(
            nodesToUpdate = nodesToUpdate,
            nodesToRemove = nodesToRemove,
            shouldRefreshSensitiveContent = shouldRefreshSensitiveContent
        )
        if (shouldRefreshSensitiveContent) {
            refreshSensitivePhotos()
            refreshSensitiveImageNodes()
        }
    }

    private suspend fun handlePhotosUpdate(
        nodesToUpdate: List<Node>,
        nodesToRemove: List<NodeId>,
        shouldRefreshSensitiveContent: Boolean,
    ) {
        var photosChanged = false
        withContext(photosDispatcher) {
            nodesToRemove.forEach {
                photosChanged = photosCache.remove(it) != null || photosChanged
            }

            nodesToUpdate.forEach { node ->
                val photo = getMegaNode(nodeId = node.id)?.let { megaNode ->
                    when {
                        isImageNodeValid(megaNode) || isVideoNodeValid(megaNode) -> {
                            mapMegaNodeToPhotoItem(megaNode)
                        }

                        else -> null
                    }
                }
                if (photo == null) {
                    photosChanged = photosCache.remove(node.id) != null || photosChanged
                } else {
                    photosCache[NodeId(photo.id)] = photo
                    photosChanged = true
                }
            }

            if (photosChanged && !shouldRefreshSensitiveContent) {
                photosFlow.value = photosCache.values.toList()
            }
        }
    }

    private suspend fun handleImageNodesUpdate(
        nodesToUpdate: List<Node>,
        nodesToRemove: List<NodeId>,
        shouldRefreshSensitiveContent: Boolean,
    ) {
        var imageNodesChanged = false
        withContext(imageNodesDispatcher) {
            nodesToRemove.forEach {
                imageNodesChanged = imageNodesCache.remove(it) != null || imageNodesChanged
            }

            nodesToUpdate.forEach { node ->
                val imageNode = fetchImageNode(nodeId = node.id)
                if (imageNode == null) {
                    imageNodesChanged = imageNodesCache.remove(node.id) != null || imageNodesChanged
                } else {
                    imageNodesCache[imageNode.id] = imageNode
                    imageNodesChanged = true
                }
            }

            if (imageNodesChanged && !shouldRefreshSensitiveContent) {
                imageNodesFlow.value = imageNodesCache.values.toList()
            }
        }
    }

    private suspend fun refreshSensitivePhotos() = withContext(photosDispatcher) {
        val photos = photosCache.mapNotNull { (nodeId, _) ->
            getMegaNode(nodeId)?.let { megaNode ->
                if (isImageNodeValid(megaNode) || isVideoNodeValid(megaNode)) {
                    mapMegaNodeToPhotoItem(megaNode)
                } else {
                    null
                }
            }
        }

        photosCache.clear()
        photosCache.putAll(photos.associateBy { NodeId(it.id) })
        photosFlow.value = photosCache.values.toList()
    }

    private suspend fun refreshSensitiveImageNodes() = withContext(imageNodesDispatcher) {
        val imageNodes = imageNodesCache.mapNotNull { (nodeId, _) ->
            fetchImageNode(nodeId)
        }

        imageNodesCache.clear()
        imageNodesCache.putAll(imageNodes.associateBy { it.id })
        imageNodesFlow.value = imageNodesCache.values.toList()
    }

    override fun monitorImageNodes(): Flow<List<ImageNode>> {
        return imageNodesFlow
            .filterNotNull()
            .map { nodes -> nodes.distinctBy { it.id } }
            .onStart { initialize() }
    }

    override fun monitorTimelineImageNodes(): Flow<List<ImageNode>> =
        monitorMediaTypedNodes
            .map { nodes ->
                nodes.filterIsInstance<TypedFileNode>()
                    .filter(::checkMediaNode)
                    .map(typedFileNodeToImageNodeMapper::invoke)
            }
            .flowOn(ioDispatcher)

    private fun checkMediaNode(node: Node): Boolean {
        return node is FileNode && (node.type is ImageFileTypeInfo || node.type is VideoFileTypeInfo)
    }

    private suspend fun checkCloudDriveNode(node: Node): Boolean {
        return nodeRepository.isNodeInCloudDrive(handle = node.id.longValue) || nodeRepository.isNodeInBackups(
            handle = node.id.longValue
        )
    }

    private suspend fun getMegaNode(nodeId: NodeId): MegaNode? =
        megaApiFacade.getMegaNodeByHandle(nodeHandle = nodeId.longValue)

    override suspend fun getPublicLinksCount(): Int = withContext(ioDispatcher) {
        megaApiFacade.getPublicLinks().size
    }

    override suspend fun buildDefaultDownloadDir(): File = withContext(ioDispatcher) {
        fileGateway.buildDefaultDownloadDir()
    }

    override suspend fun getCameraUploadFolderId(): Long? = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.getCameraUploadsHandle()
    }

    override suspend fun getMediaUploadFolderId(): Long? = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.getMediaUploadsHandle()
    }

    override suspend fun getPhotoFromNodeID(
        nodeId: NodeId,
        albumPhotoId: AlbumPhotoId?,
        refresh: Boolean,
    ): Photo? {
        return when (val photo = photosCache[nodeId].takeIf { !refresh }) {
            is Photo.Image -> {
                photo.copy(albumPhotoId = albumPhotoId?.id)
            }

            is Photo.Video -> {
                photo.copy(albumPhotoId = albumPhotoId?.id)
            }

            else -> withContext(ioDispatcher) {
                getMegaNode(nodeId)?.let { megaNode ->
                    if (isImageNodeValid(megaNode) || isVideoNodeValid(megaNode)) {
                        mapMegaNodeToPhotoItem(megaNode, albumPhotoId?.id)
                    } else {
                        null
                    }
                }
            }
        }
    }

    override suspend fun getPhotosByFolderId(
        folderId: NodeId,
        searchString: String,
        recursive: Boolean,
        isFromFolderLink: Boolean,
    ): List<Photo> = withContext(ioDispatcher) {
        val images = async {
            val imageNodes = getMegaNodeByCategory(
                parentId = folderId,
                recursive = recursive,
                query = searchString,
                searchCategory = SearchCategory.IMAGES,
                isFromFolderLink = isFromFolderLink
            )
            mapPhotoNodesToImages(imageNodes)
        }
        val videos = async {
            val videoNodes = getMegaNodeByCategory(
                parentId = folderId,
                recursive = recursive,
                query = searchString,
                searchCategory = SearchCategory.VIDEO,
                isFromFolderLink = isFromFolderLink
            )
            mapPhotoNodesToVideos(videoNodes)
        }
        val photos = images.await() + videos.await()
        photos
    }

    private suspend fun getMegaNodeByCategory(
        parentId: NodeId? = null,
        recursive: Boolean = true,
        query: String = "",
        searchCategory: SearchCategory,
        isFromFolderLink: Boolean = false,
    ): List<MegaNode> {
        val token = cancelTokenProvider.getOrCreateCancelToken()
        val filter = megaSearchFilterMapper(
            parentHandle = parentId,
            searchQuery = query,
            searchTarget = SearchTarget.ROOT_NODES,
            searchCategory = searchCategory,
        )
        return if (isFromFolderLink) {
            getNodeByCategorySearchFromFolderLink(recursive, filter, token)
        } else {
            getNodeByCategorySearch(recursive, filter, token)
        }
    }

    private suspend fun getNodeByCategorySearchFromFolderLink(
        recursive: Boolean,
        filter: MegaSearchFilter,
        token: MegaCancelToken,
    ): List<MegaNode> = if (recursive) {
        megaApiFolder.search(
            filter = filter,
            order = MegaApiAndroid.ORDER_MODIFICATION_DESC,
            megaCancelToken = token
        )
    } else {
        megaApiFolder.getChildren(
            filter = filter,
            order = MegaApiAndroid.ORDER_MODIFICATION_DESC,
            megaCancelToken = token
        )
    }

    private suspend fun getNodeByCategorySearch(
        recursive: Boolean,
        filter: MegaSearchFilter,
        token: MegaCancelToken,
        megaSearchPage: MegaSearchPage? = null,
    ) = if (recursive) {
        megaApiFacade.searchWithFilter(
            filter = filter,
            order = MegaApiAndroid.ORDER_MODIFICATION_DESC,
            megaCancelToken = token,
            megaSearchPage = megaSearchPage
        )
    } else {
        megaApiFacade.getChildren(
            filter = filter,
            order = MegaApiAndroid.ORDER_MODIFICATION_DESC,
            megaCancelToken = token,
            megaSearchPage = megaSearchPage
        )
    }

    /**
     * Map megaNode to Photo.
     */
    private suspend fun mapMegaNodeToPhoto(megaNode: MegaNode, filterSvg: Boolean = true): Photo? {
        val fileType = fileTypeInfoMapper(megaNode.name, megaNode.duration)
        val isValid = megaNode.isFile
                && (fileType is VideoFileTypeInfo
                || (fileType is ImageFileTypeInfo && checkSvg(filterSvg, fileType))
                && !megaApiFacade.isInRubbish(megaNode))
        if (isValid.not()) return null
        return mapMegaNodeToPhotoItem(megaNode)
    }

    private fun checkSvg(filterSvg: Boolean, fileType: ImageFileTypeInfo): Boolean {
        return if (filterSvg) {
            fileType !is SvgFileTypeInfo
        } else {
            true
        }
    }

    /**
     * Convert the Photos MegaNode list to Image list
     * @param megaNodes List<MegaNode> of Photo
     * @return List<Photo> / Images
     */
    private suspend fun mapPhotoNodesToImages(megaNodes: List<MegaNode>): List<Photo> =
        coroutineScope {
            megaNodes.mapNotNull { megaNode ->
                runCatching {
                    (fileTypeInfoMapper(
                        megaNode.name,
                        megaNode.duration
                    ) !is SvgFileTypeInfo && megaNode.isValidPhotoNode())
                        .takeIf { it }
                        ?.let { mapMegaNodeToPhotoItem(megaNode) }
                }.getOrNull()
            }
        }

    /**
     * Convert the Photos MegaNode list to Video list
     * @param megaNodes List<MegaNode> of Photo
     * @return List<Photo> / Videos
     */
    private suspend fun mapPhotoNodesToVideos(megaNodes: List<MegaNode>): List<Photo> =
        coroutineScope {
            megaNodes.mapNotNull { megaNode ->
                runCatching {
                    (fileTypeInfoMapper(
                        megaNode.name,
                        megaNode.duration
                    ) is VideoFileTypeInfo && megaNode.isValidPhotoNode())
                        .takeIf { it }
                        ?.let { mapMegaNodeToPhotoItem(megaNode) }
                }.getOrNull()
            }
        }

    /**
     * Check valid Photo Node, not include Photo nodes that are in rubbish bin or without thumbnail
     */
    private suspend fun MegaNode.isValidPhotoNode() =
        !nodeRepository.isNodeInRubbishBin(NodeId(handle))

    /**
     * Convert the MegaNode to Photo
     * @param megaNode MegaNode
     * @return Photo / Image
     */
    private suspend fun mapMegaNodeToPhotoItem(
        megaNode: MegaNode,
        albumPhotoId: Long? = null,
        requireSerializedData: Boolean = false,
    ) = photoMapper(
        node = megaNode,
        albumPhotoId = albumPhotoId?.let {
            AlbumPhotoId(
                id = it,
                nodeId = NodeId(longValue = megaNode.handle),
                albumId = AlbumId(-1)
            )
        },
        requireSerializedData = requireSerializedData,
        isAvailableOffline = offlineNodesCache[megaNode.handle.toString()] != null
    )

    override suspend fun getPhotosByIds(ids: List<NodeId>): List<Photo> =
        withContext(ioDispatcher) {
            ids.mapNotNull { id ->
                val cache = photosCache[id]
                if (cache != null) {
                    cache
                } else {
                    val node = getMegaNode(id) ?: megaApiFolder.getMegaNodeByHandle(id.longValue)
                    node?.let { mapMegaNodeToPhoto(it, filterSvg = false) }
                }
            }
        }

    override suspend fun getChatPhotoByMessageId(
        chatId: Long,
        messageId: Long,
    ): Photo? =
        withContext(ioDispatcher) {
            megaNodeFromChatMessageMapper(chatId, messageId, 0)?.let {
                mapMegaNodeToPhoto(it, filterSvg = false)
            }
        }

    override suspend fun getPhotoByPublicLink(link: String): Photo? =
        withContext(ioDispatcher) {
            val node = getPublicNode(link)
            node?.let { mapMegaNodeToPhoto(it, filterSvg = false) }
        }

    override suspend fun getTimelineFilterPreferences(): Map<String, String?>? =
        withContext(ioDispatcher) {
            getContentConsumptionPreferences(methodName = "getTimelineFilterPreferences")?.let { allPreferences ->
                val allCurrentPreferences = allPreferences.getValueFor(
                    TimelinePreferencesJSON.JSON_KEY_CONTENT_CONSUMPTION.value
                )?.decodeBase64()
                timelineFilterPreferencesJSONMapper(allCurrentPreferences)
            }
        }

    override suspend fun setTimelineFilterPreferences(preferences: Map<String, String>): String? =
        withContext(ioDispatcher) {
            val latestPreferencesStringMap =
                getContentConsumptionPreferences(methodName = "setTimelineFilterPreferences")
            val valueToPut = contentConsumptionMegaStringMapMapper(
                latestPreferencesStringMap,
                preferences,
            )

            suspendCancellableCoroutine { continuation ->
                val listener =
                    continuation.getRequestListener("setUserAttribute(MegaApiJava.USER_ATTR_CC_PREFS)") {
                        it.megaStringMap.getValueFor(
                            TimelinePreferencesJSON.JSON_KEY_CONTENT_CONSUMPTION.value
                        )
                    }

                megaApiFacade.setUserAttribute(
                    type = MegaApiJava.USER_ATTR_CC_PREFS,
                    value = valueToPut,
                    listener = listener
                )
            }
        }

    private suspend fun getContentConsumptionPreferences(methodName: String) =
        withContext(ioDispatcher) {
            val request = suspendCancellableCoroutine { continuation ->
                val listener = OptionalMegaRequestListenerInterface(
                    onRequestFinish = { request, error ->
                        when (error.errorCode) {
                            MegaError.API_OK -> {
                                continuation.resumeWith(Result.success(request))
                            }

                            MegaError.API_ENOENT -> {
                                continuation.resumeWith(Result.success(null))
                            }

                            else -> {
                                continuation.failWithError(error, methodName)
                            }
                        }
                    }
                )
                megaApiFacade.getUserAttribute(
                    MegaApiJava.USER_ATTR_CC_PREFS,
                    listener
                )
            }
            request?.let {
                request.megaStringMap
            }
        }

    private suspend fun getPublicNode(nodeFileLink: String): MegaNode? =
        suspendCancellableCoroutine { continuation ->
            val listener = OptionalMegaRequestListenerInterface(
                onRequestFinish = { request, error ->
                    if (error.errorCode == MegaError.API_OK) {
                        if (!request.flag) {
                            continuation.resumeWith(Result.success(request.publicMegaNode))
                        } else {
                            continuation.resumeWithException(IllegalArgumentException("Invalid key for public node"))
                        }
                    } else {
                        continuation.failWithException(error.toException("getPublicNode"))
                    }
                }
            )
            megaApiFacade.getPublicNode(nodeFileLink, listener)
        }

    override suspend fun fetchImageNode(
        nodeId: NodeId,
        filterSvg: Boolean,
        includeRubbishBin: Boolean,
    ): ImageNode? = withContext(ioDispatcher) {
        getMegaNode(nodeId)?.let { megaNode ->
            if (isImageNodeValid(megaNode, filterSvg, includeRubbishBin) ||
                isVideoNodeValid(megaNode, includeRubbishBin)
            ) {
                imageNodeMapper(
                    megaNode = megaNode,
                    requireSerializedData = true,
                    offline = offlineNodesCache[megaNode.handle.toString()],
                    numVersion = megaApiFacade::getNumVersions
                )
            } else {
                null
            }
        }
    }

    override suspend fun fetchImageNode(url: String): ImageNode? {
        return getPublicNode(url)?.let { megaNode ->
            imageNodeMapper(
                megaNode = megaNode,
                numVersion = megaApiFacade::getNumVersions,
                requireSerializedData = true,
                offline = offlineNodesCache[megaNode.handle.toString()],
            )
        }
    }

    override suspend fun getImageNodeFromCache(nodeId: NodeId): ImageNode? {
        return imageNodesCache[nodeId]
    }

    override suspend fun getMediaDiscoveryNodes(
        parentId: NodeId,
        recursive: Boolean,
    ): List<ImageNode> = withContext(ioDispatcher) {
        val nodes = awaitAll(
            async {
                getMegaNodeByCategory(
                    parentId = parentId,
                    searchCategory = SearchCategory.IMAGES,
                    recursive = recursive
                ).filter { isImageNodeValid(it) }
            },
            async {
                getMegaNodeByCategory(
                    parentId = parentId,
                    searchCategory = SearchCategory.VIDEO,
                    recursive = recursive
                ).filter { isVideoNodeValid(it) }
            },
        ).flatten()

        nodes.map { megaNode ->
            imageNodeMapper(
                megaNode = megaNode,
                requireSerializedData = true,
                offline = offlineNodesCache[megaNode.handle.toString()],
                numVersion = megaApiFacade::getNumVersions
            )
        }
    }

    override suspend fun getPublicMediaDiscoveryNodes(
        parentId: NodeId,
        recursive: Boolean,
    ): List<ImageNode> = withContext(ioDispatcher) {
        val nodes = awaitAll(
            async {
                getMegaNodeByCategory(
                    parentId = parentId,
                    searchCategory = SearchCategory.IMAGES,
                    recursive = recursive,
                    isFromFolderLink = true
                ).filter { isImageNodeValid(it) }
            },
            async {
                getMegaNodeByCategory(
                    parentId = parentId,
                    searchCategory = SearchCategory.VIDEO,
                    recursive = recursive,
                    isFromFolderLink = true
                ).filter { isVideoNodeValid(it) }
            },
        ).flatten()

        nodes.map { megaNode ->
            imageNodeMapper(
                megaNode = megaNode,
                requireSerializedData = true,
                offline = offlineNodesCache[megaNode.handle.toString()],
                numVersion = megaApiFacade::getNumVersions
            )
        }
    }

    override suspend fun fetchImageNodes(
        parentId: NodeId,
        order: SortOrder?,
        includeRubbishBin: Boolean,
    ): List<ImageNode> = withContext(ioDispatcher) {
        val token = cancelTokenProvider.getOrCreateCancelToken()
        val filter = megaSearchFilterMapper(
            parentHandle = parentId,
        )
        val megaNodes = megaApiFacade.getChildren(
            filter = filter,
            order = sortOrderIntMapper(order ?: SortOrder.ORDER_NONE),
            megaCancelToken = token
        ).filter {
            isImageNodeValid(
                node = it,
                filterSvg = false,
                includeRubbishBin = includeRubbishBin,
            ) || isVideoNodeValid(
                node = it,
                includeRubbishBin = includeRubbishBin,
            )
        }

        megaNodes.map { megaNode ->
            imageNodeMapper(
                megaNode = megaNode,
                requireSerializedData = true,
                offline = offlineNodesCache[megaNode.handle.toString()],
                numVersion = megaApiFacade::getNumVersions
            )
        }
    }

    override suspend fun getImageNodesInFiles(files: List<File>): List<ImageNode> {
        return withContext(ioDispatcher) {
            files.map(imageNodeFileMapper::invoke)
                .filter { it.type is ImageFileTypeInfo || it.type is VideoFileTypeInfo }
        }
    }

    override suspend fun getImageNodeFromChatMessage(chatId: Long, messageId: Long): ImageNode? =
        withContext(ioDispatcher) {
            megaNodeFromChatMessageMapper(chatId, messageId)?.let { megaNode ->
                if (isImageNodeValid(megaNode) || isVideoNodeValid(megaNode)) {
                    imageNodeMapper(
                        megaNode = megaNode,
                        requireSerializedData = true,
                        offline = offlineNodesCache[megaNode.handle.toString()],
                        numVersion = megaApiFacade::getNumVersions,
                        // If image is from chat message, should use chatId+messageId instead of megaNode
                        chatId = chatId,
                        messageId = messageId
                    )
                } else {
                    null
                }
            }
        }

    override suspend fun isHiddenNodesOnboarded(): Boolean = withContext(ioDispatcher) {
        try {
            val prefs = getContentConsumptionPreferences(methodName = "isHiddenNodesOnboarded")
            sensitivesRetriever(prefs)
        } catch (e: Throwable) {
            Timber.e(e)
            false
        }
    }

    override suspend fun setHiddenNodesOnboarded() = withContext(ioDispatcher) {
        val newPrefs = sensitivesMapper(
            prefs = getContentConsumptionPreferences(methodName = "setHiddenNodesOnboarded"),
            data = mapOf(TimelinePreferencesJSON.JSON_SENSITIVES_ONBOARDED.value to true),
        )

        suspendCancellableCoroutine { continuation ->
            val listener = OptionalMegaRequestListenerInterface(
                onRequestFinish = { _, _ -> continuation.resume(Unit) },
            )

            megaApiFacade.setUserAttribute(
                type = MegaApiJava.USER_ATTR_CC_PREFS,
                value = newPrefs,
                listener = listener,
            )
        }
    }

    override fun monitorImageResult(nodeId: NodeId): Flow<ImageResult>? {
        return try {
            imageResultCache[nodeId]?.takeWhile { it != null }?.filterNotNull() ?: run {
                imageResultCache[nodeId] = MutableStateFlow(ImageResult())
                null
            }
        } catch (e: Throwable) {
            Timber.e(e)
            null
        }
    }

    override suspend fun saveImageResult(nodeId: NodeId, imageResult: ImageResult) {
        try {
            imageResultCache.getOrPut(nodeId) { MutableStateFlow<ImageResult?>(ImageResult()) }
                .emit(imageResult.copy())

            if (imageResult.isFullyLoaded) {
                imageResultCache.remove(nodeId)
            }
        } catch (e: Throwable) {
            Timber.e(e)
        }
    }

    override suspend fun clearImageResult(nodeId: NodeId) {
        try {
            val entry = imageResultCache[nodeId]
            if (entry != null && entry.value?.isFullyLoaded != true) {
                imageResultCache.remove(nodeId)
                entry.value = null
            }
        } catch (e: Throwable) {
            Timber.e(e)
        }
    }

    override fun clearImageResult(uncompletedOnly: Boolean) {
        try {
            imageResultCache.entries.removeIf { (_, entry) ->
                val isRemoved = !uncompletedOnly || entry.value?.isFullyLoaded != true
                if (isRemoved) entry.value = null
                isRemoved
            }
        } catch (e: Throwable) {
            Timber.e(e)
            imageResultCache.clear()
        }
    }

    override suspend fun retrieveRecentQueries(): List<String> = withContext(ioDispatcher) {
        uiPreferencesGateway.monitorPhotosRecentQueries().firstOrNull().orEmpty()
    }

    override suspend fun saveRecentQueries(queries: List<String>) = withContext(ioDispatcher) {
        uiPreferencesGateway.setPhotosRecentQueries(queries)
    }

    override fun clearCache() {
        isInitialized = false

        populateNodesJob?.cancel()
        populateNodesJob = null

        monitorNodeUpdatesJob?.cancel()
        monitorNodeUpdatesJob = null

        offlineNodesCache = mapOf()
        photosCache.clear()
        imageNodesCache.clear()
        imageResultCache.clear()

        photosFlow.value = null
        imageNodesFlow.value = null

        page = 0L
        paginatedPhotosCache.clear()
        paginatedPhotosFlow.value = null

        val previousMediaTypedNodesSession = mediaTypedNodesSession.value
        mediaTypedNodesSession.value = createMediaTypedNodesSession()
        previousMediaTypedNodesSession.scope.cancel()

        appScope.launch { uiPreferencesGateway.setPhotosRecentQueries(listOf()) }
    }

    override val cameraUploadShownFlow: Flow<Boolean> = mediaTimelinePreferencesGateway
        .cameraUploadShownFlow
        .flowOn(ioDispatcher)

    override suspend fun setCameraUploadShown() {
        withContext(ioDispatcher) {
            mediaTimelinePreferencesGateway.setCameraUploadShown()
        }
    }

    override val enableCameraUploadBannerDismissedTimestamp: Flow<Long?> =
        mediaTimelinePreferencesGateway
            .enableCameraUploadBannerDismissedTimestamp
            .flowOn(ioDispatcher)

    override suspend fun setEnableCameraUploadBannerDismissedTimestamp() {
        withContext(ioDispatcher) {
            mediaTimelinePreferencesGateway.setEnableCameraUploadBannerDismissedTimestamp()
        }
    }

    override suspend fun resetEnableCameraUploadBannerDismissedTimestamp() {
        withContext(ioDispatcher) {
            mediaTimelinePreferencesGateway.resetEnableCameraUploadBannerDismissedTimestamp()
        }
    }

    companion object {
        private const val PHOTOS_FETCH_LIMIT = 500L
        private const val MEDIA_TYPED_NODES_KEEP_ALIVE_MS = 5_000L
    }
}
