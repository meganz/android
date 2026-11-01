package mega.privacy.android.domain.usecase.thumbnailpreview

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.domain.repository.thumbnailpreview.ThumbnailPreviewRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetPublicNodePreviewUseCaseTest {
    private val thumbnailPreviewRepository = mock<ThumbnailPreviewRepository>()
    private val underTest = GetPublicNodePreviewUseCase(
        thumbnailPreviewRepository = thumbnailPreviewRepository,
    )

    @BeforeEach
    fun resetMocks() = reset(thumbnailPreviewRepository)

    @Test
    fun `test that invoke returns the cached preview without downloading it again`() = runTest {
        val expected = mock<File>()
        whenever(thumbnailPreviewRepository.getPublicNodePreviewFromLocal(HANDLE))
            .thenReturn(expected)

        assertThat(underTest(HANDLE)).isEqualTo(expected)
        verify(thumbnailPreviewRepository, never()).downloadPublicNodePreview(HANDLE)
    }

    @Test
    fun `test that invoke downloads the preview and reads it back when it is not cached`() =
        runTest {
            val expected = mock<File>()
            whenever(thumbnailPreviewRepository.getPublicNodePreviewFromLocal(HANDLE))
                .thenReturn(null, expected)
            whenever(thumbnailPreviewRepository.downloadPublicNodePreview(HANDLE))
                .thenReturn(true)

            assertThat(underTest(HANDLE)).isEqualTo(expected)
            verify(thumbnailPreviewRepository).downloadPublicNodePreview(HANDLE)
        }

    @Test
    fun `test that invoke returns null without reading the cache again when there is nothing to download`() =
        runTest {
            whenever(thumbnailPreviewRepository.getPublicNodePreviewFromLocal(HANDLE))
                .thenReturn(null)
            whenever(thumbnailPreviewRepository.downloadPublicNodePreview(HANDLE))
                .thenReturn(false)

            assertThat(underTest(HANDLE)).isNull()
            verify(thumbnailPreviewRepository).getPublicNodePreviewFromLocal(HANDLE)
        }

    @Test
    fun `test that invoke returns null when the download fails`() = runTest {
        whenever(thumbnailPreviewRepository.getPublicNodePreviewFromLocal(HANDLE))
            .thenReturn(null)
        // downloadPublicNodePreview does not declare @Throws, so the checked exception has to
        // come from an answer rather than thenThrow.
        whenever(thumbnailPreviewRepository.downloadPublicNodePreview(HANDLE))
            .thenAnswer { throw MegaException(0, null) }

        assertThat(underTest(HANDLE)).isNull()
    }

    @Test
    fun `test that invoke rethrows the download failure when allowThrow is true`() = runTest {
        whenever(thumbnailPreviewRepository.getPublicNodePreviewFromLocal(HANDLE))
            .thenReturn(null)
        whenever(thumbnailPreviewRepository.downloadPublicNodePreview(HANDLE))
            .thenAnswer { throw MegaException(0, null) }

        assertThrows<MegaException> { underTest(HANDLE, allowThrow = true) }
    }
}

private const val HANDLE = 123L
