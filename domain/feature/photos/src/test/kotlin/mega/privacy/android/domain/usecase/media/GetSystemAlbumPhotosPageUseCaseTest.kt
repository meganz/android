package mega.privacy.android.domain.usecase.media

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.SvgFileTypeInfo
import mega.privacy.android.domain.entity.media.MediaTimelineFilter
import mega.privacy.android.domain.entity.media.SystemAlbum
import mega.privacy.android.domain.entity.photos.Photo
import mega.privacy.android.domain.entity.photos.PhotosPage
import mega.privacy.android.domain.repository.PhotosRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetSystemAlbumPhotosPageUseCaseTest {
    private lateinit var underTest: GetSystemAlbumPhotosPageUseCase

    private val photosRepository = mock<PhotosRepository>()

    private val filter = MediaTimelineFilter(
        granularity = MediaTimelineFilter.Granularity.Day,
        category = MediaTimelineFilter.Category.All,
        location = MediaTimelineFilter.Location.CloudDriveAndVault,
        sensitivity = MediaTimelineFilter.Sensitivity.ShowAll,
        subCategory = MediaTimelineFilter.SubCategory.Gif,
    )
    private val systemAlbum = object : SystemAlbum {
        override val albumNameResId = 1
        override val hideWhenEmpty = true
        override val mediaTimelineFilter = filter
    }

    @BeforeAll
    fun setUp() {
        underTest = GetSystemAlbumPhotosPageUseCase(photosRepository = photosRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(photosRepository)
    }

    @Test
    fun `test that invoke reads the page with the album filter`() = runTest {
        whenever(photosRepository.listPhotosByPage(any(), any(), any(), any())) doReturn
                PhotosPage(photos = emptyList(), nodeCount = 0, hasMore = false)

        underTest(
            systemAlbum = systemAlbum,
            order = SortOrder.ORDER_MODIFICATION_ASC,
            offset = 500L,
            pageSize = 500,
        )

        verify(photosRepository).listPhotosByPage(
            filter = filter,
            order = SortOrder.ORDER_MODIFICATION_ASC,
            maxElements = 500,
            offset = 500L,
        )
    }

    @Test
    fun `test that invoke removes svg photos and keeps the node count`() = runTest {
        val image = photo(StaticImageFileTypeInfo(mimeType = "image/gif", extension = "gif"))
        val svg = photo(SvgFileTypeInfo(mimeType = "image/svg+xml", extension = "svg"))
        whenever(photosRepository.listPhotosByPage(any(), any(), any(), any())) doReturn
                PhotosPage(photos = listOf(image, svg), nodeCount = 3, hasMore = true)

        val actual = underTest(
            systemAlbum = systemAlbum,
            order = SortOrder.ORDER_MODIFICATION_DESC,
            offset = 0L,
            pageSize = 3,
        )

        assertThat(actual).isEqualTo(PhotosPage(photos = listOf(image), nodeCount = 3, hasMore = true))
    }

    private fun photo(fileType: FileTypeInfo): Photo.Image = mock {
        on { fileTypeInfo } doReturn fileType
    }
}
