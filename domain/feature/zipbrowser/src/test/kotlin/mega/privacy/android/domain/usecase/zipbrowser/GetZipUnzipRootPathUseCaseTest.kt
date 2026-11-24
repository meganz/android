package mega.privacy.android.domain.usecase.zipbrowser

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.ZipBrowserRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetZipUnzipRootPathUseCaseTest {
    private lateinit var underTest: GetZipUnzipRootPathUseCase

    private val zipBrowserRepository = mock<ZipBrowserRepository>()

    @BeforeAll
    fun setUp() {
        underTest = GetZipUnzipRootPathUseCase(zipBrowserRepository = zipBrowserRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(zipBrowserRepository)
    }

    @Test
    fun `test that invoke returns the unzip root path from the repository`() = runTest {
        val zipFullPath = "/cache/archive.zip"
        val expected = "/cache/archive_0123456789abcdef/"
        whenever(zipBrowserRepository.getUnzipRootPath(zipFullPath)).thenReturn(expected)

        assertThat(underTest(zipFullPath)).isEqualTo(expected)
    }
}
