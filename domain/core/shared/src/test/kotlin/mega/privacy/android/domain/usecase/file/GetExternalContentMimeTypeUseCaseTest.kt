package mega.privacy.android.domain.usecase.file

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.repository.FileSystemRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetExternalContentMimeTypeUseCaseTest {

    private lateinit var underTest: GetExternalContentMimeTypeUseCase

    private val fileSystemRepository = mock<FileSystemRepository>()

    private val opaqueContentUri = UriPath("content://com.android.providers.downloads.documents/document/1234")

    @BeforeAll
    fun setUp() {
        underTest = GetExternalContentMimeTypeUseCase(fileSystemRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(fileSystemRepository)
    }

    @Test
    fun `test that invoke returns the declared MIME type when it is specific`() = runTest {
        val result = underTest(opaqueContentUri, "application/pdf")

        assertThat(result).isEqualTo("application/pdf")
        verify(fileSystemRepository, never()).getContentTypeFromContentUri(any())
    }

    @Test
    fun `test that invoke normalizes the declared MIME type`() = runTest {
        val result = underTest(opaqueContentUri, " Application/PDF; charset=binary")

        assertThat(result).isEqualTo("application/pdf")
    }

    @ParameterizedTest(name = "declared type: {0}")
    @ValueSource(strings = ["", "application/octet-stream", "*/*", "application/*"])
    fun `test that invoke returns the provider MIME type when the declared MIME type is generic`(
        declaredMimeType: String,
    ) = runTest {
        whenever(fileSystemRepository.getContentTypeFromContentUri(opaqueContentUri))
            .thenReturn("application/pdf")

        val result = underTest(opaqueContentUri, declaredMimeType)

        assertThat(result).isEqualTo("application/pdf")
    }

    @Test
    fun `test that invoke returns the display name MIME type when the declared and provider MIME types are generic`() =
        runTest {
            whenever(fileSystemRepository.getContentTypeFromContentUri(opaqueContentUri))
                .thenReturn("application/octet-stream")
            whenever(fileSystemRepository.getFileNameFromUri(opaqueContentUri.value))
                .thenReturn("report.pdf")
            whenever(fileSystemRepository.getGuessContentTypeFromName("report.pdf"))
                .thenReturn("application/pdf")

            val result = underTest(opaqueContentUri, "application/octet-stream")

            assertThat(result).isEqualTo("application/pdf")
        }

    @Test
    fun `test that invoke returns the path MIME type when the uri is not a content uri`() =
        runTest {
            val fileUri = UriPath("file:///storage/emulated/0/Download/report.pdf")
            whenever(fileSystemRepository.getGuessContentTypeFromName(fileUri.value))
                .thenReturn("application/pdf")

            val result = underTest(fileUri, null)

            assertThat(result).isEqualTo("application/pdf")
            verify(fileSystemRepository, never()).getContentTypeFromContentUri(any())
            verify(fileSystemRepository, never()).getFileNameFromUri(any())
        }

    @Test
    fun `test that invoke ignores the query of the uri when it guesses from the path`() =
        runTest {
            whenever(fileSystemRepository.getGuessContentTypeFromName("https://example.com/report.pdf"))
                .thenReturn("application/pdf")

            val result = underTest(UriPath("https://example.com/report.pdf?token=1#page=2"), null)

            assertThat(result).isEqualTo("application/pdf")
        }

    @Test
    fun `test that invoke returns null when no candidate is specific`() = runTest {
        whenever(fileSystemRepository.getContentTypeFromContentUri(opaqueContentUri))
            .thenReturn(null)
        whenever(fileSystemRepository.getFileNameFromUri(opaqueContentUri.value))
            .thenReturn("unknown")

        val result = underTest(opaqueContentUri, null)

        assertThat(result).isNull()
    }
}
