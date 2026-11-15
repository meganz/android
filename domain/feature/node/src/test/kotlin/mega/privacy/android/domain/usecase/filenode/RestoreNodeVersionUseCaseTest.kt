package mega.privacy.android.domain.usecase.filenode

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.NodeRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RestoreNodeVersionUseCaseTest {
    private lateinit var underTest: RestoreNodeVersionUseCase

    private val nodeRepository = mock<NodeRepository>()

    @BeforeAll
    fun setUp() {
        underTest = RestoreNodeVersionUseCase(
            nodeRepository = nodeRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(nodeRepository)
    }

    @Test
    fun `test that invoke calls restoreNodeVersion with the version id`() = runTest {
        val versionId = NodeId(1L)

        underTest(versionId)

        verify(nodeRepository).restoreNodeVersion(versionId)
    }

    @Test
    fun `test that invoke throws when the repository fails`() = runTest {
        val versionId = NodeId(1L)
        whenever(nodeRepository.restoreNodeVersion(versionId)).thenThrow(RuntimeException())

        assertThrows<RuntimeException> { underTest(versionId) }
    }
}
