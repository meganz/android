package mega.privacy.android.domain.usecase.zipbrowser

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.ZipBrowserRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IsZipEntryExtractedUseCaseTest {
    private lateinit var underTest: IsZipEntryExtractedUseCase

    private val zipBrowserRepository = mock<ZipBrowserRepository>()

    @BeforeAll
    fun setUp() {
        underTest = IsZipEntryExtractedUseCase(zipBrowserRepository = zipBrowserRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(zipBrowserRepository)
    }

    @ParameterizedTest(name = "isExtracted: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke returns the value from the repository`(isExtracted: Boolean) =
        runTest {
            val unzipRootPath = "/cache/archive_0123456789abcdef/"
            val entryPath = "folder/file.txt"
            whenever(zipBrowserRepository.isZipEntryExtracted(unzipRootPath, entryPath))
                .thenReturn(isExtracted)

            assertThat(underTest(unzipRootPath, entryPath)).isEqualTo(isExtracted)
        }
}
