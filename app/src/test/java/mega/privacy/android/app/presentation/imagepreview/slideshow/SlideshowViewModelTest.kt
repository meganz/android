@file:OptIn(ExperimentalCoroutinesApi::class)

package mega.privacy.android.app.presentation.imagepreview.slideshow

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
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
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.slideshow.SlideshowOrder
import mega.privacy.android.domain.usecase.MonitorSlideshowOrderSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowRepeatSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowSpeedSettingUseCase
import mega.privacy.android.domain.usecase.file.CheckFileUriUseCase
import mega.privacy.android.domain.usecase.imagepreview.ClearImageResultUseCase
import mega.privacy.android.domain.usecase.imagepreview.GetImageFromFileUseCase
import mega.privacy.android.domain.usecase.imagepreview.GetImageUseCase
import mega.privacy.android.domain.usecase.node.AddImageTypeUseCase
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
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SlideshowViewModelTest {

    private val savedStateHandle = mock<SavedStateHandle>()
    private val imageNodeFetchers =
        mutableMapOf<ImagePreviewFetcherSource, ImageNodeFetcher>()
    private val addImageTypeUseCase: AddImageTypeUseCase = mock()
    private val getImageUseCase: GetImageUseCase = mock()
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

    @BeforeEach
    fun resetHiddenNodeMocks() {
        reset(monitorShowHiddenItemsUseCase, monitorHiddenNodesEnabledUseCase)
        whenever(monitorShowHiddenItemsUseCase()) doReturn flowOf(false)
        whenever(monitorHiddenNodesEnabledUseCase()) doReturn flowOf(false)
    }

    private fun initViewModel() = SlideshowViewModel(
        savedStateHandle = savedStateHandle,
        imageNodeFetchers = imageNodeFetchers,
        addImageTypeUseCase = addImageTypeUseCase,
        getImageUseCase = getImageUseCase,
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
