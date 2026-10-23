package mega.privacy.android.domain.usecase.camerauploads

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.CameraUploadsRepository
import mega.privacy.android.domain.repository.NodeRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

/**
 * Test class for [IsNewFolderNodeValidUseCase]
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class IsNewFolderNodeValidUseCaseTest {

    private lateinit var underTest: IsNewFolderNodeValidUseCase

    private val cameraUploadsRepository = mock<CameraUploadsRepository>()
    private val nodeRepository = mock<NodeRepository>()

    private val invalidHandle = -1L
    private val rootHandle = 987654L

    @BeforeAll
    fun setUp() {
        underTest = IsNewFolderNodeValidUseCase(
            cameraUploadsRepository = cameraUploadsRepository,
            nodeRepository = nodeRepository,
        )
    }

    @BeforeEach
    fun resetMocks() = runTest {
        reset(cameraUploadsRepository, nodeRepository)
        whenever(cameraUploadsRepository.getInvalidHandle()).thenReturn(invalidHandle)
        whenever(nodeRepository.getRootNodeId()).thenReturn(NodeId(rootHandle))
    }

    @Test
    fun `test that the new folder node is invalid when it is null`() = runTest {
        assertThat(underTest(null)).isFalse()
    }

    @Test
    fun `test that the new folder node is invalid when its handle is invalid`() = runTest {
        assertThat(underTest(invalidHandle)).isFalse()
    }

    @Test
    fun `test that the new folder node is invalid when it is the cloud drive root`() = runTest {
        assertThat(underTest(rootHandle)).isFalse()
    }

    @Test
    fun `test that the new folder node is valid`() = runTest {
        assertThat(underTest(123456L)).isTrue()
    }

    @Test
    fun `test that the new folder node is valid when the root node id cannot be retrieved`() =
        runTest {
            whenever(nodeRepository.getRootNodeId()).thenReturn(null)

            assertThat(underTest(123456L)).isTrue()
        }
}
