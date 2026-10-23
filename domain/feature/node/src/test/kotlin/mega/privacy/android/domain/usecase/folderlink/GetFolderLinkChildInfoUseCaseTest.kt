package mega.privacy.android.domain.usecase.folderlink

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.FolderChildInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.FolderLinkRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetFolderLinkChildInfoUseCaseTest {

    private lateinit var underTest: GetFolderLinkChildInfoUseCase

    private val folderLinkRepository = mock<FolderLinkRepository>()
    private val nodeId = NodeId(1L)

    @BeforeAll
    fun setUp() {
        underTest = GetFolderLinkChildInfoUseCase(folderLinkRepository = folderLinkRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(folderLinkRepository)
    }

    @Test
    fun `test that invoke returns the counts of the repository`() = runTest {
        val expected = FolderChildInfo(total = 10, files = 7, folders = 3, mediaFiles = 2)
        whenever(
            folderLinkRepository.getFolderChildInfo(nodeId = nodeId, includeMediaCount = true)
        ).thenReturn(expected)

        val actual = underTest(nodeId = nodeId, includeMediaCount = true)

        assertThat(actual).isEqualTo(expected)
    }

    @Test
    fun `test that invoke does not ask for the media count by default`() = runTest {
        underTest(nodeId = nodeId)

        verify(folderLinkRepository).getFolderChildInfo(nodeId = nodeId, includeMediaCount = false)
    }
}
