package mega.privacy.android.feature.photos.mapper

import android.content.Context
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.formatter.mapper.DurationInSecondsTextMapper
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedVideoNode
import mega.privacy.android.domain.entity.videosection.FavouritesVideoPlaylist
import mega.privacy.android.domain.entity.videosection.PlaylistType
import mega.privacy.android.domain.entity.videosection.SystemVideoPlaylist
import mega.privacy.android.domain.entity.videosection.UserVideoPlaylist
import mega.privacy.android.feature.photos.presentation.playlists.model.VideoPlaylistUiEntity
import org.junit.jupiter.api.Assertions.assertAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import kotlin.time.Duration.Companion.seconds

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class VideoPlaylistUiEntityMapperTest {
    private lateinit var underTest: VideoPlaylistUiEntityMapper

    private val context = mock<Context>()
    private val durationInSecondsTextMapper = mock<DurationInSecondsTextMapper>()

    private val id = 123456L
    private val title = "title"
    private val cover: Long? = null
    private val creationTime = 100L
    private val modificationTime = 200L
    private val testNodeId = NodeId(0)
    private val totalDuration = "10:00"

    private val videoNodeList = listOf(
        getVideoNode(testNodeId),
        getVideoNode(NodeId(1)),
        getVideoNode(NodeId(2)),
        getVideoNode(NodeId(3))
    )

    private fun getVideoNode(
        nodeId: NodeId,
        isMarkedSensitive: Boolean = false,
        isSensitiveInherited: Boolean = false,
    ) = mock<TypedVideoNode> {
        on { id }.thenReturn(nodeId)
        on { thumbnailPath }.thenReturn("thumbnailPath")
        on { hasThumbnail }.thenReturn(true)
        on { this.isMarkedSensitive }.thenReturn(isMarkedSensitive)
        on { this.isSensitiveInherited }.thenReturn(isSensitiveInherited)
    }

    private val videoNodeListWithHiddenVideos = listOf(
        getVideoNode(NodeId(0)),
        getVideoNode(NodeId(1), isMarkedSensitive = true),
        getVideoNode(NodeId(2)),
        getVideoNode(NodeId(3), isSensitiveInherited = true),
    )

    private fun getUserVideoPlaylist(videos: List<TypedVideoNode>?) = mock<UserVideoPlaylist> {
        on { id }.thenReturn(NodeId(id))
        on { title }.thenReturn(title)
        on { this.videos }.thenReturn(videos)
    }

    @BeforeAll
    fun setUp() {
        underTest = VideoPlaylistUiEntityMapper(
            durationInSecondsTextMapper = durationInSecondsTextMapper,
            context = context
        )
    }

    @Test
    fun `test that VideoPlaylistUIEntity can be mapped correctly when video is null and video playlist is UserVideoPlaylist`() =
        runTest {
            whenever(durationInSecondsTextMapper(anyOrNull())).thenReturn(totalDuration)
            val videoPlaylist = mock<UserVideoPlaylist> {
                on { id }.thenReturn(NodeId(id))
                on { title }.thenReturn(title)
                on { cover }.thenReturn(cover)
                on { creationTime }.thenReturn(creationTime)
                on { modificationTime }.thenReturn(modificationTime)
                on { videos }.thenReturn(null)
            }
            assertMappedVideoPlaylistUiEntityByUserVideoPlaylist(
                videoPlaylistUiEntity = underTest(videoPlaylist, showHiddenItems = true),
                expectedVideos = null
            )
        }

    @Test
    fun `test that VideoPlaylistUIEntity can be mapped correctly when video is not null and video playlist is UserVideoPlaylist`() =
        runTest {
            whenever(durationInSecondsTextMapper(anyOrNull())).thenReturn(totalDuration)

            val videoPlaylist = mock<UserVideoPlaylist> {
                on { id }.thenReturn(NodeId(id))
                on { title }.thenReturn(title)
                on { cover }.thenReturn(cover)
                on { creationTime }.thenReturn(creationTime)
                on { modificationTime }.thenReturn(modificationTime)
                on { totalDuration }.thenReturn(10.seconds)
                on { videos }.thenReturn(videoNodeList)
            }
            assertMappedVideoPlaylistUiEntityByUserVideoPlaylist(
                videoPlaylistUiEntity = underTest(videoPlaylist, showHiddenItems = true),
                expectedVideos = videoNodeList
            )
        }

    @Test
    fun `test that VideoPlaylistUIEntity can be mapped correctly when video is null and video playlist is SystemVideoPlaylist`() =
        runTest {
            val videoPlaylist = mock<SystemVideoPlaylist> {
                on { videos }.thenReturn(null)
            }
            assertMappedVideoPlaylistUiEntityBySystemVideoPlaylist(
                videoPlaylistUIEntity = underTest(videoPlaylist, showHiddenItems = true),
                expectedVideos = null
            )
        }

    @Test
    fun `test that VideoPlaylistUIEntity can be mapped correctly when video is not null and video playlist is SystemVideoPlaylist`() =
        runTest {
            whenever(durationInSecondsTextMapper(anyOrNull())).thenReturn(totalDuration)

            val videoPlaylist = mock<SystemVideoPlaylist> {
                on { videos }.thenReturn(videoNodeList)
            }
            assertMappedVideoPlaylistUiEntityBySystemVideoPlaylist(
                videoPlaylistUIEntity = underTest(videoPlaylist, showHiddenItems = true),
                expectedVideos = videoNodeList
            )
        }

    @Test
    fun `test that VideoPlaylistUIEntity can be mapped correctly when video is null and video playlist is FavouritesVideoPlaylist`() =
        runTest {
            whenever(context.getString(anyOrNull())).thenReturn("")
            val videoPlaylist = mock<FavouritesVideoPlaylist> {
                on { videos }.thenReturn(null)
            }
            assertMappedVideoPlaylistUiEntityBySystemVideoPlaylist(
                videoPlaylistUIEntity = underTest(videoPlaylist, showHiddenItems = true),
                expectedVideos = null
            )
        }

    @Test
    fun `test that VideoPlaylistUIEntity can be mapped correctly when video is not null and video playlist is FavouritesVideoPlaylist`() =
        runTest {
            whenever(durationInSecondsTextMapper(anyOrNull())).thenReturn(totalDuration)
            whenever(context.getString(anyOrNull())).thenReturn("")

            val videoPlaylist = mock<FavouritesVideoPlaylist> {
                on { videos }.thenReturn(videoNodeList)
            }
            assertMappedVideoPlaylistUiEntityBySystemVideoPlaylist(
                videoPlaylistUIEntity = underTest(videoPlaylist, showHiddenItems = true),
                expectedVideos = videoNodeList
            )
        }

    @Test
    fun `test that invoke returns the indices of the hidden thumbnail videos when showHiddenItems is true`() =
        runTest {
            whenever(durationInSecondsTextMapper(anyOrNull())).thenReturn(totalDuration)

            val actual = underTest(
                getUserVideoPlaylist(videoNodeListWithHiddenVideos),
                showHiddenItems = true,
            )

            assertThat(actual.thumbnailList)
                .containsExactly(NodeId(0), NodeId(1), NodeId(2), NodeId(3)).inOrder()
            assertThat(actual.sensitiveThumbnailIndices).containsExactly(1, 3)
            assertThat(actual.numberOfVideos).isEqualTo(4)
        }

    @Test
    fun `test that invoke removes the hidden videos when showHiddenItems is false`() =
        runTest {
            whenever(durationInSecondsTextMapper(anyOrNull())).thenReturn(totalDuration)

            val actual = underTest(
                getUserVideoPlaylist(videoNodeListWithHiddenVideos),
                showHiddenItems = false,
            )

            assertThat(actual.thumbnailList).containsExactly(NodeId(0), NodeId(2)).inOrder()
            assertThat(actual.sensitiveThumbnailIndices).isEmpty()
            assertThat(actual.numberOfVideos).isEqualTo(2)
        }

    @Test
    fun `test that invoke returns null thumbnailList when showHiddenItems is false and all videos are hidden`() =
        runTest {
            val actual = underTest(
                getUserVideoPlaylist(listOf(getVideoNode(NodeId(0), isMarkedSensitive = true))),
                showHiddenItems = false,
            )

            assertThat(actual.thumbnailList).isNull()
            assertThat(actual.numberOfVideos).isEqualTo(0)
        }

    private fun assertMappedVideoPlaylistUiEntityByUserVideoPlaylist(
        videoPlaylistUiEntity: VideoPlaylistUiEntity,
        expectedVideos: List<TypedVideoNode>?,
    ) {
        videoPlaylistUiEntity.let {
            assertAll(
                "Grouped Assertions of ${VideoPlaylistUiEntity::class.simpleName}",
                { assertThat(it.id.longValue).isEqualTo(id) },
                { assertThat(it.title).isEqualTo(title) },
                { assertThat(it.cover).isEqualTo(cover) },
                { assertThat(it.creationTime).isEqualTo(creationTime) },
                { assertThat(it.modificationTime).isEqualTo(modificationTime) },
                {
                    assertThat(it.thumbnailList?.size).isEqualTo(
                        expectedVideos?.let {
                            if (expectedVideos.size > 4) {
                                4
                            } else {
                                expectedVideos.size
                            }
                        }
                    )
                },
                {
                    assertThat(it.thumbnailList?.get(0)).isEqualTo(expectedVideos?.get(0)?.id)
                },
                { assertThat(it.numberOfVideos).isEqualTo(expectedVideos?.size ?: 0) },
                {
                    assertThat(it.totalDuration).isEqualTo(
                        if (expectedVideos == null)
                            ""
                        else
                            totalDuration
                    )
                },
                { assertThat(it.isSystemVideoPlayer).isFalse() },
                { assertThat(it.type).isEqualTo(PlaylistType.User) }
            )
        }
    }

    private fun assertMappedVideoPlaylistUiEntityBySystemVideoPlaylist(
        videoPlaylistUIEntity: VideoPlaylistUiEntity,
        expectedVideos: List<TypedVideoNode>?,
    ) {
        videoPlaylistUIEntity.let {
            assertAll(
                "Grouped Assertions of ${VideoPlaylistUiEntity::class.simpleName}",
                { assertThat(it.id.longValue).isEqualTo(-1) },
                {
                    assertThat(it.thumbnailList?.size).isEqualTo(
                        expectedVideos?.let {
                            if (expectedVideos.size > 4) {
                                4
                            } else {
                                expectedVideos.size
                            }
                        }
                    )
                },
                {
                    assertThat(it.thumbnailList?.get(0)).isEqualTo(expectedVideos?.get(0)?.id)
                },
                { assertThat(it.numberOfVideos).isEqualTo(expectedVideos?.size ?: 0) },
                {
                    assertThat(it.totalDuration).isEqualTo(
                        if (expectedVideos == null)
                            ""
                        else
                            totalDuration
                    )
                },
                { assertThat(it.isSystemVideoPlayer).isTrue() },
                { assertThat(it.type).isEqualTo(PlaylistType.Favourite) }
            )
        }
    }
}