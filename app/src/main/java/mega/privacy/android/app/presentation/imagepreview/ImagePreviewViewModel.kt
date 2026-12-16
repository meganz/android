package mega.privacy.android.app.presentation.imagepreview

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.privacy.android.app.R
import mega.privacy.android.app.components.largebundle.LargeBundleHolder
import mega.privacy.android.app.domain.usecase.GetNodeByHandle
import mega.privacy.android.app.presentation.imagepreview.fetcher.AlbumContentImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.fetcher.ImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.fetcher.TimelineImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.fetcher.TimelineImagePreviewManager
import mega.privacy.android.app.presentation.imagepreview.fetcher.TimelineImagePreviewManager.Companion.toSortOrder
import mega.privacy.android.app.presentation.imagepreview.menu.ImagePreviewMenu
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewFetcherSource
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewMenuSource
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewState
import mega.privacy.android.app.presentation.imagepreview.model.PhotoEditorRequest
import mega.privacy.android.shared.nodes.mapper.message.NodeMoveRequestMessageMapper
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.account.business.BusinessAccountStatus
import mega.privacy.android.domain.entity.imageviewer.ImageResult
import mega.privacy.android.domain.entity.node.FileNameCollision
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeNameCollisionType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.node.chat.ChatImageFile
import mega.privacy.android.domain.entity.photos.FilterMediaType
import mega.privacy.android.domain.entity.photos.Sort
import mega.privacy.android.domain.entity.media.MediaTimelineFilter
import mega.privacy.android.domain.entity.media.SystemAlbum
import mega.privacy.android.app.presentation.photos.albums.model.AlbumType
import mega.privacy.android.core.sharedcomponents.serializable
import mega.privacy.android.feature.photos.presentation.albums.model.FavouriteSystemAlbum
import mega.privacy.android.feature.photos.presentation.albums.model.GifSystemAlbum
import mega.privacy.android.feature.photos.presentation.albums.model.RawSystemAlbum
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.qualifier.DefaultDispatcher
import mega.privacy.android.domain.usecase.GetBusinessStatusUseCase
import mega.privacy.android.domain.usecase.IsHiddenNodesOnboardedUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowVideosSettingUseCase
import mega.privacy.android.domain.usecase.MonitorVideoEditorTooltipShownUseCase
import mega.privacy.android.domain.usecase.SetVideoEditorTooltipShownUseCase
import mega.privacy.android.domain.usecase.UpdateNodeSensitiveUseCase
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.favourites.AddFavouritesUseCase
import mega.privacy.android.domain.usecase.favourites.IsAvailableOfflineUseCase
import mega.privacy.android.domain.usecase.favourites.RemoveFavouritesUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.file.CheckFileUriUseCase
import mega.privacy.android.domain.usecase.filelink.GetPublicNodeFromSerializedDataUseCase
import mega.privacy.android.domain.usecase.folderlink.GetPublicChildNodeFromIdUseCase
import mega.privacy.android.domain.usecase.imagepreview.ClearImageResultUseCase
import mega.privacy.android.domain.usecase.imagepreview.GetImageFromFileUseCase
import mega.privacy.android.domain.usecase.imagepreview.IsEditableImageUseCase
import mega.privacy.android.domain.usecase.imagepreview.IsEditableVideoUseCase
import mega.privacy.android.domain.usecase.imagepreview.MonitorImageResultUseCase
import mega.privacy.android.domain.usecase.imagepreview.mapper.OfflineFileInformationToImageNodeMapper
import mega.privacy.android.domain.usecase.login.IsUserLoggedInUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.node.AddImageTypeUseCase
import mega.privacy.android.domain.usecase.node.CheckChatNodesNameCollisionAndCopyUseCase
import mega.privacy.android.domain.usecase.node.CheckNodesNameCollisionWithActionUseCase
import mega.privacy.android.domain.usecase.node.DeleteNodesUseCase
import mega.privacy.android.domain.usecase.node.DisableExportNodesUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInBackupsUseCase
import mega.privacy.android.domain.usecase.node.MoveNodesToRubbishUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.node.namecollision.GetNodeNameCollisionRenameNameUseCase
import mega.privacy.android.domain.usecase.offline.MonitorOfflineNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.offline.RemoveOfflineNodeUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.shares.GetNodeAccessPermission
import mega.privacy.android.feature.photos.model.TimelinePhotosSource
import mega.privacy.android.shared.nodes.dialog.removelink.RemovePublicLinkResultMapper
import mega.privacy.android.shared.resources.R as sharedR
import nz.mega.sdk.MegaNode
import timber.log.Timber
import java.io.File
import javax.inject.Inject

/**
 * ViewModel for business logic regarding the image preview.
 */
