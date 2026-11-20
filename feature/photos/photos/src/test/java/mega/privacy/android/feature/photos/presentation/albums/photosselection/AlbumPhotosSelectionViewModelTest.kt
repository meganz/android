package mega.privacy.android.feature.photos.presentation.albums.photosselection

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.triggered
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.UnknownFileTypeInfo
import mega.privacy.android.domain.entity.media.MediaTimelineFilter
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.photos.Album
import mega.privacy.android.domain.entity.photos.AlbumId
import mega.privacy.android.domain.entity.photos.Photo
import mega.privacy.android.domain.entity.photos.PhotosPage
import mega.privacy.android.domain.usecase.AddPhotosToAlbum
import mega.privacy.android.domain.usecase.GetAlbumPhotos
import mega.privacy.android.domain.usecase.GetUserAlbum
import mega.privacy.android.domain.usecase.camerauploads.GetCameraUploadFolderHandlesUseCase
import mega.privacy.android.domain.usecase.media.GetMediaPhotosPageUseCase
import mega.privacy.android.domain.usecase.media.MonitorMediaScopeChangesUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.thumbnailpreview.DownloadThumbnailUseCase
import mega.privacy.android.feature.photos.mapper.PhotoUiStateMapper
import mega.privacy.android.feature.photos.mapper.TimelineFilterUiStateMapper
import mega.privacy.android.feature.photos.model.FilterMediaSource
import mega.privacy.android.feature.photos.model.PhotoUiState
import mega.privacy.android.feature.photos.model.PhotosNodeContentItem
import mega.privacy.android.feature.photos.model.TimelinePhotosSource
import mega.privacy.android.feature.photos.presentation.albums.photosselection.AlbumPhotosSelectionViewModel.Companion.MAX_SELECTION_NUM
import mega.privacy.android.feature.photos.presentation.albums.photosselection.AlbumPhotosSelectionViewModel.Companion.MEDIA_CHANGE_DEBOUNCE_MS
import mega.privacy.android.feature.photos.presentation.albums.photosselection.AlbumPhotosSelectionViewModel.Companion.PAGE_SIZE
import mega.privacy.android.feature.photos.presentation.timeline.TimelineFilterUiState
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import java.time.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AlbumPhotosSelectionViewModelTest {
    private lateinit var underTest: AlbumPhotosSelectionViewModel

    private val getUserAlbum = mock<GetUserAlbum>()
    private val getAlbumPhotos = mock<GetAlbumPhotos>()
    private val getMediaPhotosPageUseCase = mock<GetMediaPhotosPageUseCase>()
    private val getCameraUploadFolderHandlesUseCase = mock<GetCameraUploadFolderHandlesUseCase>()
    private val monitorMediaScopeChangesUseCase = mock<MonitorMediaScopeChangesUseCase>()
    private val monitorHiddenNodesEnabledUseCase = mock<MonitorHiddenNodesEnabledUseCase>()
    private val monitorShowHiddenItemsUseCase = mock<MonitorShowHiddenItemsUseCase>()
    private val timelineFilterUiStateMapper = TimelineFilterUiStateMapper()
    private val downloadThumbnailUseCase = mock<DownloadThumbnailUseCase>()
    private val addPhotosToAlbum = mock<AddPhotosToAlbum>()
    private val photoUiStateMapper = mock<PhotoUiStateMapper>()
    private val fileTypeIconMapper = mock<FileTypeIconMapper>()

    private val cameraUploadFolderHandles = listOf(NodeId(100L))
    private lateinit var mediaChanges: MutableSharedFlow<Unit>
    private val images = listOf(createImage(id = 1L), createImage(id = 2L), createImage(id = 3L))

    @BeforeEach
    fun setUp() {
        mediaChanges = MutableSharedFlow()
        getCameraUploadFolderHandlesUseCase.stub {
            on { invoke() } doReturn cameraUploadFolderHandles
        }
        monitorHiddenNodesEnabledUseCase.stub { on { invoke() } doReturn flowOf(false) }
        monitorShowHiddenItemsUseCase.stub { on { invoke() } doReturn flowOf(false) }
        monitorMediaScopeChangesUseCase.stub { on { invoke() } doReturn mediaChanges }
        getUserAlbum.stub { on { invoke(any()) } doReturn emptyFlow() }
        getMediaPhotosPageUseCase.stub {
            on { invoke(any(), any(), any(), any()) } doReturn
                    PhotosPage(photos = images, nodeCount = images.size, hasMore = false)
        }
        photoUiStateMapper.stub {
            on { invoke(any()) } doAnswer { createPhotoUiState(it.getArgument(0)) }
        }
        fileTypeIconMapper.stub {
            on { invoke(any(), any()) } doReturn iconPackR.drawable.ic_image_medium_solid
        }

        underTest = createViewModel()
    }

    @AfterEach
    fun tearDown() {
        reset(
            getUserAlbum,
            getAlbumPhotos,
            getMediaPhotosPageUseCase,
            getCameraUploadFolderHandlesUseCase,
            monitorMediaScopeChangesUseCase,
            monitorHiddenNodesEnabledUseCase,
            monitorShowHiddenItemsUseCase,
            downloadThumbnailUseCase,
            addPhotosToAlbum,
            photoUiStateMapper,
            fileTypeIconMapper,
        )
    }

    @Test
    fun `test that init loads the first page of all locations with the newest photos first`() =
        runTest {
            verify(getMediaPhotosPageUseCase).invoke(
                filter = filterFor(FilterMediaSource.AllPhotos),
                order = SortOrder.ORDER_MODIFICATION_DESC,
                offset = 0L,
                pageSize = PAGE_SIZE,
            )
            underTest.state.test {
                val state = awaitItem()
                assertThat(state.isLoading).isFalse()
                assertThat(state.photos).isEqualTo(images)
                assertThat(
                    state.photosNodeContentItems
                        .filterIsInstance<PhotosNodeContentItem.PhotoNodeItem>()
                        .map { it.node.photo.id }
                ).containsExactly(1L, 2L, 3L).inOrder()
            }
        }

    @Test
    fun `test that init shows the filter menu when cloud drive and camera uploads have media`() =
        runTest {
            underTest.state.test {
                val state = awaitItem()
                assertThat(state.showFilterMenu).isTrue()
                assertThat(state.selectedLocation).isEqualTo(TimelinePhotosSource.ALL_PHOTOS)
                assertThat(state.isLocationDetermined).isTrue()
            }
        }

    @Test
    fun `test that init selects cloud drive when no camera upload folder exists`() = runTest {
        getCameraUploadFolderHandlesUseCase.stub { on { invoke() } doReturn emptyList() }

        underTest = createViewModel()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.showFilterMenu).isFalse()
            assertThat(state.selectedLocation).isEqualTo(TimelinePhotosSource.CLOUD_DRIVE)
        }
    }

    @Test
    fun `test that init hides the sensitive photos when hidden nodes are enabled and show hidden items is off`() =
        runTest {
            monitorHiddenNodesEnabledUseCase.stub { on { invoke() } doReturn flowOf(true) }

            underTest = createViewModel()

            verify(getMediaPhotosPageUseCase).invoke(
                filter = filterFor(
                    mediaSource = FilterMediaSource.AllPhotos,
                    sensitivity = MediaTimelineFilter.Sensitivity.HideSensitive,
                ),
                order = SortOrder.ORDER_MODIFICATION_DESC,
                offset = 0L,
                pageSize = PAGE_SIZE,
            )
        }

    @Test
    fun `test that loadMorePhotos appends the next page from the end of the loaded nodes`() =
        runTest {
            val nextImage = createImage(id = 4L)
            getMediaPhotosPageUseCase.stub {
                on { invoke(any(), any(), eq(0L), eq(PAGE_SIZE)) } doReturn
                        PhotosPage(photos = images, nodeCount = PAGE_SIZE, hasMore = true)
                on { invoke(any(), any(), eq(PAGE_SIZE.toLong()), eq(PAGE_SIZE)) } doReturn
                        PhotosPage(photos = listOf(nextImage), nodeCount = 1, hasMore = false)
            }
            underTest = createViewModel()

            underTest.loadMorePhotos()

            underTest.state.test {
                assertThat(awaitItem().photos).isEqualTo(images + nextImage)
            }
        }

    @Test
    fun `test that loadMorePhotos does not read the SDK when all the photos are loaded`() =
        runTest {
            underTest.loadMorePhotos()

            verify(getMediaPhotosPageUseCase, never()).invoke(
                filter = any(),
                order = any(),
                offset = eq(images.size.toLong()),
                pageSize = any(),
            )
        }

    @Test
    fun `test that updateLocation reloads the photos of camera uploads and keeps the selection`() =
        runTest {
            underTest.selectPhoto(createPhotoUiState(images[0]))

            underTest.updateLocation(TimelinePhotosSource.CAMERA_UPLOAD)

            verify(getMediaPhotosPageUseCase).invoke(
                filter = filterFor(FilterMediaSource.CameraUpload),
                order = SortOrder.ORDER_MODIFICATION_DESC,
                offset = 0L,
                pageSize = PAGE_SIZE,
            )
            underTest.state.test {
                val state = awaitItem()
                assertThat(state.selectedLocation).isEqualTo(TimelinePhotosSource.CAMERA_UPLOAD)
                assertThat(state.selectedPhotoIds).containsExactly(images[0].id)
            }
        }

    @Test
    fun `test that a media change reloads the loaded photos and keeps the selection`() = runTest {
        underTest.selectPhoto(createPhotoUiState(images[0]))
        underTest.selectPhoto(createPhotoUiState(images[1]))
        getMediaPhotosPageUseCase.stub {
            on { invoke(any(), any(), any(), eq(PAGE_SIZE)) } doReturn
                    PhotosPage(photos = listOf(images[0]), nodeCount = 1, hasMore = false)
        }

        mediaChanges.emit(Unit)
        advancePastDebounce()

        verify(getMediaPhotosPageUseCase, times(2)).invoke(
            filter = filterFor(FilterMediaSource.AllPhotos),
            order = SortOrder.ORDER_MODIFICATION_DESC,
            offset = 0L,
            pageSize = PAGE_SIZE,
        )
        underTest.state.test {
            val state = awaitItem()
            assertThat(state.photos).containsExactly(images[0])
            assertThat(state.selectedPhotoIds).containsExactly(images[0].id, images[1].id)
        }
    }

    @Test
    fun `test that a media change shows the filter menu when camera uploads gets its first folder`() =
        runTest {
            getCameraUploadFolderHandlesUseCase.stub { on { invoke() } doReturn emptyList() }
            underTest = createViewModel()
            getCameraUploadFolderHandlesUseCase.stub {
                on { invoke() } doReturn cameraUploadFolderHandles
            }

            mediaChanges.emit(Unit)
            advancePastDebounce()

            underTest.state.test {
                val state = awaitItem()
                assertThat(state.showFilterMenu).isTrue()
                assertThat(state.selectedLocation).isEqualTo(TimelinePhotosSource.CLOUD_DRIVE)
            }
        }

    @Test
    fun `test that init loads all photos before the account details arrive`() = runTest {
        monitorHiddenNodesEnabledUseCase.stub { on { invoke() } doReturn MutableSharedFlow() }

        underTest = createViewModel()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.isLoading).isFalse()
            assertThat(state.photos).isEqualTo(images)
        }
    }

    @Test
    fun `test that loadMorePhotos does not add a photo that the next page repeats`() = runTest {
        getMediaPhotosPageUseCase.stub {
            on { invoke(any(), any(), eq(0L), eq(PAGE_SIZE)) } doReturn
                    PhotosPage(photos = images, nodeCount = PAGE_SIZE, hasMore = true)
            on { invoke(any(), any(), eq(PAGE_SIZE.toLong()), eq(PAGE_SIZE)) } doReturn
                    PhotosPage(photos = listOf(images[2]), nodeCount = 1, hasMore = false)
        }
        underTest = createViewModel()

        underTest.loadMorePhotos()

        underTest.state.test {
            assertThat(awaitItem().photos).isEqualTo(images)
        }
    }

    @Test
    fun `test that init emits the album when an album id is given`() = runTest {
        val album = createUserAlbum(id = AlbumId(1L), title = "Album 1")
        getUserAlbum.stub { on { invoke(album.id) } doReturn flowOf(album) }
        getAlbumPhotos.stub { on { invoke(album.id) } doReturn flowOf(listOf(images[0])) }

        underTest = createViewModel(albumId = album.id.id)

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.album).isEqualTo(album)
            assertThat(state.albumPhotoIds).containsExactly(images[0].id)
        }
    }

    @Test
    fun `test that selectPhoto and unselectPhoto update the selection`() = runTest {
        underTest.selectPhoto(createPhotoUiState(images[0]))
        underTest.selectPhoto(createPhotoUiState(images[1]))
        underTest.unselectPhoto(createPhotoUiState(images[0]))

        underTest.state.test {
            assertThat(awaitItem().selectedPhotoIds).containsExactly(images[1].id)
        }
    }

    @Test
    fun `test that selectPhoto does not select more photos than the maximum`() = runTest {
        (1L..MAX_SELECTION_NUM + 1L).forEach {
            underTest.selectPhoto(createPhotoUiState(createImage(id = it)))
        }

        underTest.state.test {
            assertThat(awaitItem().selectedPhotoIds).hasSize(MAX_SELECTION_NUM)
        }
    }

    @Test
    fun `test that clearSelection unselects all the photos`() = runTest {
        underTest.selectPhoto(createPhotoUiState(images[0]))

        underTest.clearSelection()

        underTest.state.test {
            assertThat(awaitItem().selectedPhotoIds).isEmpty()
        }
    }

    @Test
    fun `test that addPhotos adds the selected photos and emits the completed event`() = runTest {
        val album = createUserAlbum(id = AlbumId(1L))
        val photoIds = listOf(NodeId(1L), NodeId(2L), NodeId(3L))

        underTest.addPhotos(album, photoIds.map { it.longValue }.toSet())

        verify(addPhotosToAlbum).invoke(album.id, photoIds, false)
        underTest.state.test {
            assertThat(awaitItem().photosSelectionCompletedEvent).isEqualTo(triggered(3))
        }
    }

    private fun advancePastDebounce() {
        mainDispatcherExtension.testDispatcher.scheduler.advanceTimeBy(MEDIA_CHANGE_DEBOUNCE_MS + 1)
        mainDispatcherExtension.testDispatcher.scheduler.runCurrent()
    }

    private fun createViewModel(albumId: Long? = null) = AlbumPhotosSelectionViewModel(
        savedStateHandle = SavedStateHandle(),
        getUserAlbum = getUserAlbum,
        getAlbumPhotos = getAlbumPhotos,
        getMediaPhotosPageUseCase = getMediaPhotosPageUseCase,
        getCameraUploadFolderHandlesUseCase = getCameraUploadFolderHandlesUseCase,
        monitorMediaScopeChangesUseCase = monitorMediaScopeChangesUseCase,
        monitorHiddenNodesEnabledUseCase = monitorHiddenNodesEnabledUseCase,
        monitorShowHiddenItemsUseCase = monitorShowHiddenItemsUseCase,
        timelineFilterUiStateMapper = timelineFilterUiStateMapper,
        downloadThumbnailUseCase = downloadThumbnailUseCase,
        addPhotosToAlbum = addPhotosToAlbum,
        defaultDispatcher = UnconfinedTestDispatcher(),
        photoUiStateMapper = photoUiStateMapper,
        fileTypeIconMapper = fileTypeIconMapper,
        albumId = albumId,
        selectionMode = null,
    )

    private fun filterFor(
        mediaSource: FilterMediaSource,
        sensitivity: MediaTimelineFilter.Sensitivity = MediaTimelineFilter.Sensitivity.ShowAll,
    ) = timelineFilterUiStateMapper(
        filterUiState = TimelineFilterUiState(mediaSource = mediaSource),
        cameraUploadFolderHandles = cameraUploadFolderHandles,
    ).copy(sensitivity = sensitivity)

    private fun createUserAlbum(id: AlbumId, title: String = "") =
        Album.UserAlbum(id, title, null, 0L, 0L, false)

    private fun createImage(
        id: Long,
        modificationTime: LocalDateTime = LocalDateTime.of(2026, 5, 27, 8, 0),
        fileTypeInfo: FileTypeInfo = UnknownFileTypeInfo(mimeType = "", extension = ""),
    ): Photo = Photo.Image(
        id = id,
        albumPhotoId = null,
        parentId = 0L,
        name = "",
        isFavourite = false,
        creationTime = modificationTime,
        modificationTime = modificationTime,
        thumbnailFilePath = null,
        previewFilePath = null,
        fileTypeInfo = fileTypeInfo,
    )

    private fun createPhotoUiState(photo: Photo) = PhotoUiState.Image(
        id = photo.id,
        albumPhotoId = photo.albumPhotoId,
        parentId = photo.parentId,
        name = photo.name,
        isFavourite = photo.isFavourite,
        creationTime = photo.creationTime,
        modificationTime = photo.modificationTime,
        thumbnailFilePath = photo.thumbnailFilePath,
        previewFilePath = photo.previewFilePath,
        fileTypeInfo = photo.fileTypeInfo,
        base64Id = photo.base64Id,
        size = photo.size,
        isTakenDown = photo.isTakenDown,
        isSensitive = photo.isSensitive,
        isSensitiveInherited = photo.isSensitiveInherited,
    )

    companion object {
        @JvmField
        @RegisterExtension
        val mainDispatcherExtension = CoroutineMainDispatcherExtension(UnconfinedTestDispatcher())
    }
}
