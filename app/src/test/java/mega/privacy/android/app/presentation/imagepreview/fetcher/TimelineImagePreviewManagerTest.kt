package mega.privacy.android.app.presentation.imagepreview.fetcher

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.GifFileTypeInfo
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.SvgFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.media.MediaTimelineFilter
import mega.privacy.android.domain.entity.media.MediaTimelineSection
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.photos.FilterMediaType
import mega.privacy.android.domain.entity.photos.ImageNodeInfo
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.domain.usecase.GetImageNodeByIdUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetCameraUploadFolderHandlesUseCase
import mega.privacy.android.domain.usecase.photos.GetMediaTimelineSectionsUseCase
import mega.privacy.android.domain.usecase.photos.ListTimelineImageNodeInfoByOffsetUseCase
import mega.privacy.android.feature.photos.mapper.TimelineFilterUiStateMapper
import mega.privacy.android.feature.photos.model.TimelinePhotosSource
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import kotlin.time.Duration
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TimelineImagePreviewManagerTest {

    private val getMediaTimelineSectionsUseCase = mock<GetMediaTimelineSectionsUseCase>()
    private val listTimelineImageNodeInfoByOffsetUseCase =
        mock<ListTimelineImageNodeInfoByOffsetUseCase>()
    private val getImageNodeByIdUseCase = mock<GetImageNodeByIdUseCase>()
    private val getCameraUploadFolderHandlesUseCase = mock<GetCameraUploadFolderHandlesUseCase>()
    private val getFileTypeInfoByNameUseCase = mock<GetFileTypeInfoByNameUseCase>()
    private val timelineFilterUiStateMapper = TimelineFilterUiStateMapper()

    private lateinit var underTest: TimelineImagePreviewManager

    @BeforeEach
    fun setUp() {
        wheneverBlocking { getCameraUploadFolderHandlesUseCase() }.thenReturn(emptyList())
        underTest = TimelineImagePreviewManager(
            getMediaTimelineSectionsUseCase = getMediaTimelineSectionsUseCase,
            listTimelineImageNodeInfoByOffsetUseCase = listTimelineImageNodeInfoByOffsetUseCase,
            getImageNodeByIdUseCase = getImageNodeByIdUseCase,
            timelineMediaFilterBuilder = TimelineMediaFilterBuilder(
                getCameraUploadFolderHandlesUseCase = getCameraUploadFolderHandlesUseCase,
                timelineFilterUiStateMapper = timelineFilterUiStateMapper,
            ),
            getFileTypeInfoByNameUseCase = getFileTypeInfoByNameUseCase,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @AfterEach
    fun tearDown() {
        reset(
            getMediaTimelineSectionsUseCase,
            listTimelineImageNodeInfoByOffsetUseCase,
            getImageNodeByIdUseCase,
            getCameraUploadFolderHandlesUseCase,
            getFileTypeInfoByNameUseCase,
        )
    }

    @Test
    fun `test that initializeAlbum loads the whole album ordering with one query`() = runTest {
        stubAlbumOrdering(listOf("a.gif"))

        underTest.initializeAlbum(
            filter = albumFilter,
            sortOrder = SortOrder.ORDER_MODIFICATION_ASC,
        )

        verify(listTimelineImageNodeInfoByOffsetUseCase).invoke(
            filter = albumFilter,
            section = null,
            order = SortOrder.ORDER_MODIFICATION_ASC,
            maxElements = 0,
            offset = 0L,
        )
    }

    @Test
    fun `test that initializeAlbum keeps every node of the album in album order`() =
        runTest {
            stubAlbumOrdering(listOf("a.gif", "b.svg", "c.jpg"))
            val svgNode = mock<ImageNode>()
            val nodeC = mock<ImageNode>()
            whenever(getImageNodeByIdUseCase(NodeId(1L))).thenReturn(svgNode)
            whenever(getImageNodeByIdUseCase(NodeId(2L))).thenReturn(nodeC)

            val total = underTest.initializeAlbum(
                filter = albumFilter,
                sortOrder = SortOrder.ORDER_MODIFICATION_DESC,
            )

            assertThat(total).isEqualTo(3)
            assertThat(underTest.getImageNodeAtIndex(1)).isEqualTo(svgNode)
            assertThat(underTest.getImageNodeAtIndex(2)).isEqualTo(nodeC)
        }

    @Test
    fun `test that getVideoHandlesInOrder returns the album videos in album order`() = runTest {
        stubAlbumOrdering(listOf("a.mp4", "b.jpg", "c.mp4"))

        underTest.initializeAlbum(
            filter = albumFilter,
            sortOrder = SortOrder.ORDER_MODIFICATION_DESC,
        )

        assertThat(underTest.getVideoHandlesInOrder()).containsExactly(0L, 2L).inOrder()
        verify(listTimelineImageNodeInfoByOffsetUseCase).invoke(any(), anyOrNull(), any(), any(), any())
    }

    @Test
    fun `test that initialize returns the total media count across sections`() = runTest {
        whenever(getMediaTimelineSectionsUseCase(any(), any()))
            .thenReturn(listOf(section("A", 3), section("B", 2)))

        val total = underTest.initialize(
            sortOrder = SortOrder.ORDER_MODIFICATION_DESC,
            mediaType = FilterMediaType.ALL_MEDIA,
            source = TimelinePhotosSource.ALL_PHOTOS,
            hideSensitive = false,
        )

        assertThat(total).isEqualTo(5)
    }

    @Test
    fun `test that initialize uses the known total and skips the sections query`() = runTest {
        val total = underTest.initialize(
            sortOrder = SortOrder.ORDER_MODIFICATION_DESC,
            mediaType = FilterMediaType.ALL_MEDIA,
            source = TimelinePhotosSource.ALL_PHOTOS,
            hideSensitive = false,
            knownTotal = 42,
        )

        assertThat(total).isEqualTo(42)
        verifyNoInteractions(getMediaTimelineSectionsUseCase)
    }

    @Test
    fun `test that initialize builds a newest photos filter with show all sensitivity`() = runTest {
        whenever(getMediaTimelineSectionsUseCase(any(), any())).thenReturn(emptyList())
        val filterCaptor = argumentCaptor<MediaTimelineFilter>()

        underTest.initialize(
            sortOrder = SortOrder.ORDER_MODIFICATION_DESC,
            mediaType = FilterMediaType.IMAGES,
            source = TimelinePhotosSource.ALL_PHOTOS,
            hideSensitive = false,
        )

        verify(getMediaTimelineSectionsUseCase)
            .invoke(filterCaptor.capture(), eq(SortOrder.ORDER_MODIFICATION_DESC))
        assertThat(filterCaptor.firstValue.category).isEqualTo(MediaTimelineFilter.Category.Photos)
        assertThat(filterCaptor.firstValue.sensitivity)
            .isEqualTo(MediaTimelineFilter.Sensitivity.ShowAll)
    }

    @Test
    fun `test that initialize hides sensitive nodes and passes the ascending order through`() =
        runTest {
            whenever(getMediaTimelineSectionsUseCase(any(), any())).thenReturn(emptyList())
            val filterCaptor = argumentCaptor<MediaTimelineFilter>()

            underTest.initialize(
                sortOrder = SortOrder.ORDER_MODIFICATION_ASC,
                mediaType = FilterMediaType.ALL_MEDIA,
                source = TimelinePhotosSource.ALL_PHOTOS,
                hideSensitive = true,
            )

            verify(getMediaTimelineSectionsUseCase)
                .invoke(filterCaptor.capture(), eq(SortOrder.ORDER_MODIFICATION_ASC))
            assertThat(filterCaptor.firstValue.sensitivity)
                .isEqualTo(MediaTimelineFilter.Sensitivity.HideSensitive)
        }

    @Test
    fun `test that getImageNodeAtIndex pages the ref list and resolves the node by id`() = runTest {
        val node = mock<ImageNode>()
        stubSections(total = 100)
        stubRefPages()
        whenever(getImageNodeByIdUseCase(NodeId(5L))).thenReturn(node)
        underTest.initialize(
            SortOrder.ORDER_MODIFICATION_DESC,
            FilterMediaType.ALL_MEDIA,
            TimelinePhotosSource.ALL_PHOTOS,
            false,
        )

        val result = underTest.getImageNodeAtIndex(5)

        assertThat(result).isEqualTo(node)
        verify(getImageNodeByIdUseCase).invoke(NodeId(5L))
    }

    @Test
    fun `test that getImageNodeAtIndex returns null without paging when the index is out of range`() =
        runTest {
            stubSections(total = 10)
            stubRefPages()
            underTest.initialize(
            SortOrder.ORDER_MODIFICATION_DESC,
            FilterMediaType.ALL_MEDIA,
            TimelinePhotosSource.ALL_PHOTOS,
            false,
        )

            val result = underTest.getImageNodeAtIndex(20)

            assertThat(result).isNull()
            verifyNoInteractions(listTimelineImageNodeInfoByOffsetUseCase)
        }

    @Test
    fun `test that indexOfImageNode returns the index where the node actually sits`() = runTest {
        stubSections(total = 100)
        stubRefPages()
        underTest.initialize(
            SortOrder.ORDER_MODIFICATION_DESC,
            FilterMediaType.ALL_MEDIA,
            TimelinePhotosSource.ALL_PHOTOS,
            false,
        )

        val index = underTest.indexOfImageNode(preferredIndex = 5, nodeId = NodeId(7L))

        assertThat(index).isEqualTo(7)
    }

    @Test
    fun `test that indexOfImageNode falls back to the preferred index when the node is not loaded`() =
        runTest {
            stubSections(total = 100)
            stubRefPages()
            underTest.initialize(
            SortOrder.ORDER_MODIFICATION_DESC,
            FilterMediaType.ALL_MEDIA,
            TimelinePhotosSource.ALL_PHOTOS,
            false,
        )

            val index = underTest.indexOfImageNode(preferredIndex = 5, nodeId = NodeId(999L))

            assertThat(index).isEqualTo(5)
        }

    @Test
    fun `test that getVideoHandlesInOrder queries a videos-only filter and returns the ordered handles`() =
        runTest {
            stubSections(total = 3)
            val filterCaptor = argumentCaptor<MediaTimelineFilter>()
            whenever(listTimelineImageNodeInfoByOffsetUseCase(any(), eq(null), any(), any(), any()))
                .thenReturn(
                    listOf(
                        ImageNodeInfo(NodeId(30L), "c.mp4"),
                        ImageNodeInfo(NodeId(10L), "a.mp4"),
                        ImageNodeInfo(NodeId(20L), "b.mp4"),
                    )
                )
            underTest.initialize(
                sortOrder = SortOrder.ORDER_MODIFICATION_DESC,
                mediaType = FilterMediaType.ALL_MEDIA,
                source = TimelinePhotosSource.ALL_PHOTOS,
                hideSensitive = true,
            )

            val handles = underTest.getVideoHandlesInOrder()

            assertThat(handles).containsExactly(30L, 10L, 20L).inOrder()
            verify(listTimelineImageNodeInfoByOffsetUseCase).invoke(
                filterCaptor.capture(),
                eq(null),
                eq(SortOrder.ORDER_MODIFICATION_DESC),
                eq(3),
                eq(0L),
            )
            assertThat(filterCaptor.firstValue.category)
                .isEqualTo(MediaTimelineFilter.Category.Videos)
            assertThat(filterCaptor.firstValue.sensitivity)
                .isEqualTo(MediaTimelineFilter.Sensitivity.HideSensitive)
        }

    @Test
    fun `test that getVideoHandlesInOrder returns empty when the ordering is never initialized`() =
        runTest {
            val handles = underTest.getVideoHandlesInOrder()

            assertThat(handles).isEmpty()
            verifyNoInteractions(listTimelineImageNodeInfoByOffsetUseCase)
        }

    @Test
    fun `test that getVideoHandlesInOrder returns empty when the timeline has no media`() =
        runTest {
            stubSections(total = 0)
            underTest.initialize(
                sortOrder = SortOrder.ORDER_MODIFICATION_DESC,
                mediaType = FilterMediaType.ALL_MEDIA,
                source = TimelinePhotosSource.ALL_PHOTOS,
                hideSensitive = false,
            )

            val handles = underTest.getVideoHandlesInOrder()

            assertThat(handles).isEmpty()
            verifyNoInteractions(listTimelineImageNodeInfoByOffsetUseCase)
        }

    @Test
    fun `test that getImageNode resolves the node by id`() = runTest {
        val node = mock<ImageNode>()
        whenever(getImageNodeByIdUseCase(NodeId(7L))).thenReturn(node)

        val result = underTest.getImageNode(NodeId(7L))

        assertThat(result).isEqualTo(node)
        verify(getImageNodeByIdUseCase).invoke(NodeId(7L))
    }

    @Test
    fun `test that removeImageNode shifts the following nodes down by one index`() = runTest {
        val nextNode = mock<ImageNode>()
        stubSections(total = 100)
        stubRefPages()
        whenever(getImageNodeByIdUseCase(NodeId(6L))).thenReturn(nextNode)
        underTest.initialize(
            SortOrder.ORDER_MODIFICATION_DESC,
            FilterMediaType.ALL_MEDIA,
            TimelinePhotosSource.ALL_PHOTOS,
            false,
        )
        underTest.getImageNodeAtIndex(5)

        val removedIndex = underTest.removeImageNode(NodeId(5L))

        assertThat(removedIndex).isEqualTo(5)
        assertThat(underTest.getImageNodeAtIndex(5)).isEqualTo(nextNode)
    }

    @Test
    fun `test that removeImageNode reduces the total media count`() = runTest {
        stubSections(total = 10)
        stubRefPages()
        whenever(getImageNodeByIdUseCase(any())).thenReturn(mock())
        underTest.initialize(
            SortOrder.ORDER_MODIFICATION_DESC,
            FilterMediaType.ALL_MEDIA,
            TimelinePhotosSource.ALL_PHOTOS,
            false,
        )
        underTest.getImageNodeAtIndex(0)

        underTest.removeImageNode(NodeId(0L))

        assertThat(underTest.getImageNodeAtIndex(9)).isNull()
    }

    @Test
    fun `test that removeImageNode returns null when the node is not in the loaded ordering`() =
        runTest {
            stubSections(total = 10)
            stubRefPages()
            underTest.initialize(
                SortOrder.ORDER_MODIFICATION_DESC,
                FilterMediaType.ALL_MEDIA,
                TimelinePhotosSource.ALL_PHOTOS,
                false,
            )
            underTest.getImageNodeAtIndex(0)

            val removedIndex = underTest.removeImageNode(NodeId(42L))

            assertThat(removedIndex).isNull()
        }

    private suspend fun stubSections(total: Int) {
        whenever(getMediaTimelineSectionsUseCase(any(), any()))
            .thenReturn(listOf(section("A", total)))
    }

    private suspend fun stubRefPages() {
        whenever(listTimelineImageNodeInfoByOffsetUseCase(any(), eq(null), any(), any(), any()))
            .thenAnswer { invocation ->
                val maxElements = invocation.getArgument<Int>(3)
                val offset = invocation.getArgument<Long>(4)
                (offset until offset + maxElements).map { ImageNodeInfo(NodeId(it), "n$it.jpg") }
            }
    }

    private val albumFilter = MediaTimelineFilter(
        granularity = MediaTimelineFilter.Granularity.Day,
        category = MediaTimelineFilter.Category.All,
        location = MediaTimelineFilter.Location.CloudDriveAndVault,
        sensitivity = MediaTimelineFilter.Sensitivity.ShowAll,
        subCategory = MediaTimelineFilter.SubCategory.Gif,
    )

    private suspend fun stubAlbumOrdering(names: List<String>) {
        whenever(listTimelineImageNodeInfoByOffsetUseCase(any(), eq(null), any(), eq(0), eq(0L)))
            .thenReturn(names.mapIndexed { index, name -> ImageNodeInfo(NodeId(index.toLong()), name) })
        names.forEach { name ->
            val fileType = when (name.substringAfterLast('.')) {
                "gif" -> GifFileTypeInfo(mimeType = "image/gif", extension = "gif")
                "mp4" -> VideoFileTypeInfo(mimeType = "video/mp4", extension = "mp4", duration = Duration.ZERO)
                "svg" -> SvgFileTypeInfo(mimeType = "image/svg+xml", extension = "svg")
                else -> StaticImageFileTypeInfo(mimeType = "image/jpeg", extension = "jpg")
            }
            whenever(getFileTypeInfoByNameUseCase(name)).thenReturn(fileType)
        }
    }

    private fun section(groupId: String, count: Int) = MediaTimelineSection(
        groupId = groupId,
        startDate = 0L,
        endDate = 0L,
        count = count.toLong(),
    )
}
