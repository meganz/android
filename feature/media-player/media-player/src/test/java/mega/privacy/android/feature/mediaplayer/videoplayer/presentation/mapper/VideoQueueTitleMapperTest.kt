package mega.privacy.android.feature.mediaplayer.videoplayer.presentation.mapper

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.TypedVideoNode
import mega.privacy.android.domain.entity.offline.OtherOfflineNodeInformation
import mega.privacy.android.domain.usecase.GetParentNodeFromMegaApiFolderUseCase
import mega.privacy.android.domain.usecase.GetRootNodeFromMegaApiFolderUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideoNodeByHandleUseCase
import mega.privacy.android.domain.usecase.offline.GetOfflineNodeInformationByIdUseCase
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSource
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSourceType
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoQueueTitle
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class VideoQueueTitleMapperTest {

    private val getVideoNodeByHandleUseCase = mock<GetVideoNodeByHandleUseCase>()
    private val getOfflineNodeInformationByIdUseCase = mock<GetOfflineNodeInformationByIdUseCase>()
    private val getRootNodeFromMegaApiFolderUseCase = mock<GetRootNodeFromMegaApiFolderUseCase>()
    private val getParentNodeFromMegaApiFolderUseCase =
        mock<GetParentNodeFromMegaApiFolderUseCase>()

    private val underTest = VideoQueueTitleMapper(
        getVideoNodeByHandleUseCase = getVideoNodeByHandleUseCase,
        getOfflineNodeInformationByIdUseCase = getOfflineNodeInformationByIdUseCase,
        getRootNodeFromMegaApiFolderUseCase = getRootNodeFromMegaApiFolderUseCase,
        getParentNodeFromMegaApiFolderUseCase = getParentNodeFromMegaApiFolderUseCase,
    )

    @BeforeEach
    fun setUp() {
        reset(
            getVideoNodeByHandleUseCase,
            getOfflineNodeInformationByIdUseCase,
            getRootNodeFromMegaApiFolderUseCase,
            getParentNodeFromMegaApiFolderUseCase,
        )
    }

    private fun source(
        sourceType: VideoPlayerLaunchSourceType,
        parentHandle: Long = -1L,
        parentId: Int = -1,
        offlinePathDirectory: String? = null,
        localFilePath: String? = null,
        searchedItems: List<Long>? = null,
        mediaQueueTitle: String? = null,
        isPlaylist: Boolean = true,
        rebuildPlaylist: Boolean = true,
    ) = VideoPlayerLaunchSource(
        contentUri = null,
        handle = 1L,
        fileName = "video.mp4",
        sourceType = sourceType,
        parentHandle = parentHandle,
        parentId = parentId,
        offlinePathDirectory = offlinePathDirectory,
        localFilePath = localFilePath,
        searchedItems = searchedItems,
        mediaQueueTitle = mediaQueueTitle,
        isPlaylist = isPlaylist,
        rebuildPlaylist = rebuildPlaylist,
    )

    @ParameterizedTest(name = "{0} gives {1}")
    @MethodSource("provideSectionTitles")
    fun `test that invoke returns the section name when the launch is at the root`(
        sourceType: VideoPlayerLaunchSourceType,
        expected: Int,
    ) = runTest {
        assertThat(underTest(source(sourceType))).isEqualTo(VideoQueueTitle.Resource(expected))
    }

    private fun provideSectionTitles(): Stream<Arguments> = Stream.of(
        Arguments.of(
            VideoPlayerLaunchSourceType.Offline,
            sharedR.string.section_saved_for_offline_new,
        ),
        Arguments.of(VideoPlayerLaunchSourceType.VideoBrowse, sharedR.string.media_videos_tab_title),
        Arguments.of(VideoPlayerLaunchSourceType.Recents, sharedR.string.section_recents),
        Arguments.of(VideoPlayerLaunchSourceType.RecentsBucket, sharedR.string.section_recents),
        Arguments.of(
            VideoPlayerLaunchSourceType.Links,
            sharedR.string.shares_screen_links_shares_tab_title,
        ),
        Arguments.of(
            VideoPlayerLaunchSourceType.IncomingShares,
            sharedR.string.shares_screen_incoming_shares_tab_title,
        ),
        Arguments.of(
            VideoPlayerLaunchSourceType.OutgoingShares,
            sharedR.string.shares_screen_outgoing_shares_tab_title,
        ),
        Arguments.of(
            VideoPlayerLaunchSourceType.RubbishBin,
            sharedR.string.general_section_rubbish_bin,
        ),
        Arguments.of(
            VideoPlayerLaunchSourceType.FileBrowser,
            sharedR.string.general_section_cloud_drive,
        ),
        Arguments.of(
            VideoPlayerLaunchSourceType.Favourites,
            sharedR.string.general_section_cloud_drive,
        ),
        Arguments.of(
            VideoPlayerLaunchSourceType.MediaDiscovery,
            sharedR.string.general_section_cloud_drive,
        ),
        Arguments.of(
            VideoPlayerLaunchSourceType.ImageViewer,
            sharedR.string.general_section_cloud_drive,
        ),
        Arguments.of(
            VideoPlayerLaunchSourceType.AlbumSharing,
            sharedR.string.general_section_cloud_drive,
        ),
    )

    @ParameterizedTest(name = "{0}")
    @EnumSource(
        value = VideoPlayerLaunchSourceType::class,
        names = ["FileBrowser", "RubbishBin", "Backups", "Links", "IncomingShares",
            "OutgoingShares", "ContactFile", "MediaDiscovery", "ImageViewer", "AlbumSharing",
            "Favourites"],
    )
    fun `test that invoke returns the parent folder name when the launch is below the root`(
        sourceType: VideoPlayerLaunchSourceType,
    ) = runTest {
        val parent = mock<TypedVideoNode> { on { name }.thenReturn(FOLDER_NAME) }
        whenever(getVideoNodeByHandleUseCase(PARENT_HANDLE)).thenReturn(parent)

        assertThat(underTest(source(sourceType, parentHandle = PARENT_HANDLE)))
            .isEqualTo(VideoQueueTitle.Text(FOLDER_NAME))
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = VideoPlayerLaunchSourceType::class, names = ["Backups", "ContactFile"])
    fun `test that invoke returns null when the root has no shared string`(
        sourceType: VideoPlayerLaunchSourceType,
    ) = runTest {
        assertThat(underTest(source(sourceType))).isNull()
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(
        value = VideoPlayerLaunchSourceType::class,
        names = ["FileLink", "Chat", "Versions", "External", "Invalid", "Unknown"],
    )
    fun `test that invoke returns null when the launch has no queue`(
        sourceType: VideoPlayerLaunchSourceType,
    ) = runTest {
        assertThat(underTest(source(sourceType, mediaQueueTitle = PASSED_TITLE))).isNull()
    }

    @Test
    fun `test that invoke returns the parent folder name when the offline launch is in a folder`() =
        runTest {
            val parent = mock<OtherOfflineNodeInformation> { on { name }.thenReturn(FOLDER_NAME) }
            whenever(getOfflineNodeInformationByIdUseCase(OFFLINE_PARENT_ID)).thenReturn(parent)

            val actual = underTest(
                source(VideoPlayerLaunchSourceType.Offline, parentId = OFFLINE_PARENT_ID)
            )

            assertThat(actual).isEqualTo(VideoQueueTitle.Text(FOLDER_NAME))
        }

    @Test
    fun `test that invoke returns the folder above the played one when the launch is a zip`() =
        runTest {
            val actual = underTest(
                source(
                    VideoPlayerLaunchSourceType.Zip,
                    offlinePathDirectory = "/cache/archive/clips",
                )
            )

            assertThat(actual).isEqualTo(VideoQueueTitle.Text("archive"))
        }

    @Test
    fun `test that invoke reads the zip folder from the file path when no folder is given`() =
        runTest {
            val actual = underTest(
                source(
                    VideoPlayerLaunchSourceType.Zip,
                    localFilePath = "/cache/archive/clips/video.mp4",
                )
            )

            assertThat(actual).isEqualTo(VideoQueueTitle.Text("archive"))
        }

    @Test
    fun `test that invoke returns the root name when the folder link launch is at the root`() =
        runTest {
            val root = mock<FolderNode> { on { name }.thenReturn(FOLDER_NAME) }
            whenever(getRootNodeFromMegaApiFolderUseCase()).thenReturn(root)

            assertThat(underTest(source(VideoPlayerLaunchSourceType.FolderLink)))
                .isEqualTo(VideoQueueTitle.Text(FOLDER_NAME))
        }

    @Test
    fun `test that invoke returns the parent name when the folder link launch is in a folder`() =
        runTest {
            val parent = mock<FolderNode> { on { name }.thenReturn(FOLDER_NAME) }
            whenever(getParentNodeFromMegaApiFolderUseCase(PARENT_HANDLE)).thenReturn(parent)

            val actual = underTest(
                source(VideoPlayerLaunchSourceType.FolderLink, parentHandle = PARENT_HANDLE)
            )

            assertThat(actual).isEqualTo(VideoQueueTitle.Text(FOLDER_NAME))
        }

    @Test
    fun `test that invoke returns the passed title when the launch is a search`() = runTest {
        val actual = underTest(
            source(VideoPlayerLaunchSourceType.Search, mediaQueueTitle = PASSED_TITLE)
        )

        assertThat(actual).isEqualTo(VideoQueueTitle.Text(PASSED_TITLE))
    }

    @Test
    fun `test that invoke returns the passed title when the image viewer gives its own list`() =
        runTest {
            val actual = underTest(
                source(
                    VideoPlayerLaunchSourceType.ImageViewer,
                    parentHandle = PARENT_HANDLE,
                    searchedItems = listOf(1L, 2L),
                    mediaQueueTitle = PASSED_TITLE,
                )
            )

            assertThat(actual).isEqualTo(VideoQueueTitle.Text(PASSED_TITLE))
        }

    @Test
    fun `test that invoke returns null when the search passes no title`() = runTest {
        assertThat(underTest(source(VideoPlayerLaunchSourceType.Search))).isNull()
    }

    @Test
    fun `test that invoke returns null when the launch is not a playlist`() = runTest {
        val actual = underTest(source(VideoPlayerLaunchSourceType.VideoBrowse, isPlaylist = false))

        assertThat(actual).isNull()
    }

    @Test
    fun `test that invoke returns null when the playlist is not rebuilt`() = runTest {
        val actual = underTest(
            source(VideoPlayerLaunchSourceType.VideoBrowse, rebuildPlaylist = false)
        )

        assertThat(actual).isNull()
    }

    @Test
    fun `test that invoke returns null when the offline parent is not found`() = runTest {
        whenever(getOfflineNodeInformationByIdUseCase(OFFLINE_PARENT_ID)).thenReturn(null)

        val actual = underTest(
            source(VideoPlayerLaunchSourceType.Offline, parentId = OFFLINE_PARENT_ID)
        )

        assertThat(actual).isNull()
    }

    @Test
    fun `test that invoke returns null when the zip launch gives no path`() = runTest {
        assertThat(underTest(source(VideoPlayerLaunchSourceType.Zip))).isNull()
    }

    @Test
    fun `test that invoke returns null when the folder link root is not found`() = runTest {
        whenever(getRootNodeFromMegaApiFolderUseCase()).thenReturn(null)

        assertThat(underTest(source(VideoPlayerLaunchSourceType.FolderLink))).isNull()
    }

    @Test
    fun `test that invoke returns null when the parent folder has an empty name`() = runTest {
        val parent = mock<TypedVideoNode> { on { name }.thenReturn("") }
        whenever(getVideoNodeByHandleUseCase(PARENT_HANDLE)).thenReturn(parent)

        val actual = underTest(
            source(VideoPlayerLaunchSourceType.FileBrowser, parentHandle = PARENT_HANDLE)
        )

        assertThat(actual).isNull()
    }

    @Test
    fun `test that invoke ignores the passed title when the playlist is not rebuilt`() = runTest {
        val actual = underTest(
            source(
                VideoPlayerLaunchSourceType.Search,
                mediaQueueTitle = PASSED_TITLE,
                rebuildPlaylist = false,
            )
        )

        assertThat(actual).isNull()
    }

    @Test
    fun `test that invoke returns null when the parent folder is not found`() = runTest {
        whenever(getVideoNodeByHandleUseCase(PARENT_HANDLE)).thenReturn(null)

        val actual = underTest(
            source(VideoPlayerLaunchSourceType.FileBrowser, parentHandle = PARENT_HANDLE)
        )

        assertThat(actual).isNull()
    }

    private companion object {
        const val PARENT_HANDLE = 99L
        const val OFFLINE_PARENT_ID = 7
        const val FOLDER_NAME = "Holiday"
        const val PASSED_TITLE = "Search results"
    }
}
