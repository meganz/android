package mega.privacy.android.domain.usecase.file

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.repository.FileSystemRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IsUriInAppPrivateStorageUseCaseTest {

    private lateinit var underTest: IsUriInAppPrivateStorageUseCase

    private val fileSystemRepository = mock<FileSystemRepository>()

    @BeforeAll
    fun setUp() {
        underTest = IsUriInAppPrivateStorageUseCase(fileSystemRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(fileSystemRepository)
    }

    @ParameterizedTest(name = "repository returns {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke returns the repository result`(isPrivate: Boolean) = runTest {
        val uriPath = UriPath("file:///data/data/mega.privacy.android.app/files/secret.pdf")
        whenever(fileSystemRepository.isUriInAppPrivateStorage(uriPath)).thenReturn(isPrivate)

        assertThat(underTest(uriPath)).isEqualTo(isPrivate)
    }
}
