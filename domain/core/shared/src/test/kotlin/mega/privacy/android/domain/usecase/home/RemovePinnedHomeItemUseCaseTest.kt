package mega.privacy.android.domain.usecase.home

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.PinnedItemsRepository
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
class RemovePinnedHomeItemUseCaseTest {
    private lateinit var underTest: RemovePinnedHomeItemUseCase

    private val pinnedItemsRepository = mock<PinnedItemsRepository>()

    @BeforeAll
    fun setUp() {
        underTest = RemovePinnedHomeItemUseCase(pinnedItemsRepository = pinnedItemsRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(pinnedItemsRepository)
    }

    @Test
    fun `test that invoke unpins the node`() = runTest {
        val nodeId = NodeId(123L)

        underTest(nodeId)

        verify(pinnedItemsRepository).unpinNode(nodeId)
    }

    @Test
    fun `test that invoke throws when the repository fails`() = runTest {
        val nodeId = NodeId(123L)
        whenever(pinnedItemsRepository.unpinNode(nodeId)).thenThrow(RuntimeException())

        assertThrows<RuntimeException> { underTest(nodeId) }
    }
}