@HiltViewModel
class ImagePreviewViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val imageNodeFetchers: Map<@JvmSuppressWildcards ImagePreviewFetcherSource, @JvmSuppressWildcards ImageNodeFetcher>,
    private val imagePreviewMenuMap: Map<@JvmSuppressWildcards ImagePreviewMenuSource, @JvmSuppressWildcards ImagePreviewMenu>,
    private val addImageTypeUseCase: AddImageTypeUseCase,
    private val monitorImageResultUseCase: MonitorImageResultUseCase,
    private val getImageFromFileUseCase: GetImageFromFileUseCase,
    private val checkChatNodesNameCollisionAndCopyUseCase: CheckChatNodesNameCollisionAndCopyUseCase,
    private val checkNodesNameCollisionWithActionUseCase: CheckNodesNameCollisionWithActionUseCase,
    private val addFavouritesUseCase: AddFavouritesUseCase,
    private val removeFavouritesUseCase: RemoveFavouritesUseCase,
    private val removeOfflineNodeUseCase: RemoveOfflineNodeUseCase,
    private val monitorOfflineNodeUpdatesUseCase: MonitorOfflineNodeUpdatesUseCase,
    private val isAvailableOfflineUseCase: IsAvailableOfflineUseCase,
    private val disableExportNodesUseCase: DisableExportNodesUseCase,
    private val removePublicLinkResultMapper: RemovePublicLinkResultMapper,
    private val checkUri: CheckFileUriUseCase,
    private val moveNodesToRubbishUseCase: MoveNodesToRubbishUseCase,
    private val nodeMoveRequestMessageMapper: NodeMoveRequestMessageMapper,
    private val getPublicChildNodeFromIdUseCase: GetPublicChildNodeFromIdUseCase,
    private val getPublicNodeFromSerializedDataUseCase: GetPublicNodeFromSerializedDataUseCase,
    private val deleteNodesUseCase: DeleteNodesUseCase,
    private val updateNodeSensitiveUseCase: UpdateNodeSensitiveUseCase,
    private val imagePreviewVideoLauncher: ImagePreviewVideoLauncher,
    private val monitorAccountDetailUseCase: MonitorAccountDetailUseCase,
    private val isHiddenNodesOnboardedUseCase: IsHiddenNodesOnboardedUseCase,
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase,
    private val clearImageResultUseCase: ClearImageResultUseCase,
    private val getBusinessStatusUseCase: GetBusinessStatusUseCase,
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    private val getNodeNameCollisionRenameNameUseCase: GetNodeNameCollisionRenameNameUseCase,
    private val getNodeAccessPermission: GetNodeAccessPermission,
    private val isNodeInBackupsUseCase: IsNodeInBackupsUseCase,
    private val getNodeByHandle: GetNodeByHandle,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val monitorSlideshowVideosSettingUseCase: MonitorSlideshowVideosSettingUseCase,
    private val isEditableImageUseCase: IsEditableImageUseCase,
    private val isEditableVideoUseCase: IsEditableVideoUseCase,
    private val largeBundleHolder: LargeBundleHolder,
    private val isUserLoggedInUseCase: IsUserLoggedInUseCase,
    private val monitorVideoEditorTooltipShownUseCase: MonitorVideoEditorTooltipShownUseCase,
    private val setVideoEditorTooltipShownUseCase: SetVideoEditorTooltipShownUseCase,
    private val monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase,
    private val timelineImagePreviewManager: TimelineImagePreviewManager,
    private val systemAlbums: Set<@JvmSuppressWildcards SystemAlbum>,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    private val imagePreviewFetcherSource: ImagePreviewFetcherSource
        get() = savedStateHandle[IMAGE_NODE_FETCHER_SOURCE] ?: ImagePreviewFetcherSource.TIMELINE

    private suspend fun loadParams(): Bundle {
        val key = savedStateHandle.get<String>(FETCHER_PARAMS) ?: return Bundle()
        return largeBundleHolder.get(key) ?: Bundle()
    }

    private inline fun <reified T : Enum<T>> Bundle.readEnum(key: String): T? =
        getString(key)?.let { runCatching { enumValueOf<T>(it) }.getOrNull() }

    private val currentImageNodeIdValue: Long
        get() = savedStateHandle[PARAMS_CURRENT_IMAGE_NODE_ID_VALUE] ?: 0L

    private val currentImageNodeIndexValue: Int
        get() = savedStateHandle[PARAMS_CURRENT_IMAGE_NODE_INDEX] ?: 0

    private val currentImageNodeTotalCountValue: Int
        get() = savedStateHandle[PARAMS_CURRENT_IMAGE_NODE_TOTAL_COUNT] ?: 0

    private val anchorThumbnailPath: String?
        get() = savedStateHandle[PARAMS_ANCHOR_THUMBNAIL_PATH]

    private val imagePreviewMenuSource: ImagePreviewMenuSource
        get() = savedStateHandle[IMAGE_PREVIEW_MENU_OPTIONS] ?: ImagePreviewMenuSource.TIMELINE

    private val isFromFolderLink = savedStateHandle[IMAGE_PREVIEW_IS_FOREIGN] ?: false

    private val imageNodesOffline: MutableMap<NodeId, Boolean> = mutableMapOf()

    private var anchorImageNode: ImageNode? = null
    private var anchorPageIndex: Int = -1

    private var pagedSystemAlbum: SystemAlbum? = null

    private var pagedAlbumHidesSensitive: Boolean = false

    private val _state = MutableStateFlow(
        ImagePreviewState(
            anchorImageNodeId = currentImageNodeIdValue.takeIf { it != 0L },
            anchorImagePath = anchorThumbnailPath?.let { "$FILE_SCHEME$it" },
        )
    )

    internal val state: StateFlow<ImagePreviewState> = _state

    private val menu: ImagePreviewMenu?
        get() = imagePreviewMenuMap[imagePreviewMenuSource]

    init {
        monitorConnectivity()
        viewModelScope.launch(defaultDispatcher) {
            handleInitFlow()
            monitorOfflineNodeUpdates()
        }
        loadLinkAndLoginState()
        monitorVideoEditorTooltip()
        loadToolbarRevampState()
    }

    /**
     * The revamped bars show only for the sources of the user's own nodes. The Rubbish bin, link,
     * chat, offline, version and external file previews keep the current top bar and bottom bar,
     * because the design does not change them.
     */
    private fun loadToolbarRevampState() {
        if (imagePreviewMenuSource !in TOOLBAR_REVAMP_MENU_SOURCES) return
        viewModelScope.launch {
            val isEnabled = runCatching {
                getFeatureFlagValueUseCase(ApiFeatures.MediaPreviewFloatingToolbar)
            }.onFailure { Timber.e(it) }.getOrDefault(false)
            _state.update { it.copy(isToolbarRevampEnabled = isEnabled) }
        }
    }

    private fun monitorVideoEditorTooltip() {
        viewModelScope.launch {
            monitorVideoEditorTooltipShownUseCase()
                .catch { Timber.e(it) }
                .collectLatest { isShown ->
                    _state.update { it.copy(showVideoEditorTooltip = !isShown) }
                }
        }
    }

    fun onVideoEditorTooltipDismissed() {
        viewModelScope.launch {
            runCatching { setVideoEditorTooltipShownUseCase() }
                .onFailure { Timber.e(it) }
        }
    }

    private fun loadLinkAndLoginState() {
        viewModelScope.launch {
            val isFromLink = imagePreviewFetcherSource == ImagePreviewFetcherSource.FILE_LINK
                    || imagePreviewFetcherSource == ImagePreviewFetcherSource.FOLDER_LINK
                    || imagePreviewFetcherSource == ImagePreviewFetcherSource.FOLDER_LINK_MEDIA_DISCOVERY
                    || imagePreviewFetcherSource == ImagePreviewFetcherSource.ALBUM_SHARING
                    || imagePreviewFetcherSource == ImagePreviewFetcherSource.PUBLIC_FILE
            val isLoggedIn = runCatching { isUserLoggedInUseCase() }.getOrDefault(false)
            val isFromOffline = imagePreviewFetcherSource == ImagePreviewFetcherSource.OFFLINE
            _state.update {
                it.copy(
                    isFromLink = isFromLink,
                    isLoggedIn = isLoggedIn,
                    isFromOffline = isFromOffline,
                )
            }
        }
    }

    private fun monitorConnectivity() {
        viewModelScope.launch {
            monitorConnectivityUseCase()
                .catch { Timber.e(it) }
                .collectLatest { isOnline -> _state.update { it.copy(isOnline = isOnline) } }
        }
    }

    private suspend fun handleInitFlow() {
        val systemAlbum = getSystemAlbumToPage()
        when {
            imagePreviewFetcherSource == ImagePreviewFetcherSource.TIMELINE ->
                handlePaginatedTimelineFlow()

            systemAlbum != null -> handlePaginatedAlbumFlow(systemAlbum)
            else -> handleFullImageNodesFlow()
        }
    }

    /**
     * A system album (GIFs, RAW, Favourites) is paged, because the full list of a system album
     * comes from a search of every media node of the account. A user album keeps the full list.
     */
    private suspend fun getSystemAlbumToPage(): SystemAlbum? {
        if (imagePreviewFetcherSource != ImagePreviewFetcherSource.ALBUM_CONTENT) return null
        return when (loadParams().serializable<AlbumType>(AlbumContentImageNodeFetcher.ALBUM_TYPE)) {
            AlbumType.Gif -> systemAlbums.firstOrNull { it is GifSystemAlbum }
            AlbumType.Raw -> systemAlbums.firstOrNull { it is RawSystemAlbum }
            AlbumType.Favourite -> systemAlbums.firstOrNull { it is FavouriteSystemAlbum }
            else -> null
        }
    }

    private suspend fun handleFullImageNodesFlow() {
        val imageFetcher = imageNodeFetchers[imagePreviewFetcherSource] ?: return
        val params = loadParams()
        combine(
            monitorShowHiddenItemsUseCase(),
            monitorAccountDetailUseCase(),
            flowOf(isHiddenNodesOnboardedUseCase()),
            imageFetcher.monitorImageNodes(params),
        ) { showHiddenItems, accountDetail, isHiddenNodesOnboarded, imageNodes ->

            val accountType = accountDetail.levelDetail?.accountType
            val businessStatus =
                if (accountType?.isBusinessAccount == true) {
                    getBusinessStatusUseCase()
                } else null

            val isBusinessAccountExpired = businessStatus == BusinessAccountStatus.Expired

            val filteredImageNodes = filterNonSensitiveNodes(
                imageNodes = imageNodes,
                showHiddenItems = showHiddenItems,
                isPaid = accountType?.isPaid,
                isBusinessAccountExpired = isBusinessAccountExpired,
            ).distinctBy { it.id }
            val (currentImageNodeIndex, currentImageNode) = findCurrentImageNode(
                filteredImageNodes
            )
            val isCurrentImageNodeAvailableOffline =
                currentImageNode?.isAvailableOffline ?: false

            _state.update {
                it.copy(
                    isInitialized = true,
                    imageNodes = filteredImageNodes,
                    currentImageNodeIndex = currentImageNodeIndex,
                    currentImageNode = currentImageNode,
                    isCurrentImageNodeAvailableOffline = isCurrentImageNodeAvailableOffline,
                    accountType = accountType,
                    isBusinessAccountExpired = isBusinessAccountExpired,
                    isHiddenNodesOnboarded = isHiddenNodesOnboarded
                )
            }
        }.catch { Timber.e(it) }
            .launchIn(viewModelScope)
    }

    private suspend fun handlePaginatedTimelineFlow() {
        previewAnchor()
        loadTimelineOrdering()
    }

    private suspend fun previewAnchor() {
        val total = currentImageNodeTotalCountValue
        if (total <= 0) return
        val anchor = timelineImagePreviewManager.getImageNode(NodeId(currentImageNodeIdValue))
            ?: return
        val index = currentImageNodeIndexValue.coerceIn(0, total - 1)
        anchorImageNode = anchor
        anchorPageIndex = index
        _state.update {
            it.copy(
                isInitialized = true,
                totalImageCount = total,
                currentImageNodeIndex = index,
                currentImageNode = anchor,
                isCurrentImageNodeAvailableOffline = anchor.isAvailableOffline,
            )
        }
    }

    /**
     * Resolves account/sensitivity state and the total media count (which switches the pager into
     * paginated mode), then positions it on the anchor, correcting the index if the tapped node moved.
     */
    private suspend fun loadTimelineOrdering() {
        val params = loadParams()
        val showHiddenItems = monitorShowHiddenItemsUseCase().firstOrNull() ?: false
        val hiddenNodesEnabled = monitorHiddenNodesEnabledUseCase().firstOrNull() ?: false
        val accountType = monitorAccountDetailUseCase().firstOrNull()?.levelDetail?.accountType
        val isBusinessAccountExpired = accountType?.isBusinessAccount == true &&
                getBusinessStatusUseCase() == BusinessAccountStatus.Expired
        val isHiddenNodesOnboarded = isHiddenNodesOnboardedUseCase()

        val total = timelineImagePreviewManager.initialize(
            sortOrder = params.readEnum<SortOrder>(TimelineImageNodeFetcher.TIMELINE_SORT_ORDER)
                ?: (params.readEnum<Sort>(TimelineImageNodeFetcher.TIMELINE_SORT_TYPE)
                    ?: Sort.NEWEST).toSortOrder(),
            mediaType = params.readEnum<FilterMediaType>(TimelineImageNodeFetcher.TIMELINE_FILTER_TYPE)
                ?: FilterMediaType.ALL_MEDIA,
            source = params.readEnum<TimelinePhotosSource>(TimelineImageNodeFetcher.TIMELINE_MEDIA_SOURCE)
                ?: TimelinePhotosSource.ALL_PHOTOS,
            hideSensitive = hiddenNodesEnabled && !showHiddenItems,
            knownTotal = currentImageNodeTotalCountValue,
        )

        showPagedOrdering(
            total = total,
            accountType = accountType,
            isBusinessAccountExpired = isBusinessAccountExpired,
            isHiddenNodesOnboarded = isHiddenNodesOnboarded,
        )
    }

    private suspend fun handlePaginatedAlbumFlow(systemAlbum: SystemAlbum) {
        pagedSystemAlbum = systemAlbum
        previewAnchor()
        loadAlbumOrdering(systemAlbum)
    }

    private suspend fun loadAlbumOrdering(systemAlbum: SystemAlbum) {
        val params = loadParams()
        val showHiddenItems = monitorShowHiddenItemsUseCase().firstOrNull() ?: false
        val hiddenNodesEnabled = monitorHiddenNodesEnabledUseCase().firstOrNull() ?: false
        val accountType = monitorAccountDetailUseCase().firstOrNull()?.levelDetail?.accountType
        val isBusinessAccountExpired = accountType?.isBusinessAccount == true &&
                getBusinessStatusUseCase() == BusinessAccountStatus.Expired
        val isHiddenNodesOnboarded = isHiddenNodesOnboardedUseCase()
        // The album grid hides sensitive photos with these rules. The viewer must use the same
        // rules, so that each index points at the same photo as in the grid.
        pagedAlbumHidesSensitive = !(showHiddenItems && hiddenNodesEnabled) &&
                accountType?.isPaid == true && !isBusinessAccountExpired

        val total = timelineImagePreviewManager.initializeAlbum(
            filter = systemAlbum.mediaTimelineFilter.copy(
                sensitivity = if (pagedAlbumHidesSensitive) {
                    MediaTimelineFilter.Sensitivity.HideSensitive
                } else {
                    MediaTimelineFilter.Sensitivity.ShowAll
                }
            ),
            sortOrder = (params.readEnum<Sort>(AlbumContentImageNodeFetcher.ALBUM_SORT_TYPE)
                ?: Sort.NEWEST).toSortOrder(),
        )

        showPagedOrdering(
            total = total,
            accountType = accountType,
            isBusinessAccountExpired = isBusinessAccountExpired,
            isHiddenNodesOnboarded = isHiddenNodesOnboarded,
        )
    }

    /**
     * Shows the paged ordering: the total count switches the pager into paginated mode, then the
     * pager is positioned on the anchor, with the index corrected if the tapped node moved.
     */
    private suspend fun showPagedOrdering(
        total: Int,
        accountType: AccountType?,
        isBusinessAccountExpired: Boolean,
        isHiddenNodesOnboarded: Boolean,
    ) {
        _state.update { state ->
            state.copy(
                isInitialized = true,
                totalImageCount = if (total > 0) total else state.totalImageCount,
                accountType = accountType,
                isBusinessAccountExpired = isBusinessAccountExpired,
                isHiddenNodesOnboarded = isHiddenNodesOnboarded,
            )
        }
        if (total <= 0) return
        if (anchorImageNode != null) return

        val anchorIndex = currentImageNodeIndexValue.coerceIn(0, total - 1)
        val resolvedIndex = timelineImagePreviewManager
            .indexOfImageNode(anchorIndex, NodeId(currentImageNodeIdValue))
        val anchorNode = timelineImagePreviewManager.getImageNodeAtIndex(resolvedIndex) ?: return
        _state.update { state ->
            state.copy(
                currentImageNodeIndex = resolvedIndex,
                currentImageNode = anchorNode,
                isCurrentImageNodeAvailableOffline = anchorNode.isAvailableOffline,
            )
        }
    }

    /**
     * Resolves the [ImageNode] for the pager page at [index]: the anchor is served from the node
     * already resolved by id in [previewAnchor] (so its image loads without waiting on the ordering),
     * other pages come from the timeline manager, and the fully-held list backs the non-paginated mode.
     */
    suspend fun resolveImageNode(index: Int): ImageNode? {
        if (!_state.value.isPaginated) return _state.value.imageNodes.getOrNull(index)
        if (index == anchorPageIndex) anchorImageNode?.let { return it }
        return timelineImagePreviewManager.getImageNodeAtIndex(index)
    }

    /**
     * Reacts to the pager settling on [index]: updates the current index and resolves that page's
     * node for the chrome (bottom bar, menu, offline state).
     */
    fun onPageChanged(index: Int) {
        setCurrentImageNodeIndex(index)
        viewModelScope.launch(defaultDispatcher) {
            val node = resolveImageNode(index) ?: return@launch
            if (_state.value.currentImageNodeIndex != index) return@launch
            setCurrentImageNode(node)
            setCurrentImageNodeAvailableOffline(node)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun monitorOfflineNodeUpdates() {
        monitorOfflineNodeUpdatesUseCase()
            .catch { Timber.e(it) }
            .mapLatest { offlineList ->
                Timber.d("IP monitorOfflineNodeUpdates: ${offlineList.size} offline nodes")
                _state.value.currentImageNode?.let { currentImageNode ->
                    val handle = currentImageNode.id.longValue.toString()
                    val index = offlineList.indexOfFirst { handle == it.handle }
                    val isAvailableOffline = index != -1 && isAvailableOffline(currentImageNode)

                    imageNodesOffline[currentImageNode.id] = isAvailableOffline
                    _state.update {
                        it.copy(
                            isCurrentImageNodeAvailableOffline = isAvailableOffline
                        )
                    }
                }
            }
            .launchIn(viewModelScope)
    }

    /**
     * Sets isHiddenNodesOnboarded to true
     */
    fun setHiddenNodesOnboarded() {
        _state.update {
            it.copy(isHiddenNodesOnboarded = true)
        }
    }

    private fun findCurrentImageNode(imageNodes: List<ImageNode>): Pair<Int, ImageNode?> {
        val currentImageNodeIdValue = if (_state.value.isInitialized) {
            _state.value.currentImageNode?.id?.longValue ?: currentImageNodeIdValue
        } else {
            currentImageNodeIdValue
        }
        val index = imageNodes.indexOfFirst { currentImageNodeIdValue == it.id.longValue }

        if (index != -1) {
            return index to imageNodes[index]
        }

        // If the image node is not found, calculate the target index based on the current state
        val currentImageNodeIndex = _state.value.currentImageNodeIndex
        val targetImageNodeIndex =
            if (currentImageNodeIndex > imageNodes.lastIndex) imageNodes.lastIndex else currentImageNodeIndex

        return targetImageNodeIndex to imageNodes.getOrNull(targetImageNodeIndex)
    }

    suspend fun filterNonSensitiveNodes(
        imageNodes: List<ImageNode>,
        showHiddenItems: Boolean?,
        isPaid: Boolean?,
        isBusinessAccountExpired: Boolean,
    ) = withContext(defaultDispatcher) {
        showHiddenItems ?: return@withContext imageNodes
        isPaid ?: return@withContext imageNodes

        val isRubbishBin = imagePreviewFetcherSource == ImagePreviewFetcherSource.RUBBISH_BIN ||
                imagePreviewMenuSource == ImagePreviewMenuSource.RUBBISH_BIN
        return@withContext if (showHiddenItems || !isPaid || isRubbishBin || isBusinessAccountExpired) {
            imageNodes
        } else {
            imageNodes.filter { !it.isMarkedSensitive && !it.isSensitiveInherited }
        }
    }

    suspend fun isInfoMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isInfoMenuVisible(imageNode) ?: false
    }

    suspend fun isSlideshowMenuVisible(imageNode: ImageNode): Boolean {
        val menu = menu ?: return false
        if (_state.value.pageCount <= 1) return false
        // The slideshow leaves out a video in a format that the player does not support, so the
        // menu must not offer to start the slideshow on such a video.
        val isSupportedVideo = (imageNode.type as? VideoFileTypeInfo)?.isSupported == true
        return menu.isSlideshowMenuVisible(imageNode) ||
                (isSupportedVideo && menu.isSlideshowSupported && isSlideshowVideoIncluded())
    }

    /**
     * Returns true when the slideshow includes videos: the slideshow videos setting is on and
     * [ApiFeatures.SlideshowVideoPlayback] is enabled. A videos setting that the user never set
     * counts as on. Returns false if reading either value fails. The slideshow can start on a
     * video only when this function returns true.
     */
    private suspend fun isSlideshowVideoIncluded(): Boolean = runCatching {
        monitorSlideshowVideosSettingUseCase().first() != false
                && getFeatureFlagValueUseCase(ApiFeatures.SlideshowVideoPlayback)
    }.onFailure { Timber.e(it) }.getOrDefault(false)

    suspend fun isFavouriteMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isFavouriteMenuVisible(imageNode) ?: false
    }

    suspend fun isLabelMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isLabelMenuVisible(imageNode) ?: false
    }

    suspend fun isDisputeMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isDisputeMenuVisible(imageNode) ?: false
    }

    suspend fun isOpenWithMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isOpenWithMenuVisible(imageNode) ?: false
    }

    suspend fun isForwardMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isForwardMenuVisible(imageNode) ?: false
    }

    suspend fun isSaveToDeviceMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isSaveToDeviceMenuVisible(imageNode) ?: false
    }

    suspend fun isImportMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isImportMenuVisible(imageNode) ?: false
    }

    suspend fun isGetLinkMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isGetLinkMenuVisible(imageNode) ?: false
    }

    suspend fun isSendToChatMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isSendToChatMenuVisible(imageNode) ?: false && state.value.isOnline
    }

    suspend fun isShareMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isShareMenuVisible(imageNode) == true
    }

    suspend fun isShareMenuVisibleInToolbar(imageNode: ImageNode): Boolean {
        return menu?.isShareMenuVisible(imageNode) == true
                && imagePreviewMenuSource == ImagePreviewMenuSource.PUBLIC_FILE
    }

    suspend fun isRenameMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isRenameMenuVisible(imageNode) ?: false
    }

    suspend fun isHideMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isHideMenuVisible(imageNode) ?: false
    }

    suspend fun isUnhideMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isUnhideMenuVisible(imageNode) ?: false
    }

    suspend fun isNodeInBackups(imageNode: ImageNode): Boolean {
        return runCatching { isNodeInBackupsUseCase(imageNode.id.longValue) }
            .onFailure { Timber.e(it, "Failed to check if node is in backups") }
            .getOrDefault(false)
    }

    // When ImageNode from ShareItems, then we always hide the hidden menus (Hide/Unhide) in Bottom Sheet
    fun forceHideHiddenMenus(): Boolean {
        return imagePreviewMenuSource == ImagePreviewMenuSource.SHARED_ITEMS
                || imagePreviewMenuSource == ImagePreviewMenuSource.LINKS
    }

    suspend fun isMoveMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isMoveMenuVisible(imageNode) ?: false
    }

    suspend fun isCopyMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isCopyMenuVisible(imageNode) ?: false
    }

    suspend fun isRestoreMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isRestoreMenuVisible(imageNode) ?: false
    }

    suspend fun isRemoveMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isRemoveMenuVisible(imageNode) ?: false
    }

    suspend fun isAvailableOfflineMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isAvailableOfflineMenuVisible(imageNode) ?: false
    }

    suspend fun isRemoveOfflineMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isRemoveOfflineMenuVisible(imageNode) ?: false
    }

    suspend fun isMoreMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isMoreMenuVisible(imageNode) ?: false
    }

    suspend fun isMoveToRubbishBinMenuVisible(imageNode: ImageNode): Boolean {
        return menu?.isMoveToRubbishBinMenuVisible(imageNode) ?: false
    }

    fun isAddToAlbumMenuVisible(imageNode: ImageNode): Boolean {
        return (savedStateHandle[IMAGE_PREVIEW_ADD_TO_ALBUM] ?: false) &&
                (imageNode.type is ImageFileTypeInfo || imageNode.type is VideoFileTypeInfo)
    }

    suspend fun isPhotoEditorMenuVisible(imageNode: ImageNode): Boolean {
        val hasWritePermission = runCatching {
            getNodeAccessPermission(imageNode.id) in setOf(
                AccessPermission.READWRITE,
                AccessPermission.FULL,
                AccessPermission.OWNER
            )
        }.getOrDefault(false)
        val isValidSource = imagePreviewFetcherSource in setOf(
            ImagePreviewFetcherSource.DEFAULT,
            ImagePreviewFetcherSource.TIMELINE,
            ImagePreviewFetcherSource.ALBUM_CONTENT,
            ImagePreviewFetcherSource.MEDIA_DISCOVERY,
            ImagePreviewFetcherSource.CLOUD_DRIVE,
            ImagePreviewFetcherSource.FAVOURITE,
            ImagePreviewFetcherSource.SHARED_ITEMS,
            ImagePreviewFetcherSource.RECENTS_BUCKET,
        )
        val isSupportedImage = runCatching {
            isEditableImageUseCase(imageNode.type)
        }.getOrDefault(false)
        val isSupportedVideo = runCatching {
            isEditableVideoUseCase(imageNode.type)
        }.getOrDefault(false)
        val isNotInBackups = !isNodeInBackups(imageNode)
        return _state.value.isOnline && isValidSource && hasWritePermission && isNotInBackups &&
                (isSupportedImage || isSupportedVideo)
    }

    suspend fun monitorImageResult(imageNode: ImageNode): Flow<ImageResult> {
        return when {
            imageNode.serializedData?.contains("local") == true -> flow {
                val file = File(imageNode.previewPath ?: return@flow)
                emit(getImageFromFileUseCase(file))
            }

            imageNode.serializedData == OfflineFileInformationToImageNodeMapper.OFFLINE_SERIALIZED_DATA_FLAG -> flow {
                val file = File(imageNode.fullSizePath ?: return@flow)
                emit(getImageFromFileUseCase(file))
            }

            else -> monitorImageResultUseCase(
                imageNode = imageNode,
                skipThumbnail = imagePreviewFetcherSource == ImagePreviewFetcherSource.TIMELINE,
            )
        }.catch { Timber.e("Failed to load image: $it") }
    }

    fun switchFullScreenMode() {
        val inFullScreenMode = _state.value.inFullScreenMode
        _state.update {
            it.copy(
                inFullScreenMode = !inFullScreenMode,
            )
        }
    }

    fun setFullScreenMode(
        isFullScreenMode: Boolean,
    ) {
        _state.update {
            it.copy(
                inFullScreenMode = isFullScreenMode,
            )
        }
    }

    fun setCurrentImageNodeIndex(currentImageNodeIndex: Int) {
        _state.update {
            it.copy(
                currentImageNodeIndex = currentImageNodeIndex,
            )
        }
    }

    fun setCurrentImageNode(currentImageNode: ImageNode) {
        _state.update {
            it.copy(
                currentImageNode = currentImageNode,
            )
        }
    }

    fun setResultMessage(message: String) =
        _state.update { it.copy(resultMessage = message) }

    fun clearResultMessage() = _state.update { it.copy(resultMessage = "") }

    private fun setCopyMoveException(throwable: Throwable) {
        _state.update {
            it.copy(
                copyMoveException = throwable
            )
        }
    }

    /**
     * Check if transfers are paused.
     */
    fun executeTransfer(downloadForPreview: Boolean = false) {
        viewModelScope.launch {
            if (isInOfflineMode()) {
                _state.value.currentImageNode?.let { node ->
                    _state.update {
                        it.copy(
                            transferEvent = triggered(
                                TransferTriggerEvent.CopyOfflineNode(listOf(node.id))
                            )
                        )
                    }
                } ?: run {
                    Timber.e("Current Image node not found")
                }
            } else {
                triggerDownloadEvent(
                    imageNode = _state.value.currentImageNode,
                ) {
                    if (downloadForPreview) {
                        TransferTriggerEvent.StartDownloadForPreview(node = it, isOpenWith = false)
                    } else {
                        TransferTriggerEvent.StartDownloadNode(
                            nodes = listOf(it),
                            withStartMessage = true,
                        )
                    }
                }
            }
        }
    }

    fun favouriteNode(imageNode: ImageNode) {
        viewModelScope.launch {
            if (imageNode.isFavourite) {
                removeFavouritesUseCase(listOf(imageNode.id))
            } else {
                addFavouritesUseCase(listOf(imageNode.id))
            }
            if (pagedSystemAlbum != null) updatePagedAlbumNode(imageNode)
        }
    }

    /**
     * A paged album does not monitor node updates, so the change of [imageNode] must be applied
     * here: the Favourites album removes a node that is not a favourite any more, and the other
     * albums show the new state of the node.
     */
    private suspend fun updatePagedAlbumNode(imageNode: ImageNode) {
        if (pagedSystemAlbum is FavouriteSystemAlbum && imageNode.isFavourite) {
            removeTimelineImageNode(imageNode.id)
            return
        }
        val updatedNode = timelineImagePreviewManager.getImageNode(imageNode.id) ?: return
        if (anchorImageNode?.id == updatedNode.id) anchorImageNode = updatedNode
        if (_state.value.currentImageNode?.id == updatedNode.id) {
            setCurrentImageNode(updatedNode)
        }
    }

    fun setNodeAvailableOffline(
        setOffline: Boolean,
        imageNode: ImageNode,
    ) {
        viewModelScope.launch {
            if (setOffline) {
                triggerDownloadEvent(
                    imageNode,
                ) {
                    TransferTriggerEvent.StartDownloadForOffline(
                        node = it,
                        withStartMessage = true,
                    )
                }
            } else {
                removeOfflineNodeUseCase(imageNode.id)
            }
        }
    }

    private suspend fun triggerDownloadEvent(
        imageNode: ImageNode?,
        eventBuilder: (TypedNode) -> TransferTriggerEvent,
    ) {
        imageNode?.let { node ->
            //addImageTypeUseCase is not adding chat or link types, so we need to do it here for now
            // chat nodes are not using this screen for now
            when {
                isFromFolderLink -> getPublicChildNodeFromIdUseCase(node.id)

                imagePreviewMenuSource in listOf(
                    ImagePreviewMenuSource.ALBUM_SHARING,
                    ImagePreviewMenuSource.PUBLIC_FILE,
                    ImagePreviewMenuSource.CHAT
                ) -> node.serializedData?.let { getPublicNodeFromSerializedDataUseCase(it) }

                else -> addImageTypeUseCase(node)
            }
        }?.let { typedNode ->
            val event = eventBuilder(typedNode)
            _state.update {
                it.copy(
                    transferEvent = triggered(event)
                )
            }
        } ?: run {
            Timber.e("Current Image node not found")
        }
    }

    /**
     * Resolve the underlying [MegaNode] for an [imageNode]. Prefers the cached
     * `serializedData`; falls back to a handle lookup when the serialized blob is
     * missing or fails to deserialize.
     */
    @Suppress("DEPRECATION")
    suspend fun resolveMegaNode(imageNode: ImageNode): MegaNode? =
        imageNode.serializedData?.let { MegaNode.unserialize(it) }
            ?: getNodeByHandle(imageNode.id.longValue)

    /**
     * Consume transfer event
     */
    fun consumeTransferEvent() {
        _state.update {
            it.copy(transferEvent = consumed())
        }
    }

    /**
     * Move node to the new parent node.
     * @param
     * @param moveHandle        Node handle to move.
     * @param toHandle          Parent handle in which the node will be moved.
     */
    fun moveNode(context: Context, moveHandle: Long, toHandle: Long) {
        viewModelScope.launch {
            runCatching {
                checkNodesNameCollisionWithActionUseCase(
                    nodes = mapOf(moveHandle to toHandle),
                    type = NodeNameCollisionType.MOVE,
                )
            }.onSuccess { result ->
                result.firstNodeCollisionOrNull?.let { item ->
                    _state.update {
                        it.copy(nameCollision = item)
                    }
                }

                result.moveRequestResult?.let {
                    setResultMessage(
                        context.getString(
                            if (it.isSuccess)
                                sharedR.string.node_moved_success_message
                            else
                                R.string.context_no_moved
                        )
                    )
                }
            }.onFailure {
                Timber.d("Move node failure: $it")
                setCopyMoveException(it)
            }
        }
    }

    /**
     * Copy node to the new parent node.
     *
     * @param context           Context
     * @param copyHandle        Node handle to copy
     * @param toHandle          Parent handle in which the node will be copied
     */
    fun copyNode(context: Context, copyHandle: Long, toHandle: Long) {
        viewModelScope.launch {
            runCatching {
                checkNodesNameCollisionWithActionUseCase(
                    nodes = mapOf(copyHandle to toHandle),
                    type = NodeNameCollisionType.COPY,
                )
            }.onSuccess { result ->
                result.firstNodeCollisionOrNull?.let { item ->
                    _state.update {
                        it.copy(nameCollision = item)
                    }
                }

                result.moveRequestResult?.let {
                    setResultMessage(
                        context.getString(
                            if (it.isSuccess)
                                R.string.context_correctly_copied
                            else
                                R.string.context_no_copied
                        )
                    )
                }
            }.onFailure {
                Timber.e("Error not copied $it")
                setCopyMoveException(it)
            }
        }
    }


    /**
     * Import/copy node to the new parent node
     */
    fun importNode(context: Context, importHandle: Long, toHandle: Long) {
        when (imagePreviewFetcherSource) {
            ImagePreviewFetcherSource.CHAT -> {
                (_state.value.currentImageNode as? ChatImageFile)?.let {
                    importChatNode(
                        context = context,
                        chatId = it.chatId,
                        messageId = it.messageId,
                        newParentHandle = toHandle
                    )
                }
            }

            else -> {
                copyNode(
                    context = context,
                    copyHandle = importHandle,
                    toHandle = toHandle,
                )
            }
        }
    }

    /**
     * Import/copy chat node to the new parent node
     *
     * @param context           Context
     * @param chatId            Chat id
     * @param messageId         Message id
     * @param newParentHandle   Parent handle in which the node will be copied
     */
    fun importChatNode(
        context: Context,
        chatId: Long,
        messageId: Long,
        newParentHandle: Long,
    ) {
        viewModelScope.launch {
            runCatching {
                checkChatNodesNameCollisionAndCopyUseCase(
                    chatId = chatId,
                    messageIds = listOf(messageId),
                    newNodeParent = NodeId(newParentHandle),
                )
            }.onSuccess { result ->
                result.firstChatNodeCollisionOrNull?.let { item ->
                    _state.update {
                        it.copy(nameCollision = item)
                    }
                }
                result.moveRequestResult?.let {
                    setResultMessage(
                        context.getString(
                            if (it.isSuccess)
                                R.string.context_correctly_copied
                            else
                                R.string.context_no_copied
                        )
                    )
                }
            }.onFailure {
                Timber.e("Error not copied $it")
                setCopyMoveException(it)
            }
        }
    }


    /**
     * Consume name collision after handling it
     */
    fun onNameCollisionConsumed() {
        _state.update {
            it.copy(nameCollision = null)
        }
    }

    fun setCurrentImageNodeAvailableOffline(imageNode: ImageNode) {
        viewModelScope.launch {
            val isAvailableOffline = if (imageNodesOffline[imageNode.id] != null) {
                imageNodesOffline[imageNode.id] ?: false
            } else {
                isAvailableOffline(imageNode)
            }
            imageNodesOffline[imageNode.id] = isAvailableOffline
            _state.update {
                it.copy(
                    isCurrentImageNodeAvailableOffline = isAvailableOffline
                )
            }
        }
    }

    suspend fun isAvailableOffline(imageNode: ImageNode): Boolean {
        return runCatching {
            val typedNode = addImageTypeUseCase(imageNode)
            isAvailableOfflineUseCase(typedNode)
        }.onFailure { Timber.e(it) }.getOrDefault(false)
    }

    /**
     * Disable export nodes
     *
     */
    fun disableExport(imageNode: ImageNode) {
        viewModelScope.launch {
            runCatching {
                disableExportNodesUseCase(listOf(imageNode.id))
            }.onFailure {
                Timber.e(it)
            }.onSuccess { result ->
                val message = removePublicLinkResultMapper(result)
                _state.update { state ->
                    state.copy(
                        resultMessage = message,
                    )
                }
            }
        }
    }

    suspend fun getFallbackImagePath(imageResult: ImageResult?): String? {
        return imageResult?.run {
            safeCheckUri(previewUri) ?: safeCheckUri(thumbnailUri)
        }
    }

    suspend fun getHighestResolutionImagePath(imageResult: ImageResult?): String? {
        return imageResult?.run {
            safeCheckUri(fullSizeUri) ?: safeCheckUri(previewUri) ?: safeCheckUri(thumbnailUri)
        }
    }

    suspend fun getLowestResolutionImagePath(imageResult: ImageResult?): String? {
        return imageResult?.run {
            safeCheckUri(thumbnailUri) ?: safeCheckUri(previewUri) ?: safeCheckUri(fullSizeUri)
        }
    }

    private suspend fun safeCheckUri(uriPath: String?): String? {
        return runCatching {
            checkUri(uriPath)
        }.onFailure { Timber.e(it) }.getOrNull()
    }

    /**
     * Move to rubbish
     */
    fun moveToRubbishBin(nodeId: NodeId) {
        viewModelScope.launch {
            runCatching {
                moveNodesToRubbishUseCase(listOf(nodeId.longValue))
            }.onSuccess { data ->
                setResultMessage(nodeMoveRequestMessageMapper(data))
                if (_state.value.isPaginated && data.isSuccess) {
                    removeTimelineImageNode(nodeId)
                }
            }.onFailure {
                Timber.e(it)
                setCopyMoveException(it)
            }
        }
    }

    /**
     * The paginated timeline does not monitor node updates, so a moved node must be removed here.
     */
    private suspend fun removeTimelineImageNode(nodeId: NodeId) {
        val removedIndex = timelineImagePreviewManager.removeImageNode(nodeId) ?: return
        anchorImageNode = null
        anchorPageIndex = -1
        val total = (_state.value.totalImageCount ?: 0) - 1
        val currentIndex = _state.value.currentImageNodeIndex
        val index = (if (removedIndex < currentIndex) currentIndex - 1 else currentIndex)
            .coerceIn(0, (total - 1).coerceAtLeast(0))
        val node = timelineImagePreviewManager.getImageNodeAtIndex(index)
        _state.update { state ->
            state.copy(
                totalImageCount = total,
                removedImageCount = state.removedImageCount + 1,
                currentImageNodeIndex = index,
                currentImageNode = node ?: state.currentImageNode,
                isCurrentImageNodeAvailableOffline = node?.isAvailableOffline
                    ?: state.isCurrentImageNodeAvailableOffline,
            )
        }
    }

    fun deleteNode(nodeId: NodeId) {
        viewModelScope.launch {
            runCatching {
                deleteNodesUseCase(nodes = listOf(nodeId))
            }.onSuccess {
                _state.update {
                    it.copy(showDeletedMessage = true)
                }
            }.onFailure {
                Timber.d(it)
            }
        }
    }

    fun hideDeletedMessage() {
        _state.update {
            it.copy(showDeletedMessage = false)
        }
    }

    /**
     * Hide the node (mark as sensitive)
     */
    fun hideNode(nodeId: NodeId) = viewModelScope.launch {
        runCatching {
            updateNodeSensitiveUseCase(nodeId = nodeId, isSensitive = true)
        }.onSuccess {
            if (pagedSystemAlbum != null && pagedAlbumHidesSensitive) {
                removeTimelineImageNode(nodeId)
            }
        }.onFailure {
            Timber.e(it)
        }
    }

    /**
     * Unhide the node (unmark as sensitive)
     */
    fun unhideNode(nodeId: NodeId) = viewModelScope.launch {
        runCatching {
            updateNodeSensitiveUseCase(nodeId = nodeId, isSensitive = false)
        }.onFailure { Timber.e(it) }

    }

    fun playVideo(
        activityContext: Context,
        imageNode: ImageNode,
    ) = viewModelScope.launch {
        val params = loadParams()
        val albumTitle = params.getString(AlbumContentImageNodeFetcher.ALBUM_TITLE)
        // The timeline and albums order media across folders, so the player's queue must
        // follow the browsing order rather than the video's storage folder.
        val orderedVideoHandles = when (imagePreviewFetcherSource) {
            ImagePreviewFetcherSource.TIMELINE ->
                timelineImagePreviewManager.getVideoHandlesInOrder()

            // A paged system album keeps its ordering in the manager. A user album loads as one
            // complete list, so imageNodes is the full album in browsing order.
            ImagePreviewFetcherSource.ALBUM_CONTENT ->
                if (_state.value.isPaginated) {
                    timelineImagePreviewManager.getVideoHandlesInOrder()
                } else {
                    _state.value.imageNodes
                        .filter { it.type is VideoFileTypeInfo }
                        .map { it.id.longValue }
                }

            else -> null
        }?.takeIf { it.isNotEmpty() }
            ?.let { handles ->
                if (handles.size > MAX_ORDERED_VIDEO_HANDLES) {
                    Timber.w(
                        "Ordered video queue of ${handles.size} items exceeds the intent " +
                                "extras budget — falling back to the folder-based queue"
                    )
                    null
                } else {
                    handles
                }
            }
        val mediaQueueTitle = orderedVideoHandles?.let {
            if (imagePreviewFetcherSource == ImagePreviewFetcherSource.TIMELINE) {
                context.getString(sharedR.string.media_timeline_tab_title)
            } else {
                albumTitle
            }
        }
        imagePreviewVideoLauncher.launchVideoScreen(
            context = activityContext,
            imageNode = imageNode,
            source = imagePreviewFetcherSource,
            albumTitle = albumTitle,
            albumId = params.getLong(AlbumContentImageNodeFetcher.CUSTOM_ALBUM_ID),
            publicLinkUrl = savedStateHandle[IMAGE_PREVIEW_PUBLIC_LINK_URL],
            orderedVideoHandles = orderedVideoHandles,
            mediaQueueTitle = mediaQueueTitle,
        )
    }

    fun clearImageResultCache() = clearImageResultUseCase(false)

    /**
     * Check if the current image is in offline mode when opened from offline source
     */
    fun isInOfflineMode() =
        imagePreviewFetcherSource == ImagePreviewFetcherSource.OFFLINE && !state.value.isOnline

    fun isFileLink() = imagePreviewMenuSource == ImagePreviewMenuSource.PUBLIC_FILE

    fun launchPhotoEditor(imageNode: ImageNode) {
        viewModelScope.launch {
            runCatching {
                monitorImageResult(imageNode).collectLatest {
                    val highestResolutionUri = it.fullSizeUri
                    if (it.isFullyLoaded && highestResolutionUri != null) {
                        _state.update { state ->
                            state.copy(
                                openPhotoEditorEvent = triggered(
                                    PhotoEditorRequest(
                                        imageUri = highestResolutionUri,
                                        outputFileName = photoEditorOutputFileName(imageNode),
                                    )
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * The node name comes from the cloud and can contain path separators or "..", so only its
     * last path segment is used as the name of the editor output file in the cache folder.
     */
    private fun photoEditorOutputFileName(imageNode: ImageNode): String =
        File(imageNode.name).name.takeUnless { it.isEmpty() || it == "." || it == ".." }
            ?: "${imageNode.id.longValue}.jpg"

    fun onOpenPhotoEditorEventConsumed() {
        _state.update { it.copy(openPhotoEditorEvent = consumed()) }
    }

    fun uploadCurrentEditedImage(uri: Uri) {
        viewModelScope.launch {
            val currentImageNode = _state.value.currentImageNode ?: return@launch
            val path = uri.path ?: return@launch
            val destinationId = currentImageNode.parentId
            runCatching {
                val fileCollision = FileNameCollision(
                    collisionHandle = currentImageNode.id.longValue,
                    name = currentImageNode.name,
                    size = currentImageNode.size,
                    lastModified = currentImageNode.modificationTime,
                    parentHandle = destinationId.longValue,
                    path = UriPath(path),
                    pitagTrigger = PitagTrigger.NotApplicable,
                )
                val renameName = getNodeNameCollisionRenameNameUseCase(fileCollision)
                _state.update { state ->
                    state.copy(
                        transferEvent = triggered(
                            TransferTriggerEvent.StartUpload.Files(
                                pathsAndNames = mapOf(path to renameName),
                                destinationId = destinationId,
                                specificStartMessage = context.getString(sharedR.string.photo_editor_upload_message),
                                pitagTrigger = PitagTrigger.NotApplicable,
                            )
                        )
                    )
                }
            }
        }
    }

    companion object {
        // Ceiling for passing an ordered play queue through intent extras: 10k handles is
        // ~80KB, well below the ~500KB practical binder transaction budget shared by all
        // of the intent's extras. Beyond it the player falls back to its folder-based queue.
        private const val MAX_ORDERED_VIDEO_HANDLES = 10_000

        // file:// scheme for loading a local cached path (e.g. the anchor thumbnail) with Coil.
        private const val FILE_SCHEME = "file://"

        const val IMAGE_NODE_FETCHER_SOURCE = "image_node_fetcher_source"
        const val IMAGE_PREVIEW_MENU_OPTIONS = "image_preview_menu_options"
        const val FETCHER_PARAMS = "fetcher_params"
        const val PARAMS_CURRENT_IMAGE_NODE_ID_VALUE = "currentImageNodeIdValue"
        const val PARAMS_CURRENT_IMAGE_NODE_INDEX = "currentImageNodeIndexValue"
        const val PARAMS_CURRENT_IMAGE_NODE_TOTAL_COUNT = "currentImageNodeTotalCountValue"
        const val PARAMS_ANCHOR_THUMBNAIL_PATH = "anchorThumbnailPath"
        const val IMAGE_PREVIEW_IS_FOREIGN = "image_preview_is_foreign"
        const val IMAGE_PREVIEW_ADD_TO_ALBUM = "image_preview_add_to_album"
        const val IMAGE_PREVIEW_PUBLIC_LINK_URL = "image_preview_public_link_url"

        private val TOOLBAR_REVAMP_MENU_SOURCES = setOf(
            ImagePreviewMenuSource.DEFAULT,
            ImagePreviewMenuSource.TIMELINE,
            ImagePreviewMenuSource.ALBUM_CONTENT,
            ImagePreviewMenuSource.MEDIA_DISCOVERY,
            ImagePreviewMenuSource.CLOUD_DRIVE,
            ImagePreviewMenuSource.FAVOURITE,
            ImagePreviewMenuSource.SHARED_ITEMS,
            ImagePreviewMenuSource.LINKS,
            ImagePreviewMenuSource.BACKUPS,
        )
    }
}
