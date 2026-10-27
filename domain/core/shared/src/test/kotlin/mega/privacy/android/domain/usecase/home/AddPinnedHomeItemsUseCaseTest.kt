package mega.privacy.android.domain.usecase.home

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.PinnedItemsRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AddPinnedHomeItemsUseCaseTest {
    private lateinit var underTest: AddPinnedHomeItemsUseCase

    private val pinnedItemsRepository = mock<PinnedItemsRepository>()

    @BeforeAll
    fun setUp() {
        underTest = AddPinnedHomeItemsUseCase(pinnedItemsRepository = pinnedItemsRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(pinnedItemsRepository)
    }

    @Test
    fun `test that invoke pins every node in the given order`() = runTest {
        val first = NodeId(1L)
        val second = NodeId(2L)

        underTest(listOf(first, second))

        inOrder(pinnedItemsRepository) {
            verify(pinnedItemsRepository).pinNode(first)
            verify(pinnedItemsRepository).pinNode(second)
        }
    }

    @Test
    fun `test that invoke does not touch the repository when the list is empty`() = runTest {
        underTest(emptyList())

        verifyNoInteractions(pinnedItemsRepository)
    }

    @Test
    fun `test that invoke stops pinning when a pin fails`() = runTest {
        val first = NodeId(1L)
        val second = NodeId(2L)
        whenever(pinnedItemsRepository.pinNode(first)).thenThrow(RuntimeException())

        assertThrows<RuntimeException> { underTest(listOf(first, second)) }

        verify(pinnedItemsRepository, never()).pinNode(second)
    }
}
