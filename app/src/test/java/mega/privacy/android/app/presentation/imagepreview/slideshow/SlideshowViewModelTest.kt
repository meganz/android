@file:OptIn(ExperimentalCoroutinesApi::class)

package mega.privacy.android.app.presentation.imagepreview.slideshow

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.components.largebundle.LargeBundleHolder
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.IMAGE_NODE_FETCHER_SOURCE
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.PARAMS_CURRENT_IMAGE_NODE_ID_VALUE
import mega.privacy.android.app.presentation.imagepreview.fetcher.ImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewFetcherSource
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.imageviewer.ImageResult
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.slideshow.SlideshowOrder
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.MonitorSlideshowOrderSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowRepeatSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowSpeedSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowVideosSettingUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.file.CheckFileUriUseCase
import mega.privacy.android.domain.usecase.imagepreview.ClearImageResultUseCase
import mega.privacy.android.domain.usecase.imagepreview.GetImageFromFileUseCase
import mega.privacy.android.domain.usecase.imagepreview.MonitorImageResultUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.slideshow.MonitorSecureSlideshowTutorialShownUseCase
import mega.privacy.android.domain.usecase.slideshow.SetSecureSlideshowTutorialShownUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SlideshowViewModelTest {

    private val savedStateHandle = mock<SavedStateHandle>()
    private val imageNodeFetchers =
        mutableMapOf<ImagePreviewFetcherSource, ImageNodeFetcher>()
    private val monitorImageResultUseCase: MonitorImageResultUseCase = mock()
    private val getImageFromFileUseCase: GetImageFromFileUseCase = mock()
    private val monitorSlideshowOrderSettingUseCase: MonitorSlideshowOrderSettingUseCase = mock()
    private val monitorSlideshowSpeedSettingUseCase: MonitorSlideshowSpeedSettingUseCase = mock()
    private val monitorSlideshowRepeatSettingUseCase: MonitorSlideshowRepeatSettingUseCase = mock()
    private val monitorSecureSlideshowTutorialShownUseCase: MonitorSecureSlideshowTutorialShownUseCase =
        mock()
    private val setSecureSlideshowTutorialShownUseCase: SetSecureSlideshowTutorialShownUseCase =
        mock()
    private val checkUri: CheckFileUriUseCase = mock()
    private val clearImageResultUseCase: ClearImageResultUseCase = mock()
    private val largeBundleHolder: LargeBundleHolder = mock()
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase = mock()
    private val monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase = mock()
    private val monitorSlideshowVideosSettingUseCase: MonitorSlideshowVideosSettingUseCase = mock()
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase = mock()

    @BeforeEach
    fun resetHiddenNodeMocks() {
        reset(monitorShowHiddenItemsUseCase, monitorHiddenNodesEnabledUseCase)
        whenever(monitorShowHiddenItemsUseCase()) doReturn flowOf(false)
        whenever(monitorHiddenNodesEnabledUseCase()) doReturn flowOf(false)
    }

    @BeforeEach
    fun resetVideoMocks() {
        reset(monitorSlideshowVideosSettingUseCase, getFeatureFlagValueUseCase)
        stubVideos(isFeatureEnabled = false, videosSetting = flowOf(null))
    }

    private fun initViewModel() = SlideshowViewModel(
        savedStateHandle = savedStateHandle,
        imageNodeFetchers = imageNodeFetchers,
        monitorImageResultUseCase = monitorImageResultUseCase,
        getImageFromFileUseCase = getImageFromFileUseCase,
        monitorSlideshowOrderSettingUseCase = monitorSlideshowOrderSettingUseCase,
        monitorSlideshowSpeedSettingUseCase = monitorSlideshowSpeedSettingUseCase,
        monitorSlideshowRepeatSettingUseCase = monitorSlideshowRepeatSettingUseCase,
        monitorSecureSlideshowTutorialShownUseCase = monitorSecureSlideshowTutorialShownUseCase,
        setSecureSlideshowTutorialShownUseCase = setSecureSlideshowTutorialShownUseCase,
        checkUri = checkUri,
        clearImageResultUseCase = clearImageResultUseCase,
        largeBundleHolder = largeBundleHolder,
        monitorShowHiddenItemsUseCase = monitorShowHiddenItemsUseCase,
        monitorHiddenNodesEnabledUseCase = monitorHiddenNodesEnabledUseCase,
        monitorSlideshowVideosSettingUseCase = monitorSlideshowVideosSettingUseCase,
        getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
    )

    @Test
    fun `test that duplicate image nodes are deduplicated in state`() = runTest {
        val duplicateId = NodeId(123L)
        val imageType = mock<StaticImageFileTypeInfo>()
        val imageNode1 = mock<ImageNode> {
            on { id } doReturn duplicateId
            on { type } doReturn imageType
            on { hasThumbnail } doReturn true
        }
        val imageNode2 = mock<ImageNode> {
            on { id } doReturn duplicateId
            on { type } doReturn imageType
            on { hasThumbnail } doReturn true
        }
        val fetcher = mock<ImageNodeFetcher>()
        whenever(fetcher.monitorImageNodes(any())) doReturn flowOf(
            listOf(imageNode1, imageNode2)
        )
        whenever(monitorSlideshowOrderSettingUseCase()) doReturn flowOf(SlideshowOrder.Newest)
        whenever(monitorSlideshowSpeedSettingUseCase()) doReturn flowOf()
        whenever(monitorSlideshowRepeatSettingUseCase()) doReturn flowOf()
        whenever(monitorSecureSlideshowTutorialShownUseCase()) doReturn flowOf(true)
        whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
            .thenReturn(ImagePreviewFetcherSource.DEFAULT)
        whenever(savedStateHandle.get<Long>(PARAMS_CURRENT_IMAGE_NODE_ID_VALUE))
            .thenReturn(123L)
        imageNodeFetchers[ImagePreviewFetcherSource.DEFAULT] = fetcher

        val underTest = initViewModel()
        advanceUntilIdle()

        underTest.state.test {
            val state = expectMostRecentItem()
            assertThat(state.imageNodes).hasSize(1)
        }
    }

    @Test
    fun `test that timeline slideshow keeps the fetcher order when order is Newest`() = runTest {
        val olderNode = imageNode(id = 1L, modificationTime = 100L)
        val newerNode = imageNode(id = 2L, modificationTime = 200L)
        val fetcher = mock<ImageNodeFetcher>()
        whenever(fetcher.monitorImageNodes(any())) doReturn flowOf(listOf(olderNode, newerNode))
        stubTimelineSlideshow(fetcher, flowOf(SlideshowOrder.Newest))

        val underTest = initViewModel()
        advanceUntilIdle()

        underTest.state.test {
            val state = expectMostRecentItem()
            assertThat(state.imageNodes).containsExactly(olderNode, newerNode).inOrder()
        }
    }

    @Test
    fun `test that timeline slideshow re-queries the fetcher when order changes`() = runTest {
        val node = imageNode(id = 1L, modificationTime = 100L)
        val fetcher = mock<ImageNodeFetcher>()
        whenever(fetcher.monitorImageNodes(any())) doReturn flowOf(listOf(node))
        val orderFlow = MutableStateFlow<SlideshowOrder?>(SlideshowOrder.Newest)
        stubTimelineSlideshow(fetcher, orderFlow)

        val underTest = initViewModel()
        advanceUntilIdle()
        orderFlow.value = SlideshowOrder.Oldest
        advanceUntilIdle()

        verify(fetcher, times(2)).monitorImageNodes(any())
        assertThat(underTest.state.value.order).isEqualTo(SlideshowOrder.Oldest)
    }

    @Test
    fun `test that hidden nodes are excluded when hidden nodes are enabled and show hidden items is off`() =
        runTest {
            val visibleNode = imageNode(id = 1L, modificationTime = 100L)
            val markedNode = imageNode(id = 2L, modificationTime = 200L, isMarkedSensitive = true)
            val inheritedNode =
                imageNode(id = 3L, modificationTime = 300L, isSensitiveInherited = true)
            stubHiddenNodeSlideshow(listOf(visibleNode, markedNode, inheritedNode))
            whenever(monitorHiddenNodesEnabledUseCase()) doReturn flowOf(true)
            whenever(monitorShowHiddenItemsUseCase()) doReturn flowOf(false)

            val underTest = initViewModel()
            advanceUntilIdle()

            assertThat(underTest.state.value.imageNodes).containsExactly(visibleNode)
        }

    @Test
    fun `test that hidden nodes are included when show hidden items is on`() = runTest {
        val visibleNode = imageNode(id = 1L, modificationTime = 100L)
        val markedNode = imageNode(id = 2L, modificationTime = 200L, isMarkedSensitive = true)
        stubHiddenNodeSlideshow(listOf(visibleNode, markedNode))
        whenever(monitorHiddenNodesEnabledUseCase()) doReturn flowOf(true)
        whenever(monitorShowHiddenItemsUseCase()) doReturn flowOf(true)

        val underTest = initViewModel()
        advanceUntilIdle()

        assertThat(underTest.state.value.imageNodes)
            .containsExactly(visibleNode, markedNode)
    }

    @Test
    fun `test that hidden nodes are included when hidden nodes are not enabled`() = runTest {
        val visibleNode = imageNode(id = 1L, modificationTime = 100L)
        val markedNode = imageNode(id = 2L, modificationTime = 200L, isMarkedSensitive = true)
        stubHiddenNodeSlideshow(listOf(visibleNode, markedNode))
        whenever(monitorHiddenNodesEnabledUseCase()) doReturn flowOf(false)
        whenever(monitorShowHiddenItemsUseCase()) doReturn flowOf(false)

        val underTest = initViewModel()
        advanceUntilIdle()

        assertThat(underTest.state.value.imageNodes)
            .containsExactly(visibleNode, markedNode)
    }

    @Test
    fun `test that hidden nodes are included when the account details are not loaded`() =
        runTest {
            val visibleNode = imageNode(id = 1L, modificationTime = 100L)
            val markedNode = imageNode(id = 2L, modificationTime = 200L, isMarkedSensitive = true)
            stubHiddenNodeSlideshow(listOf(visibleNode, markedNode))
            whenever(monitorHiddenNodesEnabledUseCase()) doReturn MutableSharedFlow()
            whenever(monitorShowHiddenItemsUseCase()) doReturn flowOf(false)

            val underTest = initViewModel()
            advanceUntilIdle()

            assertThat(underTest.state.value.isInitialized).isTrue()
            assertThat(underTest.state.value.imageNodes)
                .containsExactly(visibleNode, markedNode)
        }

    @Test
    fun `test that a node is removed from the slideshow when it is hidden while the slideshow plays`() =
        runTest {
            val firstNode = imageNode(id = 1L, modificationTime = 100L)
            val secondNode = imageNode(id = 2L, modificationTime = 200L)
            val hiddenSecondNode =
                imageNode(id = 2L, modificationTime = 200L, isMarkedSensitive = true)
            val nodesFlow = MutableStateFlow(listOf(firstNode, secondNode))
            stubHiddenNodeSlideshow(nodesFlow)
            whenever(monitorHiddenNodesEnabledUseCase()) doReturn flowOf(true)
            whenever(monitorShowHiddenItemsUseCase()) doReturn flowOf(false)

            val underTest = initViewModel()
            advanceUntilIdle()
            nodesFlow.value = listOf(firstNode, hiddenSecondNode)
            advanceUntilIdle()

            assertThat(underTest.state.value.imageNodes).containsExactly(firstNode)
        }

    @Test
    fun `test that videos are excluded when the feature flag is off`() = runTest {
        val image = imageNode(id = 1L, modificationTime = 100L)
        val video = videoNode(id = 2L, modificationTime = 200L)
        stubHiddenNodeSlideshow(listOf(image, video))
        stubVideos(isFeatureEnabled = false, videosSetting = flowOf(true))

        val underTest = initViewModel()
        advanceUntilIdle()

        assertThat(underTest.state.value.imageNodes).containsExactly(image)
        assertThat(underTest.state.value.includeVideos).isFalse()
    }

    @Test
    fun `test that videos are excluded when the videos setting was never set`() = runTest {
        val image = imageNode(id = 1L, modificationTime = 100L)
        val video = videoNode(id = 2L, modificationTime = 200L)
        stubHiddenNodeSlideshow(listOf(image, video))
        stubVideos(isFeatureEnabled = true, videosSetting = flowOf(null))

        val underTest = initViewModel()
        advanceUntilIdle()

        assertThat(underTest.state.value.imageNodes).containsExactly(image)
        assertThat(underTest.state.value.includeVideos).isFalse()
    }

    @Test
    fun `test that videos are included when the feature flag and the videos setting are on`() =
        runTest {
            val image = imageNode(id = 1L, modificationTime = 100L)
            val video = videoNode(id = 2L, modificationTime = 200L)
            stubHiddenNodeSlideshow(listOf(image, video))
            stubVideos(isFeatureEnabled = true, videosSetting = flowOf(true))

            val underTest = initViewModel()
            advanceUntilIdle()

            assertThat(underTest.state.value.imageNodes).containsExactly(image, video)
            assertThat(underTest.state.value.includeVideos).isTrue()
        }

    @Test
    fun `test that unsupported videos are excluded when videos are included`() = runTest {
        val supported = videoNode(id = 1L, modificationTime = 100L)
        val unsupported = videoNode(id = 2L, modificationTime = 200L, isSupported = false)
        stubHiddenNodeSlideshow(listOf(supported, unsupported))
        stubVideos(isFeatureEnabled = true, videosSetting = flowOf(true))

        val underTest = initViewModel()
        advanceUntilIdle()

        assertThat(underTest.state.value.imageNodes).containsExactly(supported)
    }

    @Test
    fun `test that hidden videos are excluded when videos are included`() = runTest {
        val visibleVideo = videoNode(id = 1L, modificationTime = 100L)
        val hiddenVideo = videoNode(id = 2L, modificationTime = 200L, isMarkedSensitive = true)
        stubHiddenNodeSlideshow(listOf(visibleVideo, hiddenVideo))
        stubVideos(isFeatureEnabled = true, videosSetting = flowOf(true))
        whenever(monitorHiddenNodesEnabledUseCase()) doReturn flowOf(true)
        whenever(monitorShowHiddenItemsUseCase()) doReturn flowOf(false)

        val underTest = initViewModel()
        advanceUntilIdle()

        assertThat(underTest.state.value.imageNodes).containsExactly(visibleVideo)
    }

    @Test
    fun `test that the list is rebuilt when the videos setting changes while the slideshow plays`() =
        runTest {
            val image = imageNode(id = 1L, modificationTime = 100L)
            val video = videoNode(id = 2L, modificationTime = 200L)
            stubHiddenNodeSlideshow(listOf(image, video))
            val videosSetting = MutableStateFlow<Boolean?>(false)
            stubVideos(isFeatureEnabled = true, videosSetting = videosSetting)

            val underTest = initViewModel()
            advanceUntilIdle()
            assertThat(underTest.state.value.imageNodes).containsExactly(image)

            videosSetting.value = true
            advanceUntilIdle()

            assertThat(underTest.state.value.imageNodes).containsExactly(image, video)
            assertThat(underTest.state.value.includeVideos).isTrue()
        }

    @Test
    fun `test that the current node moves to a remaining image when videos are turned off on a video`() =
        runTest {
            val image = imageNode(id = 1L, modificationTime = 200L)
            val video = videoNode(id = 2L, modificationTime = 100L)
            stubHiddenNodeSlideshow(listOf(image, video))
            whenever(savedStateHandle.get<Long>(PARAMS_CURRENT_IMAGE_NODE_ID_VALUE)).thenReturn(2L)
            val videosSetting = MutableStateFlow<Boolean?>(true)
            stubVideos(isFeatureEnabled = true, videosSetting = videosSetting)

            val underTest = initViewModel()
            advanceUntilIdle()
            assertThat(underTest.state.value.currentImageNode).isEqualTo(video)

            videosSetting.value = false
            advanceUntilIdle()

            assertThat(underTest.state.value.imageNodes).containsExactly(image)
            assertThat(underTest.state.value.currentImageNode).isEqualTo(image)
        }

    @Test
    fun `test that videos are excluded when reading the feature flag fails`() = runTest {
        val image = imageNode(id = 1L, modificationTime = 100L)
        val video = videoNode(id = 2L, modificationTime = 200L)
        stubHiddenNodeSlideshow(listOf(image, video))
        whenever(monitorSlideshowVideosSettingUseCase()) doReturn flowOf(true)
        getFeatureFlagValueUseCase.stub {
            onBlocking { invoke(ApiFeatures.SlideshowVideoPlayback) } doThrow RuntimeException()
        }

        val underTest = initViewModel()
        advanceUntilIdle()

        assertThat(underTest.state.value.isInitialized).isTrue()
        assertThat(underTest.state.value.imageNodes).containsExactly(image)
    }

    private fun stubVideos(isFeatureEnabled: Boolean, videosSetting: Flow<Boolean?>) {
        whenever(monitorSlideshowVideosSettingUseCase()) doReturn videosSetting
        getFeatureFlagValueUseCase.stub {
            onBlocking { invoke(ApiFeatures.SlideshowVideoPlayback) } doReturn isFeatureEnabled
        }
    }

    private fun videoNode(
        id: Long,
        modificationTime: Long,
        isSupported: Boolean = true,
        isMarkedSensitive: Boolean = false,
    ): ImageNode {
        val videoType = mock<VideoFileTypeInfo> {
            on { this.isSupported } doReturn isSupported
        }
        return mock {
            on { this.id } doReturn NodeId(id)
            on { type } doReturn videoType
            on { hasThumbnail } doReturn true
            on { this.modificationTime } doReturn modificationTime
            on { this.isMarkedSensitive } doReturn isMarkedSensitive
        }
    }

    @Test
    fun `test that monitorImageResult loads a cloud node through monitorImageResultUseCase`() =
        runTest {
            val node = mock<ImageNode> {
                on { id } doReturn NodeId(123L)
                on { serializedData } doReturn "someSerializedData"
            }
            val expected = ImageResult(isFullyLoaded = true)
            stubHiddenNodeSlideshow(emptyList())
            reset(monitorImageResultUseCase)
            whenever(monitorImageResultUseCase(any(), any())).thenReturn(flowOf(expected))

            val result = initViewModel().monitorImageResult(node).toList()

            assertThat(result).containsExactly(expected)
            verify(monitorImageResultUseCase).invoke(node, false)
        }

    private fun stubHiddenNodeSlideshow(imageNodes: List<ImageNode>) =
        stubHiddenNodeSlideshow(flowOf(imageNodes))

    private fun stubHiddenNodeSlideshow(imageNodes: Flow<List<ImageNode>>) {
        val fetcher = mock<ImageNodeFetcher>()
        whenever(fetcher.monitorImageNodes(any())) doReturn imageNodes
        whenever(monitorSlideshowOrderSettingUseCase()) doReturn flowOf(SlideshowOrder.Newest)
        whenever(monitorSlideshowSpeedSettingUseCase()) doReturn flowOf()
        whenever(monitorSlideshowRepeatSettingUseCase()) doReturn flowOf()
        whenever(monitorSecureSlideshowTutorialShownUseCase()) doReturn flowOf(true)
        whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
            .thenReturn(ImagePreviewFetcherSource.DEFAULT)
        whenever(savedStateHandle.get<Long>(PARAMS_CURRENT_IMAGE_NODE_ID_VALUE))
            .thenReturn(1L)
        imageNodeFetchers[ImagePreviewFetcherSource.DEFAULT] = fetcher
    }

    private fun stubTimelineSlideshow(
        fetcher: ImageNodeFetcher,
        orderFlow: Flow<SlideshowOrder?>,
    ) {
        whenever(monitorSlideshowOrderSettingUseCase()) doReturn orderFlow
        whenever(monitorSlideshowSpeedSettingUseCase()) doReturn flowOf()
        whenever(monitorSlideshowRepeatSettingUseCase()) doReturn flowOf()
        whenever(monitorSecureSlideshowTutorialShownUseCase()) doReturn flowOf(true)
        whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
            .thenReturn(ImagePreviewFetcherSource.TIMELINE)
        whenever(savedStateHandle.get<Long>(PARAMS_CURRENT_IMAGE_NODE_ID_VALUE))
            .thenReturn(1L)
        imageNodeFetchers[ImagePreviewFetcherSource.TIMELINE] = fetcher
    }

    private fun imageNode(
        id: Long,
        modificationTime: Long,
        isMarkedSensitive: Boolean = false,
        isSensitiveInherited: Boolean = false,
    ): ImageNode {
        val imageType = mock<StaticImageFileTypeInfo>()
        return mock {
            on { this.id } doReturn NodeId(id)
            on { type } doReturn imageType
            on { hasThumbnail } doReturn true
            on { this.modificationTime } doReturn modificationTime
            on { this.isMarkedSensitive } doReturn isMarkedSensitive
            on { this.isSensitiveInherited } doReturn isSensitiveInherited
        }
    }
}
