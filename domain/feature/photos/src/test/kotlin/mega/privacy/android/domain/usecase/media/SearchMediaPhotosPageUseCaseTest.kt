package mega.privacy.android.domain.usecase.media

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.SortOrder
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
class SearchMediaPhotosPageUseCaseTest {
    private lateinit var underTest: SearchMediaPhotosPageUseCase

    private val photosRepository = mock<PhotosRepository>()

    @BeforeAll
    fun setUp() {
        underTest = SearchMediaPhotosPageUseCase(photosRepository = photosRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(photosRepository)
    }

    @Test
    fun `test that invoke returns the page that the repository searches`() = runTest {
        val page = PhotosPage(photos = emptyList(), nodeCount = 100, hasMore = true)
        whenever(
            photosRepository.searchPhotosByPage(
                query = "beach",
                excludeSensitive = true,
                order = SortOrder.ORDER_MODIFICATION_DESC,
                maxElements = 100,
                offset = 200L,
            )
        ) doReturn page

        val actual = underTest(
            query = "beach",
            excludeSensitive = true,
            order = SortOrder.ORDER_MODIFICATION_DESC,
            offset = 200L,
            pageSize = 100,
        )

        assertThat(actual).isEqualTo(page)
    }
}
