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
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ReorderPinnedHomeItemsUseCaseTest {
    private lateinit var underTest: ReorderPinnedHomeItemsUseCase

    private val pinnedItemsRepository = mock<PinnedItemsRepository>()

    @BeforeAll
    fun setUp() {
        underTest = ReorderPinnedHomeItemsUseCase(pinnedItemsRepository = pinnedItemsRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(pinnedItemsRepository)
    }

    @Test
    fun `test that invoke stores the given order`() = runTest {
        val order = listOf(NodeId(2L), NodeId(1L))

        underTest(order)

        verify(pinnedItemsRepository).setPinnedItems(order)
    }

    @Test
    fun `test that invoke does not retry when the repository fails`() = runTest {
        val order = listOf(NodeId(2L), NodeId(1L))
        whenever(pinnedItemsRepository.setPinnedItems(order)).thenThrow(RuntimeException())

        assertThrows<RuntimeException> { underTest(order) }

        verify(pinnedItemsRepository, times(1)).setPinnedItems(order)
    }
}
