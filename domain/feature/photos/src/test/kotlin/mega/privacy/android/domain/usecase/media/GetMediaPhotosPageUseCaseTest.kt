package mega.privacy.android.domain.usecase.media

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.media.MediaTimelineFilter
import mega.privacy.android.domain.entity.photos.PhotosPage
import mega.privacy.android.domain.repository.PhotosRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetMediaPhotosPageUseCaseTest {
    private lateinit var underTest: GetMediaPhotosPageUseCase

    private val photosRepository = mock<PhotosRepository>()

    private val filter = MediaTimelineFilter(
        granularity = MediaTimelineFilter.Granularity.Day,
        category = MediaTimelineFilter.Category.All,
        location = MediaTimelineFilter.Location.CloudDriveAndVault,
        sensitivity = MediaTimelineFilter.Sensitivity.HideSensitive,
    )

    @BeforeAll
    fun setUp() {
        underTest = GetMediaPhotosPageUseCase(photosRepository = photosRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(photosRepository)
    }

    @Test
    fun `test that invoke returns the page that the repository reads with the filter`() = runTest {
        val page = PhotosPage(photos = emptyList(), nodeCount = 3, hasMore = true)
        whenever(
            photosRepository.listPhotosByPage(
                filter = filter,
                order = SortOrder.ORDER_MODIFICATION_DESC,
                maxElements = 500,
                offset = 1000L,
            )
        ) doReturn page

        val actual = underTest(
            filter = filter,
            order = SortOrder.ORDER_MODIFICATION_DESC,
            offset = 1000L,
            pageSize = 500,
        )

        assertThat(actual).isEqualTo(page)
    }
}
