@file:OptIn(ExperimentalCoroutinesApi::class)

package mega.privacy.android.app.presentation.imagepreview.slideshow

import android.os.Bundle
import android.view.TextureView
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.app.components.largebundle.LargeBundleHolder
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.PARAMS_CURRENT_IMAGE_NODE_ID_VALUE
import mega.privacy.android.app.presentation.imagepreview.fetcher.ImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.fetcher.TimelineImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.fetcher.TimelineImageNodeFetcher.Companion.timelineSortOrderWithDirection
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewFetcherSource
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewMenuSource
import mega.privacy.android.app.presentation.imagepreview.slideshow.model.SlideshowState
import mega.privacy.android.app.presentation.imagepreview.slideshow.video.SlideshowVideoPlayer
import mega.privacy.android.app.presentation.imagepreview.slideshow.video.isVideo
import mega.privacy.android.app.presentation.imagepreview.slideshow.video.upcomingVideos
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.imageviewer.ImageResult
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.slideshow.SlideshowAutoplayOptions
import mega.privacy.android.domain.entity.slideshow.SlideshowOrder
import mega.privacy.android.domain.entity.slideshow.SlideshowSpeed
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.MonitorSlideshowOrderSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowRepeatSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowSpeedSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowVideoSoundSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowVideosSettingUseCase
import mega.privacy.android.domain.usecase.SaveSlideshowVideoSoundSettingUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.file.CheckFileUriUseCase
import mega.privacy.android.domain.usecase.imagepreview.ClearImageResultUseCase
import mega.privacy.android.domain.usecase.imagepreview.GetImageFromFileUseCase
import mega.privacy.android.domain.usecase.imagepreview.MonitorImageResultUseCase
import mega.privacy.android.domain.usecase.node.GetNodeIdFromBase64UseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.slideshow.GetSlideshowAutoplayOptionsUseCase
import mega.privacy.android.domain.usecase.slideshow.IsSlideshowVideoPreloadLimitedUseCase
import mega.privacy.android.domain.usecase.slideshow.MonitorSecureSlideshowTutorialShownUseCase
import mega.privacy.android.domain.usecase.slideshow.SetSecureSlideshowTutorialShownUseCase
import timber.log.Timber
import java.io.File
import javax.inject.Inject

