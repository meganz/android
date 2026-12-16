@file:OptIn(ExperimentalCoroutinesApi::class)

package mega.privacy.android.app.presentation.photos.imagepreview

import mega.privacy.android.domain.entity.media.SystemAlbum
import mega.privacy.android.domain.entity.media.MediaTimelineFilter
import mega.privacy.android.app.presentation.photos.albums.model.AlbumType
import mega.privacy.android.app.presentation.imagepreview.fetcher.AlbumContentImageNodeFetcher
import mega.privacy.android.feature.photos.presentation.albums.model.GifSystemAlbum
import mega.privacy.android.feature.photos.presentation.albums.model.FavouriteSystemAlbum
import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentConsumed
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.R
import mega.privacy.android.app.components.largebundle.LargeBundleHolder
import mega.privacy.android.app.domain.usecase.GetNodeByHandle
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewVideoLauncher
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel
import android.os.Bundle
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.FETCHER_PARAMS
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.IMAGE_NODE_FETCHER_SOURCE
import mega.privacy.android.app.presentation.imagepreview.fetcher.TimelineImageNodeFetcher
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.IMAGE_PREVIEW_MENU_OPTIONS
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.IMAGE_PREVIEW_PUBLIC_LINK_URL
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.PARAMS_CURRENT_IMAGE_NODE_ID_VALUE
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.PARAMS_CURRENT_IMAGE_NODE_INDEX
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.PARAMS_CURRENT_IMAGE_NODE_TOTAL_COUNT
import mega.privacy.android.app.presentation.imagepreview.fetcher.ImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.fetcher.OfflineImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.fetcher.TimelineImagePreviewManager
import mega.privacy.android.app.presentation.imagepreview.menu.ImagePreviewMenu
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewFetcherSource
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewMenuSource
import mega.privacy.android.app.presentation.imagepreview.model.PhotoEditorRequest
import mega.privacy.android.app.triggeredContent
import mega.privacy.android.shared.nodes.mapper.message.NodeMoveRequestMessageMapper
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.account.AccountDetail
import mega.privacy.android.domain.entity.account.AccountLevelDetail
import mega.privacy.android.domain.entity.imageviewer.ImageResult
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.MoveRequestResult
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeNameCollisionType
import mega.privacy.android.domain.entity.node.NodeNameCollisionWithActionResult
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.GetBusinessStatusUseCase
import mega.privacy.android.domain.usecase.IsHiddenNodesOnboardedUseCase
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
import mega.privacy.android.shared.nodes.dialog.removelink.RemovePublicLinkResultMapper
import mega.privacy.android.shared.resources.R as sharedResR
import nz.mega.sdk.MegaNode
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.isNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.never
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking
import java.io.File
import kotlin.time.Duration
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.Arguments
import java.util.stream.Stream
import org.mockito.kotlin.doAnswer
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.usecase.MonitorSlideshowVideosSettingUseCase

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ImagePreviewViewModelTest {
    private lateinit var underTest: ImagePreviewViewModel

    private val savedStateHandle = mock<SavedStateHandle>()
    private val imageNodeFetchers = mutableMapOf<ImagePreviewFetcherSource, ImageNodeFetcher>()
    private val imagePreviewMenuMap = mutableMapOf<ImagePreviewMenuSource, ImagePreviewMenu>()
    private val monitorSlideshowVideosSettingUseCase = mock<MonitorSlideshowVideosSettingUseCase>()
    private val addImageTypeUseCase: AddImageTypeUseCase = mock()
    private val monitorImageResultUseCase: MonitorImageResultUseCase = mock()
    private val getImageFromFileUseCase: GetImageFromFileUseCase = mock()
    private val checkChatNodesNameCollisionAndCopyUseCase: CheckChatNodesNameCollisionAndCopyUseCase =
        mock()
    private val checkNodesNameCollisionWithActionUseCase: CheckNodesNameCollisionWithActionUseCase =
        mock()
    private val addFavouritesUseCase: AddFavouritesUseCase = mock()
    private val removeFavouritesUseCase: RemoveFavouritesUseCase = mock()
    private val removeOfflineNodeUseCase: RemoveOfflineNodeUseCase = mock()
    private val monitorOfflineNodeUpdatesUseCase: MonitorOfflineNodeUpdatesUseCase = mock()
    private val isAvailableOfflineUseCase: IsAvailableOfflineUseCase = mock()
    private val disableExportNodesUseCase: DisableExportNodesUseCase = mock()
    private val removePublicLinkResultMapper: RemovePublicLinkResultMapper = mock()
    private val checkUri: CheckFileUriUseCase = mock()
    private val moveNodesToRubbishUseCase: MoveNodesToRubbishUseCase = mock()
    private val nodeMoveRequestMessageMapper: NodeMoveRequestMessageMapper = mock()
    private val getPublicChildNodeFromIdUseCase: GetPublicChildNodeFromIdUseCase = mock()
    private val getPublicNodeFromSerializedDataUseCase: GetPublicNodeFromSerializedDataUseCase =
        mock()
    private val deleteNodesUseCase: DeleteNodesUseCase = mock()
    private val updateNodeSensitiveUseCase: UpdateNodeSensitiveUseCase = mock()
    private val imagePreviewVideoLauncher: ImagePreviewVideoLauncher = mock()
    private val monitorAccountDetailUseCase: MonitorAccountDetailUseCase = mock()
    private val isHiddenNodesOnboardedUseCase: IsHiddenNodesOnboardedUseCase = mock()
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase = mock()
    private val clearImageResultUseCase: ClearImageResultUseCase = mock()
    private val getBusinessStatusUseCase: GetBusinessStatusUseCase = mock()
    private val monitorConnectivityUseCase = Mockito.mock<MonitorConnectivityUseCase>()
    private val getNodeNameCollisionRenameNameUseCase: GetNodeNameCollisionRenameNameUseCase =
        mock()
    private val getNodeAccessPermission: GetNodeAccessPermission = mock()
    private val isNodeInBackupsUseCase: IsNodeInBackupsUseCase = mock()
    private val largeBundleHolder: LargeBundleHolder = mock()

    @Suppress("DEPRECATION")
    private val getNodeByHandle: GetNodeByHandle = mock()
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase = mock()
    private val isUserLoggedInUseCase: IsUserLoggedInUseCase = mock()
    private val isEditableImageUseCase = IsEditableImageUseCase()
    private val isEditableVideoUseCase = IsEditableVideoUseCase()
    private val monitorVideoEditorTooltipShownUseCase: MonitorVideoEditorTooltipShownUseCase =
        mock()
    private val setVideoEditorTooltipShownUseCase: SetVideoEditorTooltipShownUseCase = mock()
    private val monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase = mock()
    private val timelineImagePreviewManager: TimelineImagePreviewManager = mock()
    private var systemAlbums: Set<SystemAlbum> = emptySet()

    private val accountLevelDetail = mock<AccountLevelDetail> {
        on { accountType }.thenReturn(AccountType.PRO_III)
    }
    private val accountDetail = mock<AccountDetail> {
        on { levelDetail }.thenReturn(accountLevelDetail)
    }

    @BeforeEach
    fun setup() {
        systemAlbums = emptySet()
        wheneverBlocking { monitorShowHiddenItemsUseCase() }.thenReturn(flowOf(false))
        wheneverBlocking { monitorAccountDetailUseCase() }.thenReturn(flowOf(accountDetail))
        wheneverBlocking { isHiddenNodesOnboardedUseCase() }.thenReturn(false)
        whenever(monitorVideoEditorTooltipShownUseCase()).thenReturn(flowOf(true))
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))
        wheneverBlocking {
            timelineImagePreviewManager.initialize(any(), any(), any(), any(), any())
        }.thenReturn(0)
        initViewModel()
    }

    @AfterEach
    fun resetMocks() = reset(
        savedStateHandle,
        addImageTypeUseCase,
        monitorImageResultUseCase,
        getImageFromFileUseCase,
        checkNodesNameCollisionWithActionUseCase,
        checkChatNodesNameCollisionAndCopyUseCase,
        addFavouritesUseCase,
        removeFavouritesUseCase,
        removeOfflineNodeUseCase,
        monitorOfflineNodeUpdatesUseCase,
        isAvailableOfflineUseCase,
        disableExportNodesUseCase,
        removePublicLinkResultMapper,
        checkUri,
        moveNodesToRubbishUseCase,
        nodeMoveRequestMessageMapper,
        getPublicChildNodeFromIdUseCase,
        getPublicNodeFromSerializedDataUseCase,
        deleteNodesUseCase,
        updateNodeSensitiveUseCase,
        imagePreviewVideoLauncher,
        monitorAccountDetailUseCase,
        isHiddenNodesOnboardedUseCase,
        monitorShowHiddenItemsUseCase,
        getBusinessStatusUseCase,
        monitorConnectivityUseCase,
        getNodeNameCollisionRenameNameUseCase,
        getNodeAccessPermission,
        isNodeInBackupsUseCase,
        getNodeByHandle,
        getFeatureFlagValueUseCase,
        isUserLoggedInUseCase,
        monitorVideoEditorTooltipShownUseCase,
        setVideoEditorTooltipShownUseCase,
        timelineImagePreviewManager,
    ).also {
        imageNodeFetchers.clear()
        imagePreviewMenuMap.clear()
        reset(monitorSlideshowVideosSettingUseCase)
        underTest.consumeTransferEvent()
    }

    @ParameterizedTest(name = "flag {0}, videos setting {1}, source supports slideshow {2}")
    @MethodSource("slideshowMenuOnVideoCases")
    fun `test that isSlideshowMenuVisible on a video follows the flag the videos setting and the source`(
        isFlagEnabled: Boolean,
        videosSetting: Boolean?,
        isSlideshowSupported: Boolean,
        expected: Boolean,
    ) = runTest {
        val video = slideshowMenuNode(slideshowVideoType())
        stubSlideshowMenu(
            nodes = listOf(video, slideshowMenuNode(mock<StaticImageFileTypeInfo>(), id = 2L)),
            isSlideshowSupported = isSlideshowSupported,
        )
        whenever(monitorSlideshowVideosSettingUseCase()) doReturn flowOf(videosSetting)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.SlideshowVideoPlayback)) doReturn isFlagEnabled
        initViewModel()
        advanceUntilIdle()

        assertThat(underTest.isSlideshowMenuVisible(video)).isEqualTo(expected)
    }

    @Test
    fun `test that isSlideshowMenuVisible on an image does not depend on the videos setting`() =
        runTest {
            val image = slideshowMenuNode(mock<StaticImageFileTypeInfo>())
            stubSlideshowMenu(
                nodes = listOf(image, slideshowMenuNode(mock<StaticImageFileTypeInfo>(), id = 2L)),
                isSlideshowSupported = true,
            )
            initViewModel()
            advanceUntilIdle()

            assertThat(underTest.isSlideshowMenuVisible(image)).isTrue()
            verify(monitorSlideshowVideosSettingUseCase, never()).invoke()
        }

    @Test
    fun `test that isSlideshowMenuVisible on a video is false when there is only one page`() =
        runTest {
            val video = slideshowMenuNode(slideshowVideoType())
            stubSlideshowMenu(nodes = listOf(video), isSlideshowSupported = true)
            whenever(monitorSlideshowVideosSettingUseCase()) doReturn flowOf(true)
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SlideshowVideoPlayback)) doReturn true
            initViewModel()
            advanceUntilIdle()

            assertThat(underTest.isSlideshowMenuVisible(video)).isFalse()
        }

    @Test
    fun `test that isSlideshowMenuVisible on a video is false when reading the videos setting fails`() =
        runTest {
            val video = slideshowMenuNode(slideshowVideoType())
            stubSlideshowMenu(
                nodes = listOf(video, slideshowMenuNode(mock<StaticImageFileTypeInfo>(), id = 2L)),
                isSlideshowSupported = true,
            )
            whenever(monitorSlideshowVideosSettingUseCase()) doReturn flow { throw RuntimeException() }
            initViewModel()
            advanceUntilIdle()

            assertThat(underTest.isSlideshowMenuVisible(video)).isFalse()
        }

    @Test
    fun `test that isSlideshowMenuVisible is false on a video in a format that the slideshow does not play`() =
        runTest {
            val video = slideshowMenuNode(slideshowVideoType(isSupported = false))
            stubSlideshowMenu(
                nodes = listOf(video, slideshowMenuNode(mock<StaticImageFileTypeInfo>(), id = 2L)),
                isSlideshowSupported = true,
            )
            whenever(monitorSlideshowVideosSettingUseCase()) doReturn flowOf(true)
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SlideshowVideoPlayback)) doReturn true
            initViewModel()
            advanceUntilIdle()

            assertThat(underTest.isSlideshowMenuVisible(video)).isFalse()
        }

    @ParameterizedTest(name = "flag {0}")
    @ValueSource(booleans = [true, false])
    fun `test that isToolbarRevampEnabled follows the flag when the source is Cloud drive`(
        isFlagEnabled: Boolean,
    ) = runTest {
        whenever(savedStateHandle.get<ImagePreviewMenuSource>(IMAGE_PREVIEW_MENU_OPTIONS))
            .thenReturn(ImagePreviewMenuSource.CLOUD_DRIVE)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.MediaPreviewFloatingToolbar))
            .thenReturn(isFlagEnabled)

        initViewModel()

        underTest.state.test {
            assertThat(expectMostRecentItem().isToolbarRevampEnabled).isEqualTo(isFlagEnabled)
        }
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(
        value = ImagePreviewMenuSource::class,
        names = ["RUBBISH_BIN", "PUBLIC_FILE", "FOLDER_LINK", "ALBUM_SHARING", "CHAT", "OFFLINE", "FILE", "ZIP"],
    )
    fun `test that isToolbarRevampEnabled is false and the flag is not read when the source keeps the current bars`(
        source: ImagePreviewMenuSource,
    ) = runTest {
        whenever(savedStateHandle.get<ImagePreviewMenuSource>(IMAGE_PREVIEW_MENU_OPTIONS))
            .thenReturn(source)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.MediaPreviewFloatingToolbar))
            .thenReturn(true)
        clearInvocations(getFeatureFlagValueUseCase)

        initViewModel()

        underTest.state.test {
            assertThat(expectMostRecentItem().isToolbarRevampEnabled).isFalse()
        }
        verify(getFeatureFlagValueUseCase, never()).invoke(ApiFeatures.MediaPreviewFloatingToolbar)
    }

    @Test
    fun `test that isToolbarRevampEnabled is false when reading the flag fails`() = runTest {
        whenever(savedStateHandle.get<ImagePreviewMenuSource>(IMAGE_PREVIEW_MENU_OPTIONS))
            .thenReturn(ImagePreviewMenuSource.TIMELINE)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.MediaPreviewFloatingToolbar))
            .thenThrow(RuntimeException())

        initViewModel()

        underTest.state.test {
            assertThat(expectMostRecentItem().isToolbarRevampEnabled).isFalse()
        }
    }

    private fun slideshowVideoType(isSupported: Boolean = true) = mock<VideoFileTypeInfo> {
        on { this.isSupported } doReturn isSupported
    }

    private fun slideshowMenuNode(fileType: FileTypeInfo, id: Long = 1L) = mock<ImageNode> {
        on { this.id } doReturn NodeId(id)
        on { type } doReturn fileType
    }

    /**
     * Opens the viewer on [nodes] with a menu that shows the slideshow for every node that is
     * not a video, like the menus of the app.
     */
    private fun stubSlideshowMenu(nodes: List<ImageNode>, isSlideshowSupported: Boolean) {
        val fetcher = mock<ImageNodeFetcher>()
        whenever(fetcher.monitorImageNodes(any())) doReturn flowOf(nodes)
        imageNodeFetchers[ImagePreviewFetcherSource.CLOUD_DRIVE] = fetcher
        whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
            .thenReturn(ImagePreviewFetcherSource.CLOUD_DRIVE)
        whenever(savedStateHandle.get<ImagePreviewMenuSource>(IMAGE_PREVIEW_MENU_OPTIONS))
            .thenReturn(ImagePreviewMenuSource.CLOUD_DRIVE)
        imagePreviewMenuMap[ImagePreviewMenuSource.CLOUD_DRIVE] = mock<ImagePreviewMenu> {
            on { this.isSlideshowSupported } doReturn isSlideshowSupported
            onBlocking { isSlideshowMenuVisible(any()) } doAnswer {
                isSlideshowSupported &&
                        it.getArgument<ImageNode>(0).type !is VideoFileTypeInfo
            }
        }
    }

    private fun slideshowMenuOnVideoCases() = Stream.of(
        Arguments.of(true, true, true, true),
        Arguments.of(false, true, true, false),
        Arguments.of(true, false, true, false),
        Arguments.of(true, null, true, true),
        Arguments.of(true, true, false, false),
    )

    private fun initViewModel() {
        underTest = ImagePreviewViewModel(
            savedStateHandle = savedStateHandle,
            imageNodeFetchers = imageNodeFetchers,
            imagePreviewMenuMap = imagePreviewMenuMap,
            addImageTypeUseCase = addImageTypeUseCase,
            monitorImageResultUseCase = monitorImageResultUseCase,
            getImageFromFileUseCase = getImageFromFileUseCase,
            checkChatNodesNameCollisionAndCopyUseCase = checkChatNodesNameCollisionAndCopyUseCase,
            checkNodesNameCollisionWithActionUseCase = checkNodesNameCollisionWithActionUseCase,
            addFavouritesUseCase = addFavouritesUseCase,
            removeFavouritesUseCase = removeFavouritesUseCase,
            removeOfflineNodeUseCase = removeOfflineNodeUseCase,
            monitorOfflineNodeUpdatesUseCase = monitorOfflineNodeUpdatesUseCase,
            isAvailableOfflineUseCase = isAvailableOfflineUseCase,
            disableExportNodesUseCase = disableExportNodesUseCase,
            removePublicLinkResultMapper = removePublicLinkResultMapper,
            checkUri = checkUri,
            moveNodesToRubbishUseCase = moveNodesToRubbishUseCase,
            nodeMoveRequestMessageMapper = nodeMoveRequestMessageMapper,
            getPublicChildNodeFromIdUseCase = getPublicChildNodeFromIdUseCase,
            getPublicNodeFromSerializedDataUseCase = getPublicNodeFromSerializedDataUseCase,
            deleteNodesUseCase = deleteNodesUseCase,
            updateNodeSensitiveUseCase = updateNodeSensitiveUseCase,
            imagePreviewVideoLauncher = imagePreviewVideoLauncher,
            monitorAccountDetailUseCase = monitorAccountDetailUseCase,
            isHiddenNodesOnboardedUseCase = isHiddenNodesOnboardedUseCase,
            monitorShowHiddenItemsUseCase = monitorShowHiddenItemsUseCase,
            clearImageResultUseCase = clearImageResultUseCase,
            defaultDispatcher = UnconfinedTestDispatcher(),
            getBusinessStatusUseCase = getBusinessStatusUseCase,
            monitorConnectivityUseCase = monitorConnectivityUseCase,
            getNodeNameCollisionRenameNameUseCase = getNodeNameCollisionRenameNameUseCase,
            getNodeAccessPermission = getNodeAccessPermission,
            isNodeInBackupsUseCase = isNodeInBackupsUseCase,
            getNodeByHandle = getNodeByHandle,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            monitorSlideshowVideosSettingUseCase = monitorSlideshowVideosSettingUseCase,
            isEditableImageUseCase = isEditableImageUseCase,
            isEditableVideoUseCase = isEditableVideoUseCase,
            largeBundleHolder = largeBundleHolder,
            isUserLoggedInUseCase = isUserLoggedInUseCase,
            monitorVideoEditorTooltipShownUseCase = monitorVideoEditorTooltipShownUseCase,
            setVideoEditorTooltipShownUseCase = setVideoEditorTooltipShownUseCase,
            monitorHiddenNodesEnabledUseCase = monitorHiddenNodesEnabledUseCase,
            timelineImagePreviewManager = timelineImagePreviewManager,
            systemAlbums = systemAlbums,
            context = mock(),
        )
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test that the online status is updated correctly`(isOnline: Boolean) = runTest {
        whenever(monitorConnectivityUseCase()) doReturn flowOf(isOnline)

        initViewModel()

        underTest.state.test {
            assertThat(expectMostRecentItem().isOnline).isEqualTo(isOnline)
        }
    }

    @Test
    fun `test that showVideoEditorTooltip is true when the tooltip has not been shown`() = runTest {
        whenever(monitorVideoEditorTooltipShownUseCase()).thenReturn(flowOf(false))

        initViewModel()

        underTest.state.test {
            assertThat(expectMostRecentItem().showVideoEditorTooltip).isTrue()
        }
    }

    @Test
    fun `test that showVideoEditorTooltip is false when the tooltip has been shown`() = runTest {
        whenever(monitorVideoEditorTooltipShownUseCase()).thenReturn(flowOf(true))

        initViewModel()

        underTest.state.test {
            assertThat(expectMostRecentItem().showVideoEditorTooltip).isFalse()
        }
    }

    @Test
    fun `test that onVideoEditorTooltipDismissed marks the tooltip as shown`() = runTest {
        underTest.onVideoEditorTooltipDismissed()

        verify(setVideoEditorTooltipShownUseCase).invoke()
    }

    @Test
    fun `test that filterNonSensitiveNodes return nodes when showHiddenItems is null and isPaid`() =
        runTest {
            val imageNodes = listOf(
                createNonSensitiveNode(),
                createSensitiveNode(),
            )
            val expectedNodes = underTest.filterNonSensitiveNodes(
                imageNodes = imageNodes,
                showHiddenItems = null,
                isPaid = true,
                isBusinessAccountExpired = false,
            )
            assertThat(expectedNodes).isEqualTo(imageNodes)
        }

    @Test
    fun `test that filterNonSensitiveNodes return nodes when from Rubbish Bin regardless of params`() =
        runTest {
            whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
                .thenReturn(ImagePreviewFetcherSource.RUBBISH_BIN)
            initViewModel()
            val imageNodes = listOf(
                createNonSensitiveNode(),
                createSensitiveNode(),
            )

            val expectedNodes = underTest.filterNonSensitiveNodes(
                imageNodes = imageNodes,
                showHiddenItems = false,
                isPaid = true,
                isBusinessAccountExpired = false,
            )
            assertThat(expectedNodes).isEqualTo(imageNodes)
        }

    @Test
    fun `test that filterNonSensitiveNodes return nodes when menu source is Rubbish Bin regardless of params`() =
        runTest {
            whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
                .thenReturn(ImagePreviewFetcherSource.DEFAULT)
            whenever(savedStateHandle.get<ImagePreviewMenuSource>(IMAGE_PREVIEW_MENU_OPTIONS))
                .thenReturn(ImagePreviewMenuSource.RUBBISH_BIN)
            initViewModel()
            val imageNodes = listOf(
                createNonSensitiveNode(),
                createSensitiveNode(),
            )

            val expectedNodes = underTest.filterNonSensitiveNodes(
                imageNodes = imageNodes,
                showHiddenItems = false,
                isPaid = true,
                isBusinessAccountExpired = false,
            )
            assertThat(expectedNodes).isEqualTo(imageNodes)
        }

    @Test
    fun `test that filterNonSensitiveNodes return nodes when showHiddenItems is true and isPaid`() =
        runTest {
            val imageNodes = listOf(
                createNonSensitiveNode(),
                createSensitiveNode(),
            )
            val expectedNodes = underTest.filterNonSensitiveNodes(
                imageNodes = imageNodes,
                showHiddenItems = true,
                isPaid = true,
                isBusinessAccountExpired = false,
            )
            assertThat(expectedNodes).isEqualTo(imageNodes)
        }

    @Test
    fun `test that filterNonSensitiveNodes return nodes when showHiddenItems is true and isNotPaid`() =
        runTest {
            val imageNodes = listOf(
                createNonSensitiveNode(),
                createSensitiveNode(),
            )
            val expectedNodes = underTest.filterNonSensitiveNodes(
                imageNodes = imageNodes,
                showHiddenItems = true,
                isPaid = false,
                isBusinessAccountExpired = false,
            )
            assertThat(expectedNodes).isEqualTo(imageNodes)
        }

    @Test
    fun `test that filterNonSensitiveNodes return nodes when showHiddenItems is true and isPaid is null`() =
        runTest {
            val imageNodes = listOf(
                createNonSensitiveNode(),
                createSensitiveNode(),
            )
            val expectedNodes = underTest.filterNonSensitiveNodes(
                imageNodes = imageNodes,
                showHiddenItems = true,
                isPaid = null,
                isBusinessAccountExpired = false,
            )
            assertThat(expectedNodes).isEqualTo(imageNodes)
        }

    @Test
    fun `test that filterNonSensitiveNodes return non-sensitive nodes when showHiddenItems is false and isPaid`() =
        runTest {
            val nonSensitiveNode = createNonSensitiveNode()
            val imageNodes = listOf(
                nonSensitiveNode,
                createSensitiveNode(),
            )
            val expectedNodes = underTest.filterNonSensitiveNodes(
                imageNodes = imageNodes,
                showHiddenItems = false,
                isPaid = true,
                isBusinessAccountExpired = false,
            )
            assertThat(expectedNodes.size).isEqualTo(1)
            assertThat(expectedNodes).isEqualTo(listOf(nonSensitiveNode))
        }


    @Test
    internal fun `test that resultMessage is set when node is copied`() =
        runTest {
            val selectedNode = 73248538798194
            val newParentNode = 158401030174851
            val successMessage = "Copy success"
            val context = mock<Context> {
                on { getString(R.string.context_correctly_copied) } doReturn successMessage
            }
            whenever(
                checkNodesNameCollisionWithActionUseCase(
                    nodes = mapOf(selectedNode to newParentNode),
                    type = NodeNameCollisionType.COPY,
                )
            ) doReturn NodeNameCollisionWithActionResult(
                collisionResult = mock(),
                moveRequestResult = MoveRequestResult.Copy(
                    count = 1,
                    errorCount = 0
                )
            )

            underTest.copyNode(
                context = context,
                copyHandle = selectedNode,
                toHandle = newParentNode,
            )
            advanceUntilIdle()

            underTest.state.test {
                val state = expectMostRecentItem()
                assertThat(state.resultMessage).isEqualTo(successMessage)
            }
        }

    @Test
    internal fun `test that resultMessage is set when node copy is failed`() =
        runTest {
            val selectedNode = 73248538798194
            val newParentNode = 158401030174851
            val successMessage = "Copy success"
            val context = mock<Context> {
                on { getString(R.string.context_no_copied) } doReturn successMessage
            }
            whenever(
                checkNodesNameCollisionWithActionUseCase(
                    nodes = mapOf(selectedNode to newParentNode),
                    type = NodeNameCollisionType.COPY,
                )
            ) doReturn NodeNameCollisionWithActionResult(
                collisionResult = mock(),
                moveRequestResult = MoveRequestResult.Copy(
                    count = 1,
                    errorCount = 1
                )
            )

            underTest.copyNode(
                context = context,
                copyHandle = selectedNode,
                toHandle = newParentNode,
            )
            advanceUntilIdle()

            underTest.state.test {
                val state = expectMostRecentItem()
                assertThat(state.resultMessage).isEqualTo(successMessage)
            }
        }

    @Test
    internal fun `test that copyMoveException is set when copy is failed`() =
        runTest {
            val selectedNode = 73248538798194
            val newParentNode = 158401030174851
            val runtimeException = RuntimeException("Copy node failed")
            whenever(
                checkNodesNameCollisionWithActionUseCase(
                    nodes = mapOf(selectedNode to newParentNode),
                    type = NodeNameCollisionType.COPY,
                )
            ).thenThrow(runtimeException)
            underTest.copyNode(
                context = mock(),
                copyHandle = selectedNode,
                toHandle = newParentNode,
            )
            advanceUntilIdle()
            underTest.state.test {
                val state = expectMostRecentItem()
                assertThat(state.copyMoveException).isEqualTo(runtimeException)
            }
        }

    @Test
    internal fun `test that resultMessage is set when node is moved`() =
        runTest {
            val selectedNode = 73248538798194
            val newParentNode = 158401030174851
            val successMessage = "Move success"
            val context = mock<Context> {
                on { getString(sharedResR.string.node_moved_success_message) } doReturn successMessage
            }
            whenever(
                checkNodesNameCollisionWithActionUseCase(
                    nodes = mapOf(selectedNode to newParentNode),
                    type = NodeNameCollisionType.MOVE,
                )
            ) doReturn NodeNameCollisionWithActionResult(
                collisionResult = mock(),
                moveRequestResult = MoveRequestResult.GeneralMovement(
                    count = 1,
                    errorCount = 0
                )
            )

            underTest.moveNode(
                context = context,
                moveHandle = selectedNode,
                toHandle = newParentNode,
            )
            advanceUntilIdle()

            underTest.state.test {
                val state = expectMostRecentItem()
                assertThat(state.resultMessage).isEqualTo(successMessage)
            }
        }

    @Test
    internal fun `test that resultMessage is set when node move is failed`() =
        runTest {
            val selectedNode = 73248538798194
            val newParentNode = 158401030174851
            val successMessage = "Move failed"
            val context = mock<Context> {
                on { getString(R.string.context_no_moved) } doReturn successMessage
            }
            whenever(
                checkNodesNameCollisionWithActionUseCase(
                    nodes = mapOf(selectedNode to newParentNode),
                    type = NodeNameCollisionType.MOVE,
                )
            ) doReturn NodeNameCollisionWithActionResult(
                collisionResult = mock(),
                moveRequestResult = MoveRequestResult.GeneralMovement(
                    count = 1,
                    errorCount = 1
                )
            )

            underTest.moveNode(
                context = context,
                moveHandle = selectedNode,
                toHandle = newParentNode,
            )
            advanceUntilIdle()

            underTest.state.test {
                val state = expectMostRecentItem()
                assertThat(state.resultMessage).isEqualTo(successMessage)
            }
        }

    @Test
    internal fun `test that copyMoveException is set when move is failed`() =
        runTest {
            val selectedNode = 73248538798194
            val newParentNode = 158401030174851
            val runtimeException = RuntimeException("Move node failed")
            whenever(
                checkNodesNameCollisionWithActionUseCase(
                    nodes = mapOf(selectedNode to newParentNode),
                    type = NodeNameCollisionType.MOVE,
                )
            ).thenThrow(runtimeException)
            underTest.moveNode(
                context = mock(),
                moveHandle = selectedNode,
                toHandle = newParentNode,
            )
            advanceUntilIdle()
            underTest.state.test {
                val state = expectMostRecentItem()
                assertThat(state.copyMoveException).isEqualTo(runtimeException)
            }
        }

    @Test
    internal fun `test that resultMessage is set when chat node is imported`() =
        runTest {
            val newParentNode = 158401030174851
            val chatId = 1000L
            val messageId = 2000L
            val successMessage = "Import success"
            val context = mock<Context> {
                on { getString(R.string.context_correctly_copied) } doReturn successMessage
            }
            whenever(
                checkChatNodesNameCollisionAndCopyUseCase(
                    chatId = chatId,
                    messageIds = listOf(messageId),
                    newNodeParent = NodeId(newParentNode),
                )
            ) doReturn NodeNameCollisionWithActionResult(
                collisionResult = mock(),
                moveRequestResult = MoveRequestResult.GeneralMovement(
                    count = 1,
                    errorCount = 0
                )
            )
            underTest.importChatNode(
                context = context,
                chatId = chatId,
                messageId = messageId,
                newParentHandle = newParentNode,
            )
            advanceUntilIdle()
            underTest.state.test {
                val state = expectMostRecentItem()
                assertThat(state.resultMessage).isEqualTo(successMessage)
            }
        }

    @Test
    internal fun `test that resultMessage is set when chat node import is failed`() =
        runTest {
            val newParentNode = 158401030174851
            val chatId = 1000L
            val messageId = 2000L
            val successMessage = "Import failed"
            val context = mock<Context> {
                on { getString(R.string.context_no_copied) } doReturn successMessage
            }
            whenever(
                checkChatNodesNameCollisionAndCopyUseCase(
                    chatId = chatId,
                    messageIds = listOf(messageId),
                    newNodeParent = NodeId(newParentNode),
                )
            ) doReturn NodeNameCollisionWithActionResult(
                collisionResult = mock(),
                moveRequestResult = MoveRequestResult.GeneralMovement(
                    count = 1,
                    errorCount = 1
                )
            )
            underTest.importChatNode(
                context = context,
                chatId = chatId,
                messageId = messageId,
                newParentHandle = newParentNode,
            )
            advanceUntilIdle()
            underTest.state.test {
                val state = expectMostRecentItem()
                assertThat(state.resultMessage).isEqualTo(successMessage)
            }
        }

    @Test
    internal fun `test that copyMoveException is set when import failed`() =
        runTest {
            val newParentNode = NodeId(158401030174851)
            val chatId = 1000L
            val messageId = 2000L

            val runtimeException = RuntimeException("Import node failed")
            whenever(
                checkChatNodesNameCollisionAndCopyUseCase(
                    chatId = chatId,
                    messageIds = listOf(messageId),
                    newNodeParent = newParentNode,
                )
            ).thenThrow(runtimeException)

            underTest.importChatNode(
                context = mock(),
                chatId = chatId,
                messageId = messageId,
                newParentHandle = newParentNode.longValue,
            )
            advanceUntilIdle()

            underTest.state.test {
                val state = expectMostRecentItem()
                assertThat(state.copyMoveException).isEqualTo(runtimeException)
            }
        }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "image/jpeg",
            "image/jpg",
            "image/png",
            "image/bmp",
            "image/x-ms-bmp",
            "image/heif"
        ]
    )
    internal fun `test that isPhotoEditorMenuVisible returns true when mime type is supported`(
        mimeType: String,
    ) =
        runTest {
            val imageNode = mock<ImageNode> {
                on { type } doReturn StaticImageFileTypeInfo(
                    mimeType,
                    mimeType.substringAfterLast("/")
                )
                on { id } doReturn NodeId(123L)
            }
            whenever(getNodeAccessPermission(NodeId(123L))).thenReturn(AccessPermission.OWNER)
            whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
                .thenReturn(ImagePreviewFetcherSource.TIMELINE)
            whenever(monitorConnectivityUseCase()) doReturn flowOf(true)
            initViewModel()

            val result = underTest.isPhotoEditorMenuVisible(imageNode)

            assertThat(result).isTrue()
        }

    @Test
    internal fun `test that isPhotoEditorMenuVisible returns false when device is offline`() =
        runTest {
            val imageNode = mock<ImageNode> {
                on { type } doReturn StaticImageFileTypeInfo("image/jpeg", "jpg")
                on { id } doReturn NodeId(123L)
            }
            whenever(getNodeAccessPermission(NodeId(123L))).thenReturn(AccessPermission.OWNER)
            whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
                .thenReturn(ImagePreviewFetcherSource.TIMELINE)
            whenever(monitorConnectivityUseCase()) doReturn flowOf(false)
            initViewModel()

            val result = underTest.isPhotoEditorMenuVisible(imageNode)

            assertThat(result).isFalse()
        }

    @Test
    internal fun `test that isPhotoEditorMenuVisible returns false when user has no write permission`() =
        runTest {
            val imageNode = mock<ImageNode> {
                on { type } doReturn StaticImageFileTypeInfo("image/jpeg", "jpg")
                on { id } doReturn NodeId(123L)
            }
            whenever(getNodeAccessPermission(NodeId(123L))).thenReturn(AccessPermission.READ)
            whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
                .thenReturn(ImagePreviewFetcherSource.TIMELINE)

            val result = underTest.isPhotoEditorMenuVisible(imageNode)

            assertThat(result).isFalse()
        }

    @Test
    internal fun `test that isPhotoEditorMenuVisible returns false when node is in backups`() =
        runTest {
            val imageNode = mock<ImageNode> {
                on { type } doReturn StaticImageFileTypeInfo("image/jpeg", "jpg")
                on { id } doReturn NodeId(123L)
            }
            whenever(getNodeAccessPermission(NodeId(123L))).thenReturn(AccessPermission.OWNER)
            whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
                .thenReturn(ImagePreviewFetcherSource.CLOUD_DRIVE)
            whenever(isNodeInBackupsUseCase(123L)).thenReturn(true)

            val result = underTest.isPhotoEditorMenuVisible(imageNode)

            assertThat(result).isFalse()
        }

    @Test
    internal fun `test that isPhotoEditorMenuVisible returns false when access permission throws exception`() =
        runTest {
            val imageNode = mock<ImageNode> {
                on { type } doReturn StaticImageFileTypeInfo("image/jpeg", "jpg")
                on { id } doReturn NodeId(123L)
            }
            whenever(getNodeAccessPermission(NodeId(123L))).thenThrow(RuntimeException("Permission error"))
            whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
                .thenReturn(ImagePreviewFetcherSource.TIMELINE)

            val result = underTest.isPhotoEditorMenuVisible(imageNode)

            assertThat(result).isFalse()
        }

    @Test
    internal fun `test that isPhotoEditorMenuVisible returns false when source is not valid`() =
        runTest {
            val imageNode = mock<ImageNode> {
                on { type } doReturn StaticImageFileTypeInfo("image/jpeg", "jpg")
                on { id } doReturn NodeId(123L)
            }
            whenever(getNodeAccessPermission(NodeId(123L))).thenReturn(AccessPermission.OWNER)
            whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
                .thenReturn(ImagePreviewFetcherSource.OFFLINE)

            val result = underTest.isPhotoEditorMenuVisible(imageNode)

            assertThat(result).isFalse()
        }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "image/webp",
            "image/gif",
            "image/raw",
            "image/svg+xml",
            "image/tiff",
            "image/tga"
        ]
    )
    internal fun `test that isPhotoEditorMenuVisible returns false when mime type is not supported`(
        mimeType: String,
    ) =
        runTest {
            val imageNode = mock<ImageNode> {
                on { type } doReturn StaticImageFileTypeInfo(
                    mimeType,
                    mimeType.substringAfterLast("/")
                )
                on { id } doReturn NodeId(123L)
            }
            whenever(getNodeAccessPermission(NodeId(123L))).thenReturn(AccessPermission.OWNER)
            whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
                .thenReturn(ImagePreviewFetcherSource.TIMELINE)

            val result = underTest.isPhotoEditorMenuVisible(imageNode)

            assertThat(result).isFalse()
        }

    @Test
    internal fun `test that isPhotoEditorMenuVisible returns true when node type is a supported video`() =
        runTest {
            val imageNode = mock<ImageNode> {
                on { type } doReturn VideoFileTypeInfo("video/mp4", "mp4", Duration.parse("10s"))
                on { id } doReturn NodeId(123L)
            }
            whenever(getNodeAccessPermission(NodeId(123L))).thenReturn(AccessPermission.OWNER)
            whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
                .thenReturn(ImagePreviewFetcherSource.TIMELINE)
            whenever(monitorConnectivityUseCase()) doReturn flowOf(true)
            initViewModel()

            val result = underTest.isPhotoEditorMenuVisible(imageNode)

            assertThat(result).isTrue()
        }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "video/ogg",
            "video/x-ms-wmv",
            "video/divx",
            "video/x-f4v",
        ]
    )
    internal fun `test that isPhotoEditorMenuVisible returns false when video mime type is not supported`(
        mimeType: String,
    ) = runTest {
        val imageNode = mock<ImageNode> {
            on { type } doReturn VideoFileTypeInfo(
                mimeType,
                mimeType.substringAfterLast("/"),
                Duration.parse("10s")
            )
            on { id } doReturn NodeId(123L)
        }
        whenever(getNodeAccessPermission(NodeId(123L))).thenReturn(AccessPermission.OWNER)
        whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
            .thenReturn(ImagePreviewFetcherSource.TIMELINE)

        val result = underTest.isPhotoEditorMenuVisible(imageNode)

        assertThat(result).isFalse()
    }

    @Test
    internal fun `test that CopyOfflineNode transfer event is triggered when executeTransfer is invoked in offline mode`() =
        runTest {
            val imageNode = mock<ImageNode> {
                on { id } doReturn NodeId(123L)
                on { isAvailableOffline } doReturn true
            }
            val offlineImageNodeFetcher = mock<OfflineImageNodeFetcher>()
            whenever(monitorConnectivityUseCase()) doReturn flowOf(false)
            whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
                .thenReturn(ImagePreviewFetcherSource.OFFLINE)
            whenever(savedStateHandle.get<Long>(PARAMS_CURRENT_IMAGE_NODE_ID_VALUE))
                .thenReturn(123L)
            imageNodeFetchers[ImagePreviewFetcherSource.OFFLINE] = offlineImageNodeFetcher
            whenever(offlineImageNodeFetcher.monitorImageNodes(any())) doReturn flowOf(
                listOf(imageNode)
            )
            initViewModel()
            underTest.setCurrentImageNode(imageNode)
            advanceUntilIdle()

            underTest.state.test {
                underTest.executeTransfer(false)
                val state = expectMostRecentItem()
                assertThat(state.transferEvent.triggeredContent()).isInstanceOf(TransferTriggerEvent.CopyOfflineNode::class.java)
            }
        }

    @Test
    internal fun `test that monitorImageResult loads offline node from its full size path via getImageFromFileUseCase`() =
        runTest {
            val fullSizePath =
                "/storage/emulated/0/MEGA offline/Health/Мое лечение/СНИЛС.jpg"
            val imageNode = mock<ImageNode> {
                on { serializedData } doReturn OfflineFileInformationToImageNodeMapper.OFFLINE_SERIALIZED_DATA_FLAG
                on { this.fullSizePath } doReturn fullSizePath
            }
            val expected = ImageResult(
                fullSizeUri = "file://$fullSizePath",
                isFullyLoaded = true,
            )
            whenever(getImageFromFileUseCase(File(fullSizePath))).thenReturn(expected)

            val result = underTest.monitorImageResult(imageNode).toList()

            assertThat(result).containsExactly(expected)
            verify(getImageFromFileUseCase).invoke(File(fullSizePath))
            verifyNoInteractions(monitorImageResultUseCase)
        }

    @Test
    internal fun `test that monitorImageResult does not build an invalid uri for an offline node without a full size path`() =
        runTest {
            val imageNode = mock<ImageNode> {
                on { serializedData } doReturn OfflineFileInformationToImageNodeMapper.OFFLINE_SERIALIZED_DATA_FLAG
                on { this.fullSizePath } doReturn null
            }

            val result = underTest.monitorImageResult(imageNode).toList()

            assertThat(result).isEmpty()
            verifyNoInteractions(
                getImageFromFileUseCase,
                monitorImageResultUseCase,
            )
        }

    @ParameterizedTest(name = "node name {0} gives output file {1}")
    @MethodSource("photoEditorOutputFileNameCases")
    fun `test that launchPhotoEditor writes the editor output to one plain file name`(
        nodeName: String,
        expectedFileName: String,
    ) = runTest {
        val imageNode = mock<ImageNode> {
            on { serializedData } doReturn "someSerializedData"
            on { id } doReturn NodeId(123L)
            on { name } doReturn nodeName
        }
        val imageUri = "file:///cache/full.jpg"
        whenever(monitorImageResultUseCase(any(), any())).thenReturn(
            flowOf(ImageResult(fullSizeUri = imageUri, isFullyLoaded = true))
        )
        initViewModel()

        underTest.launchPhotoEditor(imageNode)

        underTest.state.test {
            assertThat(expectMostRecentItem().openPhotoEditorEvent.triggeredContent())
                .isEqualTo(PhotoEditorRequest(imageUri = imageUri, outputFileName = expectedFileName))
        }
    }

    private fun photoEditorOutputFileNameCases() = Stream.of(
        Arguments.of("photo.jpg", "photo.jpg"),
        Arguments.of("../../shared_prefs/prefs.xml", "prefs.xml"),
        Arguments.of("dir/photo.jpg", "photo.jpg"),
        Arguments.of("..", "123.jpg"),
    )

    @Test
    internal fun `test that monitorImageResult loads a cloud node through monitorImageResultUseCase`() =
        runTest {
            val imageNode = mock<ImageNode> {
                on { serializedData } doReturn "someSerializedData"
            }
            val expected = ImageResult(isFullyLoaded = true)
            whenever(monitorImageResultUseCase(any(), any())).thenReturn(flowOf(expected))

            val result = underTest.monitorImageResult(imageNode).toList()

            assertThat(result).containsExactly(expected)
            verify(monitorImageResultUseCase).invoke(eq(imageNode), any())
            verifyNoInteractions(getImageFromFileUseCase)
        }

    @Test
    internal fun `test that resolveMegaNode falls back to getNodeByHandle when serializedData is null`() =
        runTest {
            val expected = mock<MegaNode>()
            val imageNode = mock<ImageNode> {
                on { id } doReturn NodeId(123L)
                on { serializedData } doReturn null
            }
            wheneverBlocking { getNodeByHandle(123L) } doReturn expected

            val result = underTest.resolveMegaNode(imageNode)

            assertThat(result).isSameInstanceAs(expected)
        }

    @Test
    internal fun `test that resolveMegaNode returns null when serializedData is null and getNodeByHandle returns null`() =
        runTest {
            val imageNode = mock<ImageNode> {
                on { id } doReturn NodeId(123L)
                on { serializedData } doReturn null
            }
            wheneverBlocking { getNodeByHandle(123L) } doReturn null

            val result = underTest.resolveMegaNode(imageNode)

            assertThat(result).isNull()
        }

    @Test
    internal fun `test that uploadCurrentEditedImage triggers upload event when current image node exists`() =
        runTest {
            val imageNode = mock<ImageNode> {
                on { id } doReturn NodeId(123L)
                on { name } doReturn "test_image.jpg"
                on { size } doReturn 1024L
                on { modificationTime } doReturn 1234567890L
                on { parentId } doReturn NodeId(456L)
            }
            val uri = mock<Uri> {
                on { path } doReturn "/storage/emulated/0/edited_image.jpg"
            }
            val renameName = "test_image (1).jpg"

            whenever(getNodeNameCollisionRenameNameUseCase(any())).thenReturn(renameName)

            // Set current image node in state
            underTest.setCurrentImageNode(imageNode)

            underTest.uploadCurrentEditedImage(uri)
            advanceUntilIdle()

            underTest.state.test {
                val state = expectMostRecentItem()
                val downloadEvent = state.transferEvent.triggeredContent()
                assertThat(downloadEvent).isInstanceOf(TransferTriggerEvent.StartUpload.Files::class.java)

                val uploadEvent = downloadEvent as TransferTriggerEvent.StartUpload.Files
                assertThat(uploadEvent.pathsAndNames).containsEntry(
                    "/storage/emulated/0/edited_image.jpg",
                    renameName
                )
                assertThat(uploadEvent.destinationId).isEqualTo(NodeId(456L))
            }
        }

    @Test
    internal fun `test that uploadCurrentEditedImage does nothing when uri path is null`() =
        runTest {
            val imageNode = mock<ImageNode> {
                on { id } doReturn NodeId(123L)
                on { name } doReturn "test_image.jpg"
                on { size } doReturn 1024L
                on { modificationTime } doReturn 1234567890L
                on { parentId } doReturn NodeId(456L)
            }
            val uri = mock<Uri> {
                on { path } doReturn null
            }

            // Set current image node in state
            underTest.setCurrentImageNode(imageNode)

            underTest.uploadCurrentEditedImage(uri)
            advanceUntilIdle()

            underTest.state.test {
                val state = expectMostRecentItem()
                assertThat(state.transferEvent).isInstanceOf(StateEventWithContentConsumed::class.java)
            }
        }

    @Test
    internal fun `test that uploadCurrentEditedImage handles exception gracefully`() =
        runTest {
            val imageNode = mock<ImageNode> {
                on { id } doReturn NodeId(123L)
                on { name } doReturn "test_image.jpg"
                on { size } doReturn 1024L
                on { modificationTime } doReturn 1234567890L
                on { parentId } doReturn NodeId(456L)
            }
            val uri = mock<Uri> {
                on { path } doReturn "/storage/emulated/0/edited_image.jpg"
            }

            whenever(getNodeNameCollisionRenameNameUseCase(any())).thenThrow(RuntimeException("Test exception"))

            // Set current image node in state
            underTest.setCurrentImageNode(imageNode)

            underTest.uploadCurrentEditedImage(uri)
            advanceUntilIdle()

            underTest.state.test {
                val state = expectMostRecentItem()
                assertThat(state.transferEvent).isInstanceOf(StateEventWithContentConsumed::class.java)
            }
        }

    @Test
    internal fun `test that uploadCurrentEditedImage creates correct FileNameCollision`() =
        runTest {
            val imageNode = mock<ImageNode> {
                on { id } doReturn NodeId(123L)
                on { name } doReturn "test_image.jpg"
                on { size } doReturn 1024L
                on { modificationTime } doReturn 1234567890L
                on { parentId } doReturn NodeId(456L)
            }
            val uri = mock<Uri> {
                on { path } doReturn "/storage/emulated/0/edited_image.jpg"
            }
            val renameName = "test_image (1).jpg"

            whenever(getNodeNameCollisionRenameNameUseCase(any())).thenReturn(renameName)

            // Set current image node in state
            underTest.setCurrentImageNode(imageNode)

            underTest.uploadCurrentEditedImage(uri)
            advanceUntilIdle()

            // Verify that getNodeNameCollisionRenameNameUseCase was called with correct FileNameCollision
            verify(getNodeNameCollisionRenameNameUseCase).invoke(
                argThat { fileCollision ->
                    fileCollision.collisionHandle == 123L &&
                            fileCollision.name == "test_image.jpg" &&
                            fileCollision.size == 1024L &&
                            fileCollision.lastModified == 1234567890L &&
                            fileCollision.parentHandle == 456L
                }
            )
        }

    @Test
    fun `test that duplicate image nodes are deduplicated in state`() = runTest {
        val duplicateId = NodeId(123L)
        val imageNode1 = mock<ImageNode> {
            on { id } doReturn duplicateId
            on { isMarkedSensitive } doReturn false
            on { isSensitiveInherited } doReturn false
        }
        val imageNode2 = mock<ImageNode> {
            on { id } doReturn duplicateId
            on { isMarkedSensitive } doReturn false
            on { isSensitiveInherited } doReturn false
        }
        val fetcher = mock<ImageNodeFetcher>()
        whenever(fetcher.monitorImageNodes(any())) doReturn flowOf(
            listOf(imageNode1, imageNode2)
        )
        whenever(monitorConnectivityUseCase()) doReturn flowOf(true)
        wheneverBlocking { isHiddenNodesOnboardedUseCase() } doReturn false
        whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
            .thenReturn(ImagePreviewFetcherSource.DEFAULT)
        whenever(savedStateHandle.get<Long>(PARAMS_CURRENT_IMAGE_NODE_ID_VALUE))
            .thenReturn(123L)
        imageNodeFetchers[ImagePreviewFetcherSource.DEFAULT] = fetcher
        initViewModel()
        advanceUntilIdle()

        underTest.state.test {
            val state = expectMostRecentItem()
            assertThat(state.imageNodes).hasSize(1)
        }
    }

    @Test
    fun `test that isFromLink is true when fetcher source is FILE_LINK`() = runTest {
        whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
            .thenReturn(ImagePreviewFetcherSource.FILE_LINK)
        initViewModel()
        underTest.state.test {
            assertThat(expectMostRecentItem().isFromLink).isTrue()
        }
    }

    @Test
    fun `test that isFromLink is true when fetcher source is FOLDER_LINK`() = runTest {
        whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
            .thenReturn(ImagePreviewFetcherSource.FOLDER_LINK)
        initViewModel()
        underTest.state.test {
            assertThat(expectMostRecentItem().isFromLink).isTrue()
        }
    }

    @Test
    fun `test that isFromLink is true when fetcher source is FOLDER_LINK_MEDIA_DISCOVERY`() =
        runTest {
            whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
                .thenReturn(ImagePreviewFetcherSource.FOLDER_LINK_MEDIA_DISCOVERY)
            initViewModel()
            underTest.state.test {
                assertThat(expectMostRecentItem().isFromLink).isTrue()
            }
        }

    @Test
    fun `test that isFromLink is true when fetcher source is ALBUM_SHARING`() = runTest {
        whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
            .thenReturn(ImagePreviewFetcherSource.ALBUM_SHARING)
        initViewModel()
        underTest.state.test {
            assertThat(expectMostRecentItem().isFromLink).isTrue()
        }
    }

    @Test
    fun `test that isFromLink is true when fetcher source is PUBLIC_FILE`() = runTest {
        whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
            .thenReturn(ImagePreviewFetcherSource.PUBLIC_FILE)
        initViewModel()
        underTest.state.test {
            assertThat(expectMostRecentItem().isFromLink).isTrue()
        }
    }

    @Test
    fun `test that isFromLink is false when fetcher source is not a link source`() = runTest {
        whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
            .thenReturn(ImagePreviewFetcherSource.TIMELINE)
        initViewModel()
        underTest.state.test {
            assertThat(expectMostRecentItem().isFromLink).isFalse()
        }
    }

    @Test
    fun `test that isLoggedIn is set to true when isUserLoggedInUseCase returns true`() = runTest {
        whenever(isUserLoggedInUseCase()).thenReturn(true)
        initViewModel()
        underTest.state.test {
            assertThat(expectMostRecentItem().isLoggedIn).isTrue()
        }
    }

    @Test
    fun `test that isLoggedIn is set to false when isUserLoggedInUseCase returns false`() =
        runTest {
            whenever(isUserLoggedInUseCase()).thenReturn(false)
            initViewModel()
            underTest.state.test {
                assertThat(expectMostRecentItem().isLoggedIn).isFalse()
            }
        }

    @Test
    fun `test that isLoggedIn remains false when isUserLoggedInUseCase throws an exception`() =
        runTest {
            whenever(isUserLoggedInUseCase()).thenThrow(RuntimeException("login check error"))
            initViewModel()
            underTest.state.test {
                assertThat(expectMostRecentItem().isLoggedIn).isFalse()
            }
        }

    @Test
    fun `test that playVideo falls back to a null ordered queue when the timeline video list exceeds the intent budget`() =
        runTest {
            whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
                .thenReturn(ImagePreviewFetcherSource.TIMELINE)
            whenever(timelineImagePreviewManager.getVideoHandlesInOrder())
                .thenReturn(List(10_001) { it.toLong() })
            initViewModel()
            val context = mock<Context>()
            val imageNode = mock<ImageNode>()

            underTest.playVideo(context, imageNode)
            advanceUntilIdle()

            verify(imagePreviewVideoLauncher).launchVideoScreen(
                context = any(),
                imageNode = any(),
                source = any(),
                adapterType = any(),
                albumTitle = anyOrNull(),
                albumId = anyOrNull(),
                publicLinkUrl = anyOrNull(),
                orderedVideoHandles = isNull(),
                mediaQueueTitle = isNull(),
            )
        }

    @Test
    fun `test that playVideo passes publicLinkUrl from savedStateHandle to imagePreviewVideoLauncher`() =
        runTest {
            val expectedUrl = "https://mega.nz/album/test#key"
            whenever(savedStateHandle.get<String>(IMAGE_PREVIEW_PUBLIC_LINK_URL))
                .thenReturn(expectedUrl)
            val context = mock<Context>()
            val imageNode = mock<ImageNode>()
            underTest.playVideo(context, imageNode)
            advanceUntilIdle()
            verify(imagePreviewVideoLauncher).launchVideoScreen(
                context = any(),
                imageNode = any(),
                source = any(),
                adapterType = any(),
                albumTitle = anyOrNull(),
                albumId = anyOrNull(),
                publicLinkUrl = eq(expectedUrl),
                orderedVideoHandles = anyOrNull(),
                mediaQueueTitle = anyOrNull(),
            )
        }

    private fun createNonSensitiveNode(): ImageNode {
        return mock<ImageNode> {
            on { this.isMarkedSensitive } doReturn false
            on { this.isSensitiveInherited } doReturn false
        }
    }

    private fun createSensitiveNode(
        isMarkedSensitive: Boolean = true,
        isSensitiveInherited: Boolean = true,
    ): ImageNode {
        return mock<ImageNode> {
            on { this.isMarkedSensitive } doReturn isMarkedSensitive
            on { this.isSensitiveInherited } doReturn isSensitiveInherited
        }
    }

    @Test
    fun `test that timeline pagination resolves the anchor and exposes the total count`() =
        runTest {
            val anchorNode = mock<ImageNode>()
            whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
                .thenReturn(ImagePreviewFetcherSource.TIMELINE)
            whenever(savedStateHandle.get<Int>(PARAMS_CURRENT_IMAGE_NODE_INDEX)).thenReturn(3)
            whenever(savedStateHandle.get<Long>(PARAMS_CURRENT_IMAGE_NODE_ID_VALUE)).thenReturn(3L)
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))
            whenever(monitorConnectivityUseCase()).thenReturn(flowOf(true))
            whenever(
                timelineImagePreviewManager.initialize(
                    any(),
                    any(),
                    any(),
                    any(),
                    any()
                )
            ).thenReturn(10)
            whenever(timelineImagePreviewManager.indexOfImageNode(3, NodeId(3L))).thenReturn(3)
            whenever(timelineImagePreviewManager.getImageNodeAtIndex(3)).thenReturn(anchorNode)
            initViewModel()

            advanceUntilIdle()

            val state = underTest.state.value
            assertThat(state.isInitialized).isTrue()
            assertThat(state.totalImageCount).isEqualTo(10)
            assertThat(state.currentImageNodeIndex).isEqualTo(3)
            assertThat(state.currentImageNode).isEqualTo(anchorNode)
            assertThat(underTest.resolveImageNode(3)).isEqualTo(anchorNode)
        }

    @Test
    fun `test that timeline pagination derives the order from sortType when no sortOrder is supplied`() =
        runTest {
            stubTimelinePaginationSession(
                params = mapOf(TimelineImageNodeFetcher.TIMELINE_SORT_TYPE to "OLDEST"),
            )
            initViewModel()

            advanceUntilIdle()

            verify(timelineImagePreviewManager).initialize(
                eq(SortOrder.ORDER_MODIFICATION_ASC),
                any(),
                any(),
                any(),
                any(),
            )
        }

    @Test
    fun `test that timeline pagination prefers sortOrder over sortType when both are supplied`() =
        runTest {
            stubTimelinePaginationSession(
                params = mapOf(
                    TimelineImageNodeFetcher.TIMELINE_SORT_TYPE to "NEWEST",
                    TimelineImageNodeFetcher.TIMELINE_SORT_ORDER to "ORDER_MEDIATS_ASC",
                ),
            )
            initViewModel()

            advanceUntilIdle()

            verify(timelineImagePreviewManager).initialize(
                eq(SortOrder.ORDER_MEDIATS_ASC),
                any(),
                any(),
                any(),
                any(),
            )
        }

    @Test
    fun `test that a GIF album loads the album ordering instead of the full image node list`() =
        runTest {
            val gifAlbum = stubSystemAlbumSession<GifSystemAlbum>(AlbumType.Gif)
            whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(true))
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(true))
            whenever(timelineImagePreviewManager.initializeAlbum(any(), any())).thenReturn(5)
            initViewModel()

            advanceUntilIdle()

            verify(timelineImagePreviewManager).initializeAlbum(
                eq(gifAlbum.mediaTimelineFilter.copy(sensitivity = MediaTimelineFilter.Sensitivity.ShowAll)),
                eq(SortOrder.ORDER_MODIFICATION_DESC),
            )
            assertThat(underTest.state.value.totalImageCount).isEqualTo(5)
        }

    @Test
    fun `test that a system album hides sensitive photos for a paid account that hides them`() =
        runTest {
            val gifAlbum = stubSystemAlbumSession<GifSystemAlbum>(AlbumType.Gif)
            whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(true))
            whenever(timelineImagePreviewManager.initializeAlbum(any(), any())).thenReturn(5)
            initViewModel()

            advanceUntilIdle()

            verify(timelineImagePreviewManager).initializeAlbum(
                eq(gifAlbum.mediaTimelineFilter.copy(sensitivity = MediaTimelineFilter.Sensitivity.HideSensitive)),
                any(),
            )
        }

    @Test
    fun `test that favouriteNode removes the photo from the Favourites album when it was a favourite`() =
        runTest {
            stubSystemAlbumSession<FavouriteSystemAlbum>(AlbumType.Favourite)
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))
            whenever(timelineImagePreviewManager.initializeAlbum(any(), any())).thenReturn(5)
            val favouriteNode = mock<ImageNode> {
                on { id }.thenReturn(NodeId(7L))
                on { isFavourite }.thenReturn(true)
            }
            initViewModel()
            advanceUntilIdle()

            underTest.favouriteNode(favouriteNode)
            advanceUntilIdle()

            verify(removeFavouritesUseCase).invoke(listOf(NodeId(7L)))
            verify(timelineImagePreviewManager).removeImageNode(NodeId(7L))
        }

    @Test
    fun `test that a user album keeps the full image node list`() = runTest {
        val bundle = mock<Bundle> {
            on { getSerializable(AlbumContentImageNodeFetcher.ALBUM_TYPE) } doReturn AlbumType.Custom
        }
        whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
            .thenReturn(ImagePreviewFetcherSource.ALBUM_CONTENT)
        whenever(savedStateHandle.get<String>(FETCHER_PARAMS)).thenReturn("params")
        whenever(largeBundleHolder.get("params")).thenReturn(bundle)
        whenever(monitorConnectivityUseCase()).thenReturn(flowOf(true))
        initViewModel()

        advanceUntilIdle()

        verify(timelineImagePreviewManager, never()).initializeAlbum(any(), any())
    }

    /**
     * Puts the ViewModel on the paged system album path for [albumType].
     */
    private suspend inline fun <reified T : SystemAlbum> stubSystemAlbumSession(albumType: AlbumType): T {
        val filter = MediaTimelineFilter(
            granularity = MediaTimelineFilter.Granularity.Day,
            category = MediaTimelineFilter.Category.All,
            location = MediaTimelineFilter.Location.CloudDriveAndVault,
            sensitivity = MediaTimelineFilter.Sensitivity.ShowAll,
        )
        val systemAlbum = mock<T> { on { mediaTimelineFilter } doReturn filter }
        systemAlbums = setOf(systemAlbum)
        val bundle = mock<Bundle> {
            on { getSerializable(AlbumContentImageNodeFetcher.ALBUM_TYPE) } doReturn albumType
            on { getString(AlbumContentImageNodeFetcher.ALBUM_SORT_TYPE) } doReturn "NEWEST"
        }
        whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
            .thenReturn(ImagePreviewFetcherSource.ALBUM_CONTENT)
        whenever(savedStateHandle.get<String>(FETCHER_PARAMS)).thenReturn("params")
        whenever(largeBundleHolder.get("params")).thenReturn(bundle)
        whenever(monitorConnectivityUseCase()).thenReturn(flowOf(true))
        whenever(timelineImagePreviewManager.indexOfImageNode(0, NodeId(0L))).thenReturn(0)
        return systemAlbum
    }

    /**
     * Puts the ViewModel on the paginated timeline path with [params] readable as the fetcher bundle.
     */
    private suspend fun stubTimelinePaginationSession(params: Map<String, String>) {
        val bundle = mock<Bundle> {
            params.forEach { (key, value) -> on { getString(key) } doReturn value }
        }
        whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
            .thenReturn(ImagePreviewFetcherSource.TIMELINE)
        whenever(savedStateHandle.get<String>(FETCHER_PARAMS)).thenReturn("params")
        whenever(largeBundleHolder.get("params")).thenReturn(bundle)
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))
        whenever(monitorConnectivityUseCase()).thenReturn(flowOf(true))
        whenever(timelineImagePreviewManager.initialize(any(), any(), any(), any(), any()))
            .thenReturn(0)
    }

    @Test
    fun `test that timeline pagination corrects the anchor index when the tapped node moved`() =
        runTest {
            val tappedNode = mock<ImageNode>()
            whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
                .thenReturn(ImagePreviewFetcherSource.TIMELINE)
            whenever(savedStateHandle.get<Int>(PARAMS_CURRENT_IMAGE_NODE_INDEX)).thenReturn(3)
            whenever(savedStateHandle.get<Long>(PARAMS_CURRENT_IMAGE_NODE_ID_VALUE)).thenReturn(4L)
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))
            whenever(monitorConnectivityUseCase()).thenReturn(flowOf(true))
            whenever(
                timelineImagePreviewManager.initialize(
                    any(),
                    any(),
                    any(),
                    any(),
                    any()
                )
            ).thenReturn(10)
            whenever(timelineImagePreviewManager.indexOfImageNode(3, NodeId(4L))).thenReturn(4)
            whenever(timelineImagePreviewManager.getImageNodeAtIndex(4)).thenReturn(tappedNode)
            initViewModel()

            advanceUntilIdle()

            val state = underTest.state.value
            assertThat(state.currentImageNodeIndex).isEqualTo(4)
            assertThat(state.currentImageNode).isEqualTo(tappedNode)
        }

    @Test
    fun `test that moveToRubbishBin shows the next timeline node when the node is moved`() =
        runTest {
            val nextNode = mock<ImageNode>()
            stubTimelineRemovalSession(total = 10)
            whenever(timelineImagePreviewManager.removeImageNode(NodeId(3L))).thenReturn(3)
            initViewModel()
            advanceUntilIdle()
            whenever(timelineImagePreviewManager.getImageNodeAtIndex(3)).thenReturn(nextNode)

            underTest.moveToRubbishBin(NodeId(3L))
            advanceUntilIdle()

            val state = underTest.state.value
            assertThat(state.totalImageCount).isEqualTo(9)
            assertThat(state.removedImageCount).isEqualTo(1)
            assertThat(state.currentImageNodeIndex).isEqualTo(3)
            assertThat(state.currentImageNode).isEqualTo(nextNode)
            assertThat(underTest.resolveImageNode(3)).isEqualTo(nextNode)
        }

    @Test
    fun `test that moveToRubbishBin shows the previous timeline node when the last node is moved`() =
        runTest {
            val previousNode = mock<ImageNode>()
            stubTimelineRemovalSession(total = 4)
            whenever(timelineImagePreviewManager.removeImageNode(NodeId(3L))).thenReturn(3)
            whenever(timelineImagePreviewManager.getImageNodeAtIndex(2)).thenReturn(previousNode)
            initViewModel()
            advanceUntilIdle()

            underTest.moveToRubbishBin(NodeId(3L))
            advanceUntilIdle()

            val state = underTest.state.value
            assertThat(state.totalImageCount).isEqualTo(3)
            assertThat(state.currentImageNodeIndex).isEqualTo(2)
            assertThat(state.currentImageNode).isEqualTo(previousNode)
        }

    @Test
    fun `test that moveToRubbishBin leaves no timeline content when the only node is moved`() =
        runTest {
            stubTimelineRemovalSession(total = 1, index = 0)
            whenever(timelineImagePreviewManager.removeImageNode(NodeId(3L))).thenReturn(0)
            initViewModel()
            advanceUntilIdle()

            underTest.moveToRubbishBin(NodeId(3L))
            advanceUntilIdle()

            assertThat(underTest.state.value.hasNoContent).isTrue()
        }

    @Test
    fun `test that moveToRubbishBin keeps the timeline node when the move has errors`() =
        runTest {
            stubTimelineRemovalSession(total = 10, errorCount = 1)
            initViewModel()
            advanceUntilIdle()

            underTest.moveToRubbishBin(NodeId(3L))
            advanceUntilIdle()

            verify(timelineImagePreviewManager, never()).removeImageNode(any())
            assertThat(underTest.state.value.totalImageCount).isEqualTo(10)
        }

    /**
     * Puts the ViewModel on the paginated timeline path at [index] of [total] nodes, with the anchor
     * node id 3, and stubs the Rubbish Bin move result with [errorCount].
     */
    private suspend fun stubTimelineRemovalSession(total: Int, index: Int = 3, errorCount: Int = 0) {
        whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
            .thenReturn(ImagePreviewFetcherSource.TIMELINE)
        whenever(savedStateHandle.get<Int>(PARAMS_CURRENT_IMAGE_NODE_INDEX)).thenReturn(index)
        whenever(savedStateHandle.get<Long>(PARAMS_CURRENT_IMAGE_NODE_ID_VALUE)).thenReturn(3L)
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))
        whenever(monitorConnectivityUseCase()).thenReturn(flowOf(true))
        whenever(timelineImagePreviewManager.initialize(any(), any(), any(), any(), any()))
            .thenReturn(total)
        whenever(timelineImagePreviewManager.indexOfImageNode(index, NodeId(3L))).thenReturn(index)
        whenever(timelineImagePreviewManager.getImageNodeAtIndex(index)).thenReturn(mock())
        whenever(moveNodesToRubbishUseCase(listOf(3L))).thenReturn(
            MoveRequestResult.RubbishMovement(
                count = 1,
                errorCount = errorCount,
                oldParentHandle = null,
                nodes = listOf(3L),
            )
        )
        whenever(nodeMoveRequestMessageMapper(any())).thenReturn("Moved")
    }

    @Test
    fun `test that timeline pagination shows the anchor immediately using the grid total`() =
        runTest {
            val anchorNode = mock<ImageNode>()
            whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
                .thenReturn(ImagePreviewFetcherSource.TIMELINE)
            whenever(savedStateHandle.get<Int>(PARAMS_CURRENT_IMAGE_NODE_INDEX)).thenReturn(3)
            whenever(savedStateHandle.get<Int>(PARAMS_CURRENT_IMAGE_NODE_TOTAL_COUNT)).thenReturn(10)
            whenever(savedStateHandle.get<Long>(PARAMS_CURRENT_IMAGE_NODE_ID_VALUE)).thenReturn(3L)
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))
            whenever(monitorConnectivityUseCase()).thenReturn(flowOf(true))
            whenever(
                timelineImagePreviewManager.initialize(
                    any(),
                    any(),
                    any(),
                    any(),
                    any()
                )
            ).thenReturn(10)
            whenever(timelineImagePreviewManager.getImageNode(NodeId(3L))).thenReturn(anchorNode)
            whenever(timelineImagePreviewManager.indexOfImageNode(3, NodeId(3L))).thenReturn(3)
            initViewModel()

            advanceUntilIdle()

            verify(timelineImagePreviewManager, atLeastOnce()).getImageNode(NodeId(3L))
            // The anchor is served from the pre-resolved node, not the (slow) index path.
            verify(timelineImagePreviewManager, never()).getImageNodeAtIndex(any())
            val state = underTest.state.value
            assertThat(state.totalImageCount).isEqualTo(10)
            assertThat(state.currentImageNodeIndex).isEqualTo(3)
            assertThat(state.currentImageNode).isEqualTo(anchorNode)
        }

    @Test
    fun `test that onPageChanged resolves and shows the node for the new page`() = runTest {
        val node48 = mock<ImageNode>()
        whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
            .thenReturn(ImagePreviewFetcherSource.TIMELINE)
        whenever(savedStateHandle.get<Int>(PARAMS_CURRENT_IMAGE_NODE_INDEX)).thenReturn(0)
        whenever(savedStateHandle.get<Long>(PARAMS_CURRENT_IMAGE_NODE_ID_VALUE)).thenReturn(0L)
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))
        whenever(monitorConnectivityUseCase()).thenReturn(flowOf(true))
        whenever(
            timelineImagePreviewManager.initialize(
                any(),
                any(),
                any(),
                any(),
                any()
            )
        ).thenReturn(100)
        whenever(timelineImagePreviewManager.indexOfImageNode(0, NodeId(0L))).thenReturn(0)
        initViewModel()
        advanceUntilIdle()
        whenever(timelineImagePreviewManager.getImageNodeAtIndex(48)).thenReturn(node48)

        underTest.onPageChanged(48)
        advanceUntilIdle()

        val state = underTest.state.value
        assertThat(state.currentImageNodeIndex).isEqualTo(48)
        assertThat(state.currentImageNode).isEqualTo(node48)
    }

    @Test
    fun `test that resolveImageNode delegates each page to the timeline manager`() = runTest {
        whenever(savedStateHandle.get<ImagePreviewFetcherSource>(IMAGE_NODE_FETCHER_SOURCE))
            .thenReturn(ImagePreviewFetcherSource.TIMELINE)
        whenever(savedStateHandle.get<Int>(PARAMS_CURRENT_IMAGE_NODE_INDEX)).thenReturn(0)
        whenever(savedStateHandle.get<Long>(PARAMS_CURRENT_IMAGE_NODE_ID_VALUE)).thenReturn(0L)
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))
        whenever(monitorConnectivityUseCase()).thenReturn(flowOf(true))
        whenever(
            timelineImagePreviewManager.initialize(
                any(),
                any(),
                any(),
                any(),
                any()
            )
        ).thenReturn(100)
        whenever(timelineImagePreviewManager.indexOfImageNode(0, NodeId(0L))).thenReturn(0)
        val nodes = mutableMapOf<Int, ImageNode>()
        (46..50).forEach { index ->
            val node = mock<ImageNode>()
            nodes[index] = node
            whenever(timelineImagePreviewManager.getImageNodeAtIndex(index)).thenReturn(node)
        }
        initViewModel()
        advanceUntilIdle()

        (46..50).forEach { index ->
            assertThat(underTest.resolveImageNode(index)).isEqualTo(nodes[index])
            verify(timelineImagePreviewManager).getImageNodeAtIndex(index)
        }
    }
}