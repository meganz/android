package mega.privacy.android.domain.usecase.file

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.repository.FileSystemRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify

/**
 * Test class for [TakePersistableReadPermissionUseCase]
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class TakePersistableReadPermissionUseCaseTest {

    private lateinit var underTest: TakePersistableReadPermissionUseCase

    private val fileSystemRepository = mock<FileSystemRepository>()

    @BeforeAll
    fun setup() {
        underTest = TakePersistableReadPermissionUseCase(fileSystemRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(fileSystemRepository)
    }

    @Test
    fun `test that invoke takes a read only persistable permission from fileSystemRepository`() =
        runTest {
            val uriPath = UriPath("content://media/picker/0/item")
            underTest(uriPath)
            verify(fileSystemRepository).takePersistablePermission(uriPath, false)
        }
}