@HiltViewModel
class SlideshowViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val imageNodeFetchers: Map<@JvmSuppressWildcards ImagePreviewFetcherSource, @JvmSuppressWildcards ImageNodeFetcher>,
    private val monitorImageResultUseCase: MonitorImageResultUseCase,
    private val getImageFromFileUseCase: GetImageFromFileUseCase,
    private val monitorSlideshowOrderSettingUseCase: MonitorSlideshowOrderSettingUseCase,
    private val monitorSlideshowSpeedSettingUseCase: MonitorSlideshowSpeedSettingUseCase,
    private val monitorSlideshowRepeatSettingUseCase: MonitorSlideshowRepeatSettingUseCase,
    private val monitorSecureSlideshowTutorialShownUseCase: MonitorSecureSlideshowTutorialShownUseCase,
    private val setSecureSlideshowTutorialShownUseCase: SetSecureSlideshowTutorialShownUseCase,
    private val checkUri: CheckFileUriUseCase,
    private val clearImageResultUseCase: ClearImageResultUseCase,
    private val largeBundleHolder: LargeBundleHolder,
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase,
    private val monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase,
    private val monitorSlideshowVideosSettingUseCase: MonitorSlideshowVideosSettingUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val monitorSlideshowVideoSoundSettingUseCase: MonitorSlideshowVideoSoundSettingUseCase,
    private val saveSlideshowVideoSoundSettingUseCase: SaveSlideshowVideoSoundSettingUseCase,
    private val isSlideshowVideoPreloadLimitedUseCase: IsSlideshowVideoPreloadLimitedUseCase,
    private val getSlideshowAutoplayOptionsUseCase: GetSlideshowAutoplayOptionsUseCase,
    private val getNodeIdFromBase64UseCase: GetNodeIdFromBase64UseCase,
    private val videoPlayer: SlideshowVideoPlayer,
) : ViewModel() {
    private val imagePreviewFetcherSource: ImagePreviewFetcherSource
        get() = savedStateHandle[ImagePreviewViewModel.IMAGE_NODE_FETCHER_SOURCE]
            ?: ImagePreviewFetcherSource.TIMELINE

    private val imagePreviewMenuSource: ImagePreviewMenuSource
        get() = savedStateHandle[ImagePreviewViewModel.IMAGE_PREVIEW_MENU_OPTIONS]
            ?: ImagePreviewMenuSource.TIMELINE

    private suspend fun loadParams(): Bundle {
        return savedStateHandle.get<String>(ImagePreviewViewModel.FETCHER_PARAMS)?.let {
            largeBundleHolder.get(it)
        } ?: Bundle()
    }

    private val currentImageNodeIdValue: Long
        get() = savedStateHandle[PARAMS_CURRENT_IMAGE_NODE_ID_VALUE] ?: 0L

    /**
     * The options of the link that started the slideshow, or null when the user started it.
     * Each option replaces the saved setting until the user changes that setting.
     */
    private val autoplayOptions: SlideshowAutoplayOptions? =
        savedStateHandle.get<String>(SLIDESHOW_AUTOPLAY)?.let { autoplay ->
            runCatching { getSlideshowAutoplayOptionsUseCase(autoplay) }
                .onFailure { Timber.e(it) }
                .getOrNull()
        }

    /**
     * Slideshow ViewState
     */
    private val _state = MutableStateFlow(SlideshowState())
    val state = _state.asStateFlow()

    private val settledPage = MutableStateFlow(NO_PAGE)
    private val isInForeground = MutableStateFlow(true)

    /**
     * Nodes whose image, or poster for a video, is loaded and can be shown.
     */
    private val readyNodeIds = MutableStateFlow(emptySet<NodeId>())

    /**
     * The video on the last slide at which the slideshow paused because `repeat` is off. When
     * the user plays the slideshow again from this video, the slideshow advances to the first
     * slide, the same as from a last image.
     */
    private var pausedAtEndNodeId: NodeId? = null

    init {
        monitorSpeedSetting()
        monitorRepeatSetting()
        monitorSlideshowSettings()
        monitorSecureSlideshowTutorialShown()
        monitorVideoSoundSetting()
        monitorVideoPlayback()
        monitorVideoPausedBySystem()
        monitorVideoState()
        monitorAdvance()
    }

    private fun monitorSecureSlideshowTutorialShown() {
        viewModelScope.launch {
            monitorSecureSlideshowTutorialShownUseCase()
                .catch { Timber.e(it) }
                .collect { isShown ->
                    _state.update { it.copy(isSecureSlideshowTutorialShown = isShown) }
                }
        }
    }

    /**
     * Set after secure slideshow tutorial is shown for the first time
     */
    fun setSecureSlideshowTutorialShown() {
        viewModelScope.launch {
            runCatching {
                setSecureSlideshowTutorialShownUseCase()
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    private fun monitorSlideshowSettings() = viewModelScope.launch {
        val params = loadParams()
        val orderFlow = monitorSlideshowOrderSettingUseCase()
            .map { it ?: SlideshowOrder.Shuffle }
            .startingWith(autoplayOptions?.order)
            .distinctUntilChanged()

        combine(
            monitorSortedImageNodes(params, orderFlow),
            monitorHideSensitiveNodes(),
            monitorIncludeVideos(),
            ::Triple,
        ).onEach { (sortedImageNodes, hideSensitiveNodes, includeVideos) ->
            val (settingOrder, imageNodes) = sortedImageNodes
            val sortedItems = imageNodes.filter {
                it.isAllowedType(includeVideos) && (it.hasThumbnail || it.hasPreview) &&
                        !(hideSensitiveNodes && (it.isMarkedSensitive || it.isSensitiveInherited))
            }.distinctBy { it.id }

            val (currentImageNodeIndex, currentImageNode) = findCurrentImageNode(
                imageNodes = sortedItems,
                autoplayStartNodeId = if (_state.value.isInitialized) {
                    null
                } else {
                    autoplayStartNodeId(sortedItems, settingOrder)
                },
            )
            val finalItems = if (settingOrder == SlideshowOrder.Shuffle) {
                sortedItems.shuffleStartingWithIndex(currentImageNodeIndex)
            } else {
                sortedItems
            }
            val isPlaying = if (!_state.value.isInitialized) {
                autoplayOptions?.isAutoStart ?: true
            } else {
                _state.value.isPlaying
            }

            _state.update {
                it.copy(
                    isInitialized = true,
                    order = settingOrder,
                    imageNodes = finalItems,
                    isPlaying = isPlaying,
                    currentImageNode = currentImageNode,
                    currentImageNodeIndex = if (settingOrder == SlideshowOrder.Shuffle) 0 else currentImageNodeIndex,
                    includeVideos = includeVideos,
                )
            }
        }.launchIn(viewModelScope)
    }

    private fun ImageNode.isAllowedType(includeVideos: Boolean): Boolean {
        val videoType = type as? VideoFileTypeInfo ?: return true
        return includeVideos && videoType.isSupported
    }

    /**
     * Emits true only when the `ApiFeatures.SlideshowVideoPlayback` feature flag is on and the
     * videos setting is on. A videos setting that the user never set counts as on.
     */
    private fun monitorIncludeVideos(): Flow<Boolean> = monitorSlideshowVideosSettingUseCase()
        .map { it ?: true }
        .startingWith(autoplayOptions?.isVideoIncluded)
        .distinctUntilChanged()
        // Read the videos setting first, so that a user who turned the videos setting off does
        // not wait for the feature flag before the first slide shows.
        .map { isSettingOn -> isSettingOn && isVideoPlaybackFeatureEnabled() }
        .catch {
            Timber.e(it)
            emit(false)
        }.distinctUntilChanged()

    private suspend fun isVideoPlaybackFeatureEnabled(): Boolean = runCatching {
        getFeatureFlagValueUseCase(ApiFeatures.SlideshowVideoPlayback)
    }.onFailure { Timber.e(it) }.getOrDefault(false)

    /**
     * Applies the same hidden node rule as the image viewer, so that the slideshow does not show
     * an image that the viewer and the grid hide.
     *
     * [MonitorHiddenNodesEnabledUseCase] emits nothing until the account details load, so the
     * flow starts with false and shows all nodes. The image viewer also shows all nodes while
     * the account type is unknown.
     */
    private fun monitorHideSensitiveNodes(): Flow<Boolean> {
        if (imagePreviewFetcherSource == ImagePreviewFetcherSource.RUBBISH_BIN ||
            imagePreviewMenuSource == ImagePreviewMenuSource.RUBBISH_BIN
        ) return flowOf(false)

        return combine(
            monitorShowHiddenItemsUseCase(),
            monitorHiddenNodesEnabledUseCase().onStart { emit(false) },
        ) { showHiddenItems, isHiddenNodesEnabled ->
            isHiddenNodesEnabled && !showHiddenItems
        }.catch {
            Timber.e(it)
            emit(false)
        }.distinctUntilChanged()
    }

    /**
     * Re-queries the timeline fetcher per order, as nodes carry no Date taken to sort on here.
     */
    private fun monitorSortedImageNodes(
        params: Bundle,
        orderFlow: Flow<SlideshowOrder>,
    ): Flow<Pair<SlideshowOrder, List<ImageNode>>> {
        val fetcher = imageNodeFetchers[imagePreviewFetcherSource]
            ?: return orderFlow.map { it to emptyList() }

        return if (imagePreviewFetcherSource == ImagePreviewFetcherSource.TIMELINE) {
            orderFlow.flatMapLatest { order ->
                fetcher.monitorImageNodes(params.withTimelineSlideshowOrder(order))
                    .catch { Timber.e(it) }
                    .map { order to it }
            }
        } else {
            val imageNodesFlow = fetcher.monitorImageNodes(params).catch { Timber.e(it) }
            combine(orderFlow, imageNodesFlow) { order, imageNodes ->
                order to sortItems(imageNodes = imageNodes, order = order)
            }
        }
    }

    private fun Bundle.withTimelineSlideshowOrder(order: SlideshowOrder): Bundle = when (order) {
        SlideshowOrder.Shuffle -> this
        SlideshowOrder.Newest, SlideshowOrder.Oldest -> {
            val sortOrder = timelineSortOrderWithDirection(ascending = order == SlideshowOrder.Oldest)
            Bundle(this).apply {
                putString(TimelineImageNodeFetcher.TIMELINE_SORT_ORDER, sortOrder.name)
            }
        }
    }

    private fun sortItems(
        imageNodes: List<ImageNode>,
        order: SlideshowOrder,
    ): List<ImageNode> {
        return when (order) {
            SlideshowOrder.Shuffle -> imageNodes
            SlideshowOrder.Newest -> imageNodes.sortedByDescending { it.modificationTime }
            SlideshowOrder.Oldest -> imageNodes.sortedBy { it.modificationTime }
        }
    }

    fun List<ImageNode>.shuffleStartingWithIndex(index: Int): List<ImageNode> {
        if (index !in indices) return this.shuffled()

        val item = this[index]

        val remainingItems = this.filterIndexed { i, _ -> i != index }.shuffled()

        return listOf(item) + remainingItems
    }


    /**
     * Finds the node that the link options select as the first slide.
     *
     * @return null when the slideshow has no link options, or when the options select no node.
     * The first slide is then the first node in the slideshow order.
     */
    private suspend fun autoplayStartNodeId(
        imageNodes: List<ImageNode>,
        order: SlideshowOrder,
    ): NodeId? {
        val options = autoplayOptions ?: return null
        val startNodeId = options.startHandle?.let { handle ->
            runCatching { getNodeIdFromBase64UseCase(handle) }
                .onFailure { Timber.e(it) }
                .getOrNull()
        }?.takeIf { nodeId -> imageNodes.any { it.id == nodeId } }
        return when {
            startNodeId != null -> startNodeId
            options.isRandomStart || order == SlideshowOrder.Shuffle ->
                imageNodes.randomOrNull()?.id

            else -> imageNodes.firstOrNull()?.id
        }
    }

    private fun findCurrentImageNode(
        imageNodes: List<ImageNode>,
        autoplayStartNodeId: NodeId?,
    ): Pair<Int, ImageNode?> {
        val currentImageNodeIdValue = if (_state.value.isInitialized) {
            _state.value.currentImageNode?.id?.longValue ?: currentImageNodeIdValue
        } else {
            autoplayStartNodeId?.longValue ?: currentImageNodeIdValue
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

    suspend fun monitorImageResult(imageNode: ImageNode): Flow<ImageResult> {
        return when {
            imageNode.serializedData?.contains("local") == true -> flow {
                val file = File(imageNode.previewPath ?: return@flow)
                emit(getImageFromFileUseCase(file))
            }

            else -> monitorImageResultUseCase(imageNode)
        }.catch { Timber.e("Failed to load image: $it") }
    }

    /**
     * Update Playing status
     */
    fun updateIsPlaying(isPlaying: Boolean) {
        _state.update {
            it.copy(isPlaying = isPlaying)
        }
    }

    suspend fun getFallbackImagePath(imageResult: ImageResult?): String? {
        return imageResult?.run {
            checkUri(previewUri) ?: checkUri(thumbnailUri)
        }
    }

    suspend fun getHighestResolutionImagePath(imageResult: ImageResult?): String? {
        return imageResult?.run {
            checkUri(fullSizeUri)
        }
    }

    private fun monitorSpeedSetting() = monitorSlideshowSpeedSettingUseCase()
        .startingWith(autoplayOptions?.speed)
        .distinctUntilChanged().onEach { speed ->
            _state.update {
                it.copy(speed = speed ?: SlideshowSpeed.Normal)
            }
        }.launchIn(viewModelScope)

    private fun monitorRepeatSetting() = monitorSlideshowRepeatSettingUseCase()
        .startingWith(autoplayOptions?.isRepeat)
        .distinctUntilChanged().onEach { isRepeat ->
            _state.update {
                it.copy(repeat = isRepeat ?: false)
            }
        }.launchIn(viewModelScope)

    /**
     * Replaces the first value of a setting flow with [linkValue]. The first value is the saved
     * setting, and the next values are changes that the user makes during the slideshow.
     */
    private fun <T> Flow<T>.startingWith(linkValue: T?): Flow<T> =
        if (linkValue == null) this else drop(1).onStart { emit(linkValue) }

    private fun monitorVideoSoundSetting() = monitorSlideshowVideoSoundSettingUseCase()
        .map { it ?: true }
        .distinctUntilChanged()
        .catch { Timber.e(it) }
        .onEach { isEnabled ->
            videoPlayer.setSoundEnabled(isEnabled)
            _state.update { it.copy(isVideoSoundEnabled = isEnabled) }
        }
        .launchIn(viewModelScope)

    /**
     * Mutes the video slides when they play with sound, and unmutes them when they are muted.
     * The choice is saved, so the next slideshow starts with it.
     */
    fun toggleVideoSound() {
        val isEnabled = !_state.value.isVideoSoundEnabled
        viewModelScope.launch {
            runCatching { saveSlideshowVideoSoundSettingUseCase(isEnabled) }
                .onFailure { Timber.e(it, "Failed to save the slideshow video sound setting") }
        }
    }

    /**
     * Updates the player so that it holds only the video on screen and the upcoming videos, and
     * plays the video on screen after its page settles.
     */
    private fun monitorVideoPlayback() = viewModelScope.launch {
        combine(
            _state.map {
                VideoPlaybackInput(
                    nodes = it.imageNodes,
                    index = it.currentImageNodeIndex,
                    isPlaying = it.isPlaying,
                    repeat = it.repeat,
                )
            }.distinctUntilChanged(),
            settledPage,
            isInForeground,
            ::Triple,
        ).collectLatest { (input, settledPage, isInForeground) ->
            val current = input.nodes.getOrNull(input.index)
            val upcoming = upcomingVideos(
                nodes = input.nodes,
                currentIndex = input.index,
                lookahead = videoLookahead(input.isPlaying),
                wrapAround = input.repeat,
            )
            videoPlayer.setUpcoming(upcoming, imagePreviewFetcherSource)
            videoPlayer.rewindVideoNotOnScreen(current?.id?.takeIf { current.isVideo })

            val shouldPlay = current != null && current.isVideo && input.isPlaying &&
                    isInForeground && settledPage == input.index
            if (shouldPlay) videoPlayer.play(current.id) else videoPlayer.pause()
        }
    }

    /**
     * Returns how many slides after the current one the player can load a video for. A paused
     * slideshow keeps only the video on screen; it must not stream ahead. A slideshow on a
     * metered connection, without mobile data allowed, loads only the video on the next slide.
     */
    private suspend fun videoLookahead(isPlaying: Boolean): Int = when {
        !isPlaying -> 0
        isVideoPreloadLimited() -> VIDEO_LOOKAHEAD_SLIDES_LIMITED
        else -> VIDEO_LOOKAHEAD_SLIDES
    }

    private suspend fun isVideoPreloadLimited(): Boolean =
        runCatching { isSlideshowVideoPreloadLimitedUseCase() }
            .onFailure { if (it is CancellationException) throw it else Timber.e(it) }
            .getOrDefault(false)

    private fun monitorAdvance() = viewModelScope.launch {
        combine(
            _state,
            readyNodeIds,
            videoPlayer.state,
            isInForeground,
        ) { state, readyNodeIds, video, isInForeground ->
            val input = state.toAdvanceInput(readyNodeIds)
            input.copy(
                isVideoEnded = input.nodeId != null && video.endedNodeId == input.nodeId,
                isVideoFailed = input.nodeId in video.failedNodeIds,
                isInForeground = isInForeground,
            )
        }.distinctUntilChanged().collectLatest { advance(it) }
    }

    /**
     * The player pauses itself when another app takes audio focus or the audio output is
     * disconnected. The video then never ends, so the slideshow pauses with it and the user
     * decides when to continue.
     */
    private fun monitorVideoPausedBySystem() = videoPlayer.state
        .map { it.isPausedBySystem }
        .distinctUntilChanged()
        .onEach { isPausedBySystem -> if (isPausedBySystem) updateIsPlaying(false) }
        .launchIn(viewModelScope)

    private fun SlideshowState.toAdvanceInput(readyNodeIds: Set<NodeId>): AdvanceInput {
        val node = imageNodes.getOrNull(currentImageNodeIndex)
        val isLast = currentImageNodeIndex >= imageNodes.lastIndex
        val nextIndex = if (isLast) 0 else currentImageNodeIndex + 1
        val next = imageNodes.getOrNull(nextIndex)
        val isVideo = node?.isVideo == true
        return AdvanceInput(
            isPlaying = isPlaying,
            index = currentImageNodeIndex,
            nodeId = node?.id,
            isCurrentNodeInSync = node != null && node == currentImageNode,
            isVideo = isVideo,
            isLast = isLast,
            nextIndex = nextIndex,
            hasNext = next != null,
            speed = speed ?: SlideshowSpeed.Normal,
            repeat = repeat,
            // A video does not wait for `readyNodeIds`. Both flags are always true for a video,
            // so that a slide that finishes loading during the page transition does not change
            // this `AdvanceInput` and trigger the same advance again.
            isCurrentReady = isVideo || node?.id in readyNodeIds,
            isNextReady = isVideo || next?.id in readyNodeIds,
        )
    }

    /**
     * An image stays on screen for the duration of the slideshow speed, after the image and the
     * next slide are loaded. A video stays until it ends. A video that fails to play shows its
     * poster and stays for the same duration as an image.
     */
    private suspend fun advance(input: AdvanceInput) {
        val nodeId = input.nodeId ?: return
        if (!input.isPlaying || !input.isInForeground) return
        if (!input.isCurrentNodeInSync || !input.hasNext) return

        if (input.isVideo) {
            when {
                input.isVideoFailed -> delay(input.speed.duration)
                !input.isVideoEnded -> return
            }
            if (input.isLast && !input.repeat && pausedAtEndNodeId != nodeId) {
                pausedAtEndNodeId = nodeId
                updateIsPlaying(false)
                return
            }
        } else {
            if (!input.isCurrentReady || !input.isNextReady) return
            delay(input.speed.duration)
        }

        pausedAtEndNodeId = null
        if (input.nextIndex == input.index) {
            if (input.isVideo) videoPlayer.replay(nodeId)
            return
        }
        _state.update { it.copy(advanceToPage = triggered(input.nextIndex)) }
    }

    private fun monitorVideoState() = videoPlayer.state
        .onEach { video -> _state.update { it.copy(video = video) } }
        .launchIn(viewModelScope)

    fun attachVideoSurface(textureView: TextureView) = videoPlayer.attachSurface(textureView)

    fun clearVideoSurface(textureView: TextureView) = videoPlayer.clearSurface(textureView)

    fun onAdvanceConsumed() {
        _state.update { it.copy(advanceToPage = consumed()) }
    }

    /**
     * @param page the page that the pager settled on. A video starts only after its page
     * settles, not during the page transition.
     */
    fun onPageSettled(page: Int) {
        settledPage.value = page
    }

    fun onForeground() {
        isInForeground.value = true
    }

    /**
     * Consumes an `advanceToPage` event that the screen has not performed yet, because the
     * slide list or the order can change while the screen is in the background, and the page
     * in the event would then show a different slide.
     */
    fun onBackground() {
        isInForeground.value = false
        onAdvanceConsumed()
    }

    fun setNodeReady(nodeId: NodeId, isReady: Boolean) {
        readyNodeIds.update { if (isReady) it + nodeId else it - nodeId }
    }

    override fun onCleared() {
        videoPlayer.release()
        super.onCleared()
    }

    fun clearImageResultCache() = clearImageResultUseCase(true)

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

    // We can simply use beyondViewportPageCount for the preload, but somehow it breaks
    // the cross-fade effect which indicating a bug in Coil lib.
    //
    // This manual preloading is the alternative to simulate same behavior.
    fun preloadImageNode(page: Int) = viewModelScope.launch {
        val node = _state.value.imageNodes.getOrNull(page) ?: return@launch
        monitorImageResult(node).collect {
            setNodeReady(node.id, it.isFullyLoaded)
        }
    }

    private data class VideoPlaybackInput(
        val nodes: List<ImageNode>,
        val index: Int,
        val isPlaying: Boolean,
        val repeat: Boolean,
    )

    private data class AdvanceInput(
        val isPlaying: Boolean,
        val index: Int,
        val nodeId: NodeId?,
        val isCurrentNodeInSync: Boolean,
        val isVideo: Boolean,
        val isLast: Boolean,
        val nextIndex: Int,
        val hasNext: Boolean,
        val speed: SlideshowSpeed,
        val repeat: Boolean,
        val isCurrentReady: Boolean,
        val isNextReady: Boolean,
        val isVideoEnded: Boolean = false,
        val isVideoFailed: Boolean = false,
        val isInForeground: Boolean = true,
    )
}

internal const val SLIDESHOW_AUTOPLAY = "slideshow_autoplay"
private const val NO_PAGE = -1
private const val VIDEO_LOOKAHEAD_SLIDES = 3
private const val VIDEO_LOOKAHEAD_SLIDES_LIMITED = 1