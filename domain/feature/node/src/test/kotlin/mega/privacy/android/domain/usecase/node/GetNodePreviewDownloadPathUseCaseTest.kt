package mega.privacy.android.domain.usecase.node

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.repository.CacheRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetNodePreviewDownloadPathUseCaseTest {
    private val cacheRepository: CacheRepository = mock()
    private val underTest = GetNodePreviewDownloadPathUseCase(cacheRepository)

    @BeforeEach
    fun resetMocks() {
        reset(cacheRepository)
    }

    @Test
    fun `test that invoke returns the path for the node handle and modification time`() =
        runTest {
            val node = mock<TypedFileNode> {
                whenever(it.id).thenReturn(NodeId(NODE_HANDLE))
                whenever(it.modificationTime).thenReturn(MODIFICATION_TIME)
            }
            whenever(
                cacheRepository.getPreviewDownloadPathForNode(NODE_HANDLE, MODIFICATION_TIME)
            ).thenReturn(EXPECTED_PATH)

            assertThat(underTest(node)).isEqualTo(EXPECTED_PATH)
        }

    private companion object {
        const val NODE_HANDLE = 1234L
        const val MODIFICATION_TIME = 1_700_000_000L
        const val EXPECTED_PATH = "/cache/1234_1700000000/"
    }
}
