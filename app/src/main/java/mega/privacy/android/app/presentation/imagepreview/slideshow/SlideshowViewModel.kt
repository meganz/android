@file:OptIn(ExperimentalCoroutinesApi::class)

package mega.privacy.android.app.presentation.imagepreview.slideshow

import android.os.Bundle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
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
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.imageviewer.ImageResult
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.slideshow.SlideshowOrder
import mega.privacy.android.domain.entity.slideshow.SlideshowSpeed
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.MonitorSlideshowOrderSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowRepeatSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowSpeedSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowVideosSettingUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.file.CheckFileUriUseCase
import mega.privacy.android.domain.usecase.imagepreview.ClearImageResultUseCase
import mega.privacy.android.domain.usecase.imagepreview.GetImageFromFileUseCase
import mega.privacy.android.domain.usecase.imagepreview.GetImageUseCase
import mega.privacy.android.domain.usecase.node.AddImageTypeUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.slideshow.MonitorSecureSlideshowTutorialShownUseCase
import mega.privacy.android.domain.usecase.slideshow.SetSecureSlideshowTutorialShownUseCase
import timber.log.Timber
import java.io.File
import javax.inject.Inject

@HiltViewModel
class SlideshowViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val imageNodeFetchers: Map<@JvmSuppressWildcards ImagePreviewFetcherSource, @JvmSuppressWildcards ImageNodeFetcher>,
    private val addImageTypeUseCase: AddImageTypeUseCase,
    private val getImageUseCase: GetImageUseCase,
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
     * Slideshow ViewState
     */
    private val _state = MutableStateFlow(SlideshowState())
    val state = _state.asStateFlow()

    init {
        monitorSpeedSetting()
        monitorRepeatSetting()
        monitorSlideshowSettings()
        monitorSecureSlideshowTutorialShown()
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
                sortedItems
            )
            val finalItems = if (settingOrder == SlideshowOrder.Shuffle) {
                sortedItems.shuffleStartingWithIndex(currentImageNodeIndex)
            } else {
                sortedItems
            }
            val isPlaying = if (!_state.value.isInitialized) {
                true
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
     * videos setting is on. A videos setting that the user never set counts as off, so the
     * slideshow shows only images until the user turns the videos setting on.
     */
    private fun monitorIncludeVideos(): Flow<Boolean> = monitorSlideshowVideosSettingUseCase()
        .map { it ?: false }
        .distinctUntilChanged()
        // Read the videos setting first, so that a user who never turned the videos setting on
        // does not wait for the feature flag before the first slide shows.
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

    suspend fun monitorImageResult(imageNode: ImageNode): Flow<ImageResult> {
        return if (imageNode.serializedData?.contains("local") == true) {
            flow {
                val file = File(imageNode.previewPath ?: return@flow)
                emit(getImageFromFileUseCase(file))
            }
        } else {
            val typedNode = addImageTypeUseCase(imageNode)
            getImageUseCase(
                node = typedNode,
                fullSize = true,
                highPriority = true,
                resetDownloads = {},
            )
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
        .distinctUntilChanged().onEach { speed ->
            _state.update {
                it.copy(speed = speed ?: SlideshowSpeed.Normal)
            }
        }.launchIn(viewModelScope)

    private fun monitorRepeatSetting() = monitorSlideshowRepeatSettingUseCase()
        .distinctUntilChanged().onEach { isRepeat ->
            _state.update {
                it.copy(repeat = isRepeat ?: false)
            }
        }.launchIn(viewModelScope)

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
    fun preloadImageNode(page: Int, callback: (NodeId, Boolean) -> Unit) = viewModelScope.launch {
        val node = _state.value.imageNodes.getOrNull(page) ?: return@launch
        monitorImageResult(node).collect {
            callback(node.id, it.isFullyLoaded)
        }
    }
}