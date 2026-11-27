@file:OptIn(ExperimentalCoroutinesApi::class)

package mega.privacy.android.app.presentation.imagepreview.slideshow

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.StateEventWithContentTriggered
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.components.largebundle.LargeBundleHolder
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.IMAGE_NODE_FETCHER_SOURCE
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.PARAMS_CURRENT_IMAGE_NODE_ID_VALUE
import mega.privacy.android.app.presentation.imagepreview.fetcher.ImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewFetcherSource
import mega.privacy.android.app.presentation.imagepreview.slideshow.video.SlideshowVideoPlaybackState
import mega.privacy.android.app.presentation.imagepreview.slideshow.video.SlideshowVideoPlayer
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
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
import mega.privacy.android.domain.usecase.MonitorSlideshowVideoSoundSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowVideosSettingUseCase
import mega.privacy.android.domain.usecase.SaveSlideshowVideoSoundSettingUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.file.CheckFileUriUseCase
import mega.privacy.android.domain.usecase.imagepreview.ClearImageResultUseCase
import mega.privacy.android.domain.usecase.imagepreview.GetImageFromFileUseCase
import mega.privacy.android.domain.usecase.imagepreview.MonitorImageResultUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.slideshow.IsSlideshowVideoPreloadLimitedUseCase
import mega.privacy.android.domain.usecase.slideshow.MonitorSecureSlideshowTutorialShownUseCase
import mega.privacy.android.domain.usecase.slideshow.SetSecureSlideshowTutorialShownUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import kotlin.time.Duration.Companion.milliseconds
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.ParameterizedTest
import mega.privacy.android.domain.usecase.node.GetNodeIdFromBase64UseCase
import mega.privacy.android.domain.usecase.slideshow.GetSlideshowAutoplayOptionsUseCase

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
    private val monitorSlideshowVideoSoundSettingUseCase: MonitorSlideshowVideoSoundSettingUseCase =
        mock()
    private val saveSlideshowVideoSoundSettingUseCase: SaveSlideshowVideoSoundSettingUseCase =
        mock()
    private val isSlideshowVideoPreloadLimitedUseCase: IsSlideshowVideoPreloadLimitedUseCase =
        mock()
    private val getNodeIdFromBase64UseCase: GetNodeIdFromBase64UseCase = mock()
    private val videoPlayer: SlideshowVideoPlayer = mock()
    private val videoState = MutableStateFlow(SlideshowVideoPlaybackState())

    @BeforeEach
    fun resetAutoplay() {
        reset(getNodeIdFromBase64UseCase)
        stubAutoplay(null)
    }

    @BeforeEach
    fun resetHiddenNodeMocks() {
        reset(monitorShowHiddenItemsUseCase, monitorHiddenNodesEnabledUseCase)
        whenever(monitorShowHiddenItemsUseCase()) doReturn flowOf(false)
        whenever(monitorHiddenNodesEnabledUseCase()) doReturn flowOf(false)
    }

    @BeforeEach
    fun resetVideoMocks() {
        reset(
            monitorSlideshowVideosSettingUseCase,
            getFeatureFlagValueUseCase,
            monitorSlideshowVideoSoundSettingUseCase,
            saveSlideshowVideoSoundSettingUseCase,
            isSlideshowVideoPreloadLimitedUseCase,
            videoPlayer,
        )
        stubVideos(isFeatureEnabled = false, videosSetting = flowOf(null))
        videoState.value = SlideshowVideoPlaybackState()
        whenever(videoPlayer.state) doReturn videoState
        whenever(monitorSlideshowVideoSoundSettingUseCase()) doReturn flowOf(null)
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
        monitorSlideshowVideoSoundSettingUseCase = monitorSlideshowVideoSoundSettingUseCase,
        saveSlideshowVideoSoundSettingUseCase = saveSlideshowVideoSoundSettingUseCase,
        isSlideshowVideoPreloadLimitedUseCase = isSlideshowVideoPreloadLimitedUseCase,
        getSlideshowAutoplayOptionsUseCase = GetSlideshowAutoplayOptionsUseCase(),
        getNodeIdFromBase64UseCase = getNodeIdFromBase64UseCase,
        videoPlayer = videoPlayer,
    )

    @Test
    fun `test that the link options replace the saved settings when the slideshow has an autoplay value`() =
        runTest {
            val newest = imageNode(id = 1L, modificationTime = 200L)
            val oldest = imageNode(id = 2L, modificationTime = 100L)
            stubHiddenNodeSlideshow(listOf(newest, oldest))
            whenever(monitorSlideshowSpeedSettingUseCase()) doReturn flowOf(SlideshowSpeed.Slow)
            whenever(monitorSlideshowRepeatSettingUseCase()) doReturn flowOf(true)
            stubAutoplay("fast,norepeat")

            val underTest = initViewModel()
            advanceUntilIdle()

            with(underTest.state.value) {
                assertThat(order).isEqualTo(SlideshowOrder.Oldest)
                assertThat(speed).isEqualTo(SlideshowSpeed.Fast)
                assertThat(repeat).isFalse()
                assertThat(imageNodes).containsExactly(oldest, newest).inOrder()
                assertThat(currentImageNode).isEqualTo(oldest)
                assertThat(isPlaying).isFalse()
            }
        }

    @Test
    fun `test that the slideshow plays on open when the autoplay value has autostart`() = runTest {
        stubHiddenNodeSlideshow(listOf(imageNode(id = 1L, modificationTime = 100L)))
        stubAutoplay("autostart")

        val underTest = initViewModel()
        advanceUntilIdle()

        assertThat(underTest.state.value.isPlaying).isTrue()
    }

    @Test
    fun `test that the first slide is the startat node when the autoplay value has startat`() =
        runTest {
            val first = imageNode(id = 1L, modificationTime = 100L)
            val startAt = imageNode(id = 2L, modificationTime = 200L)
            stubHiddenNodeSlideshow(listOf(first, startAt))
            stubAutoplay("startat=AAAAAAAA")
            getNodeIdFromBase64UseCase.stub {
                onBlocking { invoke("AAAAAAAA") } doReturn NodeId(2L)
            }

            val underTest = initViewModel()
            advanceUntilIdle()

            assertThat(underTest.state.value.currentImageNode).isEqualTo(startAt)
            assertThat(underTest.state.value.currentImageNodeIndex).isEqualTo(1)
        }

    @ParameterizedTest(name = "autoplay: {0}, videos included: {1}")
    @CsvSource("playvideo, true", "1, false")
    fun `test that the autoplay value decides whether videos are included`(
        autoplay: String,
        expected: Boolean,
    ) = runTest {
        val image = imageNode(id = 1L, modificationTime = 100L)
        val video = videoNode(id = 2L, modificationTime = 200L)
        stubHiddenNodeSlideshow(listOf(image, video))
        stubVideos(isFeatureEnabled = true, videosSetting = flowOf(!expected))
        stubAutoplay(autoplay)

        val underTest = initViewModel()
        advanceUntilIdle()

        assertThat(underTest.state.value.includeVideos).isEqualTo(expected)
    }

    @Test
    fun `test that a setting the user changes during the slideshow replaces the link option`() =
        runTest {
            stubHiddenNodeSlideshow(listOf(imageNode(id = 1L, modificationTime = 100L)))
            val speedSetting = MutableStateFlow<SlideshowSpeed?>(SlideshowSpeed.Normal)
            whenever(monitorSlideshowSpeedSettingUseCase()) doReturn speedSetting
            stubAutoplay("fast")

            val underTest = initViewModel()
            advanceUntilIdle()
            assertThat(underTest.state.value.speed).isEqualTo(SlideshowSpeed.Fast)

            speedSetting.value = SlideshowSpeed.Slow
            advanceUntilIdle()

            assertThat(underTest.state.value.speed).isEqualTo(SlideshowSpeed.Slow)
        }

    private fun stubAutoplay(autoplay: String?) {
        whenever(savedStateHandle.get<String>(SLIDESHOW_AUTOPLAY)).thenReturn(autoplay)
    }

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
    fun `test that videos are included when the videos setting was never set`() = runTest {
        val image = imageNode(id = 1L, modificationTime = 100L)
        val video = videoNode(id = 2L, modificationTime = 200L)
        stubHiddenNodeSlideshow(listOf(image, video))
        stubVideos(isFeatureEnabled = true, videosSetting = flowOf(null))

        val underTest = initViewModel()
        advanceUntilIdle()

        assertThat(underTest.state.value.imageNodes).containsExactly(image, video)
        assertThat(underTest.state.value.includeVideos).isTrue()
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

    @Test
    fun `test that advanceToPage is triggered with the next page when an image and the next slide are ready`() =
        runTest {
            val first = imageNode(id = 1L, modificationTime = 200L)
            val second = imageNode(id = 2L, modificationTime = 100L)
            stubHiddenNodeSlideshow(listOf(first, second))
            whenever(monitorSlideshowRepeatSettingUseCase()) doReturn flowOf(true)

            val underTest = initViewModel()
            advanceUntilIdle()
            underTest.setNodeReady(NodeId(1L), true)
            underTest.setNodeReady(NodeId(2L), true)
            advanceUntilIdle()

            assertThat(underTest.state.value.advanceToPage.triggeredPage()).isEqualTo(1)
        }

    @Test
    fun `test that advanceToPage is not triggered when the next slide is not ready`() = runTest {
        val first = imageNode(id = 1L, modificationTime = 200L)
        val second = imageNode(id = 2L, modificationTime = 100L)
        stubHiddenNodeSlideshow(listOf(first, second))
        whenever(monitorSlideshowRepeatSettingUseCase()) doReturn flowOf(true)

        val underTest = initViewModel()
        advanceUntilIdle()
        underTest.setNodeReady(NodeId(1L), true)
        advanceUntilIdle()

        assertThat(underTest.state.value.advanceToPage.triggeredPage()).isNull()
    }

    @Test
    fun `test that advanceToPage is not triggered when the slideshow is paused`() = runTest {
        val first = imageNode(id = 1L, modificationTime = 200L)
        val second = imageNode(id = 2L, modificationTime = 100L)
        stubHiddenNodeSlideshow(listOf(first, second))

        val underTest = initViewModel()
        advanceUntilIdle()
        underTest.updateIsPlaying(false)
        underTest.setNodeReady(NodeId(1L), true)
        underTest.setNodeReady(NodeId(2L), true)
        advanceUntilIdle()

        assertThat(underTest.state.value.advanceToPage.triggeredPage()).isNull()
    }

    @Test
    fun `test that advanceToPage is not triggered when the slideshow is in the background`() =
        runTest {
            val first = imageNode(id = 1L, modificationTime = 200L)
            val second = imageNode(id = 2L, modificationTime = 100L)
            stubHiddenNodeSlideshow(listOf(first, second))

            val underTest = initViewModel()
            advanceUntilIdle()
            underTest.onBackground()
            underTest.setNodeReady(NodeId(1L), true)
            underTest.setNodeReady(NodeId(2L), true)
            advanceUntilIdle()

            assertThat(underTest.state.value.advanceToPage.triggeredPage()).isNull()
        }

    @Test
    fun `test that onAdvanceConsumed consumes advanceToPage`() = runTest {
        val first = imageNode(id = 1L, modificationTime = 200L)
        val second = imageNode(id = 2L, modificationTime = 100L)
        stubHiddenNodeSlideshow(listOf(first, second))
        val underTest = initViewModel()
        advanceUntilIdle()
        underTest.setNodeReady(NodeId(1L), true)
        underTest.setNodeReady(NodeId(2L), true)
        advanceUntilIdle()

        underTest.onAdvanceConsumed()

        assertThat(underTest.state.value.advanceToPage.triggeredPage()).isNull()
    }

    @Test
    fun `test that advanceToPage is not triggered for a video until it ends`() = runTest {
        stubVideoThenImageSlideshow()

        val underTest = initViewModel()
        advanceUntilIdle()
        underTest.setNodeReady(NodeId(1L), true)
        underTest.setNodeReady(NodeId(2L), true)
        advanceUntilIdle()

        assertThat(underTest.state.value.advanceToPage.triggeredPage()).isNull()
    }

    @Test
    fun `test that advanceToPage is triggered with the next page when a video ends`() = runTest {
        stubVideoThenImageSlideshow()

        val underTest = initViewModel()
        advanceUntilIdle()
        videoState.value = SlideshowVideoPlaybackState(endedNodeId = NodeId(1L))
        advanceUntilIdle()

        assertThat(underTest.state.value.advanceToPage.triggeredPage()).isEqualTo(1)
    }

    @Test
    fun `test that advanceToPage is triggered after the slideshow speed when a video fails`() =
        runTest {
            stubVideoThenImageSlideshow()

            val underTest = initViewModel()
            advanceUntilIdle()
            videoState.value = SlideshowVideoPlaybackState(failedNodeIds = setOf(NodeId(1L)))
            runCurrent()
            assertThat(underTest.state.value.advanceToPage.triggeredPage()).isNull()

            advanceUntilIdle()

            assertThat(underTest.state.value.advanceToPage.triggeredPage()).isEqualTo(1)
        }

    @Test
    fun `test that the slideshow pauses when the last video ends and repeat is off`() = runTest {
        stubImageThenVideoSlideshowOnVideo()

        val underTest = initViewModel()
        advanceUntilIdle()
        videoState.value = SlideshowVideoPlaybackState(endedNodeId = NodeId(1L))
        advanceUntilIdle()

        assertThat(underTest.state.value.isPlaying).isFalse()
        assertThat(underTest.state.value.advanceToPage.triggeredPage()).isNull()
    }

    @Test
    fun `test that advanceToPage is triggered with the first page when the slideshow plays again after the last video ended`() =
        runTest {
            stubImageThenVideoSlideshowOnVideo()
            val underTest = initViewModel()
            advanceUntilIdle()
            videoState.value = SlideshowVideoPlaybackState(endedNodeId = NodeId(1L))
            advanceUntilIdle()

            underTest.updateIsPlaying(true)
            advanceUntilIdle()

            assertThat(underTest.state.value.advanceToPage.triggeredPage()).isEqualTo(0)
        }

    @Test
    fun `test that the player holds the video on screen and plays it when its page settles`() =
        runTest {
            val video = stubVideoThenImageSlideshow()

            val underTest = initViewModel()
            advanceUntilIdle()
            underTest.onPageSettled(0)
            advanceUntilIdle()

            verify(videoPlayer, atLeastOnce())
                .setUpcoming(listOf(video), ImagePreviewFetcherSource.DEFAULT)
            verify(videoPlayer).play(NodeId(1L))
        }

    @Test
    fun `test that the player holds a video two slides ahead when the preload is not limited`() =
        runTest {
            val video = stubTwoImagesThenVideoSlideshow()

            initViewModel()
            advanceUntilIdle()

            verify(videoPlayer, atLeastOnce())
                .setUpcoming(listOf(video), ImagePreviewFetcherSource.DEFAULT)
        }

    @Test
    fun `test that the player does not hold a video two slides ahead when the preload is limited`() =
        runTest {
            val video = stubTwoImagesThenVideoSlideshow()
            isSlideshowVideoPreloadLimitedUseCase.stub { onBlocking { invoke() } doReturn true }

            initViewModel()
            advanceUntilIdle()

            verify(videoPlayer, never())
                .setUpcoming(listOf(video), ImagePreviewFetcherSource.DEFAULT)
            verify(videoPlayer, atLeastOnce())
                .setUpcoming(emptyList(), ImagePreviewFetcherSource.DEFAULT)
        }

    @Test
    fun `test that the player holds a video two slides ahead when reading the preload limit fails`() =
        runTest {
            val video = stubTwoImagesThenVideoSlideshow()
            isSlideshowVideoPreloadLimitedUseCase.stub {
                onBlocking { invoke() } doThrow RuntimeException()
            }

            initViewModel()
            advanceUntilIdle()

            verify(videoPlayer, atLeastOnce())
                .setUpcoming(listOf(video), ImagePreviewFetcherSource.DEFAULT)
        }

    @Test
    fun `test that the video is not played before its page settles`() = runTest {
        stubVideoThenImageSlideshow()

        initViewModel()
        advanceUntilIdle()

        verify(videoPlayer, never()).play(any())
    }

    @Test
    fun `test that the video is paused when the slideshow is paused`() = runTest {
        stubVideoThenImageSlideshow()
        val underTest = initViewModel()
        advanceUntilIdle()
        underTest.onPageSettled(0)
        advanceUntilIdle()
        clearInvocations(videoPlayer)

        underTest.updateIsPlaying(false)
        advanceUntilIdle()

        verify(videoPlayer).pause()
        verify(videoPlayer, never()).play(any())
    }

    @Test
    fun `test that the video is paused when the slideshow goes to the background`() = runTest {
        stubVideoThenImageSlideshow()
        val underTest = initViewModel()
        advanceUntilIdle()
        underTest.onPageSettled(0)
        advanceUntilIdle()
        clearInvocations(videoPlayer)

        underTest.onBackground()
        advanceUntilIdle()

        verify(videoPlayer).pause()
    }

    @Test
    fun `test that the player prepares the next video while an image is on screen`() = runTest {
        val image = imageNode(id = 1L, modificationTime = 200L)
        val video = videoNode(id = 2L, modificationTime = 100L)
        stubHiddenNodeSlideshow(listOf(image, video))
        stubVideos(isFeatureEnabled = true, videosSetting = flowOf(true))

        initViewModel()
        advanceUntilIdle()

        verify(videoPlayer, atLeastOnce())
            .setUpcoming(listOf(video), ImagePreviewFetcherSource.DEFAULT)
        verify(videoPlayer, never()).play(any())
    }

    @Test
    fun `test that the player sound follows the video sound setting`() = runTest {
        stubHiddenNodeSlideshow(listOf(imageNode(id = 1L, modificationTime = 100L)))
        whenever(monitorSlideshowVideoSoundSettingUseCase()) doReturn flowOf(false)

        val underTest = initViewModel()
        advanceUntilIdle()

        verify(videoPlayer).setSoundEnabled(false)
        assertThat(underTest.state.value.isVideoSoundEnabled).isFalse()
    }

    @Test
    fun `test that the player sound is on when the video sound setting was never set`() = runTest {
        stubHiddenNodeSlideshow(listOf(imageNode(id = 1L, modificationTime = 100L)))

        val underTest = initViewModel()
        advanceUntilIdle()

        verify(videoPlayer).setSoundEnabled(true)
        assertThat(underTest.state.value.isVideoSoundEnabled).isTrue()
    }

    @Test
    fun `test that toggleVideoSound saves sound off when the sound is on`() = runTest {
        stubHiddenNodeSlideshow(listOf(imageNode(id = 1L, modificationTime = 100L)))
        whenever(monitorSlideshowVideoSoundSettingUseCase()) doReturn flowOf(true)
        val underTest = initViewModel()
        advanceUntilIdle()

        underTest.toggleVideoSound()
        advanceUntilIdle()

        verify(saveSlideshowVideoSoundSettingUseCase).invoke(false)
    }

    @Test
    fun `test that toggleVideoSound saves sound on when the sound is off`() = runTest {
        stubHiddenNodeSlideshow(listOf(imageNode(id = 1L, modificationTime = 100L)))
        whenever(monitorSlideshowVideoSoundSettingUseCase()) doReturn flowOf(false)
        val underTest = initViewModel()
        advanceUntilIdle()

        underTest.toggleVideoSound()
        advanceUntilIdle()

        verify(saveSlideshowVideoSoundSettingUseCase).invoke(true)
    }

    @Test
    fun `test that toggleVideoSound does not fail when saving throws`() = runTest {
        stubHiddenNodeSlideshow(listOf(imageNode(id = 1L, modificationTime = 100L)))
        saveSlideshowVideoSoundSettingUseCase.stub {
            onBlocking { invoke(false) } doThrow RuntimeException()
        }
        val underTest = initViewModel()
        advanceUntilIdle()

        underTest.toggleVideoSound()
        advanceUntilIdle()

        verify(saveSlideshowVideoSoundSettingUseCase).invoke(false)
        assertThat(underTest.state.value.isVideoSoundEnabled).isTrue()
    }

    @Test
    fun `test that advanceToPage is triggered only after the slideshow speed for an image`() =
        runTest {
            val first = imageNode(id = 1L, modificationTime = 200L)
            val second = imageNode(id = 2L, modificationTime = 100L)
            stubHiddenNodeSlideshow(listOf(first, second))
            whenever(monitorSlideshowSpeedSettingUseCase()) doReturn flowOf(SlideshowSpeed.Fast)
            val underTest = initViewModel()
            runCurrent()
            underTest.setNodeReady(NodeId(1L), true)
            underTest.setNodeReady(NodeId(2L), true)

            advanceTimeBy(SlideshowSpeed.Fast.duration - 1.milliseconds)
            runCurrent()
            assertThat(underTest.state.value.advanceToPage.triggeredPage()).isNull()

            advanceTimeBy(1.milliseconds)
            runCurrent()
            assertThat(underTest.state.value.advanceToPage.triggeredPage()).isEqualTo(1)
        }

    @Test
    fun `test that advanceToPage is triggered with the first page from the last image when repeat is on`() =
        runTest {
            val first = imageNode(id = 2L, modificationTime = 200L)
            val last = imageNode(id = 1L, modificationTime = 100L)
            stubHiddenNodeSlideshow(listOf(first, last))
            whenever(monitorSlideshowRepeatSettingUseCase()) doReturn flowOf(true)

            val underTest = initViewModel()
            advanceUntilIdle()
            underTest.setNodeReady(NodeId(1L), true)
            underTest.setNodeReady(NodeId(2L), true)
            advanceUntilIdle()

            assertThat(underTest.state.value.currentImageNodeIndex).isEqualTo(1)
            assertThat(underTest.state.value.advanceToPage.triggeredPage()).isEqualTo(0)
        }

    @Test
    fun `test that advanceToPage is not triggered for a slideshow with one image`() = runTest {
        stubHiddenNodeSlideshow(listOf(imageNode(id = 1L, modificationTime = 100L)))
        whenever(monitorSlideshowRepeatSettingUseCase()) doReturn flowOf(true)

        val underTest = initViewModel()
        advanceUntilIdle()
        underTest.setNodeReady(NodeId(1L), true)
        advanceUntilIdle()

        assertThat(underTest.state.value.advanceToPage.triggeredPage()).isNull()
    }

    @Test
    fun `test that the image delay starts again when the slideshow returns to the foreground`() =
        runTest {
            val first = imageNode(id = 1L, modificationTime = 200L)
            val second = imageNode(id = 2L, modificationTime = 100L)
            stubHiddenNodeSlideshow(listOf(first, second))
            whenever(monitorSlideshowSpeedSettingUseCase()) doReturn flowOf(SlideshowSpeed.Fast)
            val underTest = initViewModel()
            runCurrent()
            underTest.setNodeReady(NodeId(1L), true)
            underTest.setNodeReady(NodeId(2L), true)
            advanceTimeBy(SlideshowSpeed.Fast.duration - 1.milliseconds)

            underTest.onBackground()
            advanceTimeBy(SlideshowSpeed.Fast.duration)
            runCurrent()
            assertThat(underTest.state.value.advanceToPage.triggeredPage()).isNull()

            underTest.onForeground()
            advanceTimeBy(SlideshowSpeed.Fast.duration - 1.milliseconds)
            runCurrent()
            assertThat(underTest.state.value.advanceToPage.triggeredPage()).isNull()

            advanceTimeBy(1.milliseconds)
            runCurrent()
            assertThat(underTest.state.value.advanceToPage.triggeredPage()).isEqualTo(1)
        }

    @Test
    fun `test that onBackground drops an advance that the screen has not carried out`() = runTest {
        val first = imageNode(id = 1L, modificationTime = 200L)
        val second = imageNode(id = 2L, modificationTime = 100L)
        stubHiddenNodeSlideshow(listOf(first, second))
        val underTest = initViewModel()
        advanceUntilIdle()
        underTest.setNodeReady(NodeId(1L), true)
        underTest.setNodeReady(NodeId(2L), true)
        advanceUntilIdle()
        assertThat(underTest.state.value.advanceToPage.triggeredPage()).isEqualTo(1)

        underTest.onBackground()

        assertThat(underTest.state.value.advanceToPage.triggeredPage()).isNull()
    }

    @Test
    fun `test that advanceToPage is not triggered again for an ended video when the next slide becomes ready`() =
        runTest {
            stubVideoThenImageSlideshow()
            val underTest = initViewModel()
            advanceUntilIdle()
            videoState.value = SlideshowVideoPlaybackState(endedNodeId = NodeId(1L))
            advanceUntilIdle()
            underTest.onAdvanceConsumed()

            underTest.setNodeReady(NodeId(2L), false)
            underTest.setNodeReady(NodeId(2L), true)
            advanceUntilIdle()

            assertThat(underTest.state.value.advanceToPage.triggeredPage()).isNull()
        }

    @Test
    fun `test that a single video is replayed when it ends and repeat is on`() = runTest {
        val video = videoNode(id = 1L, modificationTime = 100L)
        stubHiddenNodeSlideshow(listOf(video))
        stubVideos(isFeatureEnabled = true, videosSetting = flowOf(true))
        whenever(monitorSlideshowRepeatSettingUseCase()) doReturn flowOf(true)
        val underTest = initViewModel()
        advanceUntilIdle()

        videoState.value = SlideshowVideoPlaybackState(endedNodeId = NodeId(1L))
        advanceUntilIdle()

        verify(videoPlayer).replay(NodeId(1L))
        assertThat(underTest.state.value.advanceToPage.triggeredPage()).isNull()
    }

    @Test
    fun `test that the slideshow pauses when the player is paused by the system`() = runTest {
        stubVideoThenImageSlideshow()
        val underTest = initViewModel()
        advanceUntilIdle()
        assertThat(underTest.state.value.isPlaying).isTrue()

        videoState.value = SlideshowVideoPlaybackState(isPausedBySystem = true)
        advanceUntilIdle()

        assertThat(underTest.state.value.isPlaying).isFalse()
    }

    @Test
    fun `test that a video that is not on screen is put back at its start when an image is on screen`() =
        runTest {
            val image = imageNode(id = 1L, modificationTime = 200L)
            val video = videoNode(id = 2L, modificationTime = 100L)
            stubHiddenNodeSlideshow(listOf(image, video))
            stubVideos(isFeatureEnabled = true, videosSetting = flowOf(true))

            initViewModel()
            advanceUntilIdle()

            verify(videoPlayer, atLeastOnce()).rewindVideoNotOnScreen(null)
        }

    @Test
    fun `test that the video on screen is not put back at its start`() = runTest {
        stubVideoThenImageSlideshow()

        initViewModel()
        advanceUntilIdle()

        verify(videoPlayer, atLeastOnce()).rewindVideoNotOnScreen(NodeId(1L))
    }

    @Test
    fun `test that state exposes the playback state of the video player`() = runTest {
        stubVideoThenImageSlideshow()
        val underTest = initViewModel()
        advanceUntilIdle()
        val playback = SlideshowVideoPlaybackState(
            currentNodeId = NodeId(1L),
            isFirstFrameRendered = true,
            aspectRatio = 1.5f,
        )

        videoState.value = playback
        advanceUntilIdle()

        assertThat(underTest.state.value.video).isEqualTo(playback)
    }

    private fun stubVideoThenImageSlideshow(): ImageNode {
        val video = videoNode(id = 1L, modificationTime = 200L)
        val image = imageNode(id = 2L, modificationTime = 100L)
        stubHiddenNodeSlideshow(listOf(video, image))
        stubVideos(isFeatureEnabled = true, videosSetting = flowOf(true))
        return video
    }

    private fun stubTwoImagesThenVideoSlideshow(): ImageNode {
        val image1 = imageNode(id = 1L, modificationTime = 300L)
        val image2 = imageNode(id = 2L, modificationTime = 200L)
        val video = videoNode(id = 3L, modificationTime = 100L)
        stubHiddenNodeSlideshow(listOf(image1, image2, video))
        stubVideos(isFeatureEnabled = true, videosSetting = flowOf(true))
        return video
    }

    private fun stubImageThenVideoSlideshowOnVideo() {
        val image = imageNode(id = 2L, modificationTime = 200L)
        val video = videoNode(id = 1L, modificationTime = 100L)
        stubHiddenNodeSlideshow(listOf(image, video))
        stubVideos(isFeatureEnabled = true, videosSetting = flowOf(true))
    }

    private fun StateEventWithContent<Int>.triggeredPage(): Int? =
        (this as? StateEventWithContentTriggered<Int>)?.content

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
