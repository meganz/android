package mega.privacy.android.domain.usecase.home

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.entity.user.UserChanges
import mega.privacy.android.domain.repository.PinnedItemsRepository
import mega.privacy.android.domain.usecase.MonitorUserUpdates
import mega.privacy.android.domain.usecase.login.MonitorFetchNodesFinishUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorPinnedHomeItemsUseCaseTest {
    private lateinit var underTest: MonitorPinnedHomeItemsUseCase

    private val pinnedItemsRepository = mock<PinnedItemsRepository>()
    private val monitorUserUpdates = mock<MonitorUserUpdates>()
    private val monitorNodeUpdatesUseCase = mock<MonitorNodeUpdatesUseCase>()
    private val monitorFetchNodesFinishUseCase = mock<MonitorFetchNodesFinishUseCase>()

    private lateinit var userUpdates: MutableSharedFlow<UserChanges>
    private lateinit var nodeUpdates: MutableSharedFlow<NodeUpdate>
    private lateinit var fetchNodesFinish: MutableSharedFlow<Boolean>

    private val pinnedId = NodeId(1L)
    private val firstRead = listOf(pinnedItem(pinnedId, position = 0))
    private val secondRead = listOf(pinnedItem(pinnedId, position = 0), pinnedItem(NodeId(2L), 1))

    @BeforeAll
    fun setUp() {
        underTest = MonitorPinnedHomeItemsUseCase(
            pinnedItemsRepository = pinnedItemsRepository,
            monitorUserUpdates = monitorUserUpdates,
            monitorNodeUpdatesUseCase = monitorNodeUpdatesUseCase,
            monitorFetchNodesFinishUseCase = monitorFetchNodesFinishUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            pinnedItemsRepository,
            monitorUserUpdates,
            monitorNodeUpdatesUseCase,
            monitorFetchNodesFinishUseCase,
        )
        userUpdates = MutableSharedFlow()
        nodeUpdates = MutableSharedFlow()
        fetchNodesFinish = MutableSharedFlow()
        whenever(monitorUserUpdates()).thenReturn(userUpdates)
        whenever(monitorNodeUpdatesUseCase()).thenReturn(nodeUpdates)
        whenever(monitorFetchNodesFinishUseCase()).thenReturn(fetchNodesFinish)
    }

    @Test
    fun `test that invoke emits the pinned items on collection`() = runTest {
        whenever(pinnedItemsRepository.getPinnedItems()).thenReturn(firstRead)

        underTest().test {
            assertThat(awaitItem()).isEqualTo(firstRead)
        }
    }

    @Test
    fun `test that invoke orders the items by position`() = runTest {
        val second = pinnedItem(NodeId(2L), position = 1)
        val first = pinnedItem(pinnedId, position = 0)
        whenever(pinnedItemsRepository.getPinnedItems()).thenReturn(listOf(second, first))

        underTest().test {
            assertThat(awaitItem()).containsExactly(first, second).inOrder()
        }
    }

    @Test
    fun `test that invoke emits the items again when the pinned items attribute changes`() =
        runTest {
            whenever(pinnedItemsRepository.getPinnedItems()).thenReturn(firstRead, secondRead)

            underTest().test {
                assertThat(awaitItem()).isEqualTo(firstRead)
                userUpdates.emit(UserChanges.PinnedItems)
                assertThat(awaitItem()).isEqualTo(secondRead)
            }
        }

    @Test
    fun `test that invoke does not read again when another user attribute changes`() = runTest {
        whenever(pinnedItemsRepository.getPinnedItems()).thenReturn(firstRead, secondRead)

        underTest().test {
            assertThat(awaitItem()).isEqualTo(firstRead)
            userUpdates.emit(UserChanges.Firstname)
            expectNoEvents()
        }
        verify(pinnedItemsRepository, times(1)).getPinnedItems()
    }

    @Test
    fun `test that invoke emits the items again when fetch nodes finishes`() = runTest {
        whenever(pinnedItemsRepository.getPinnedItems()).thenReturn(firstRead, secondRead)

        underTest().test {
            assertThat(awaitItem()).isEqualTo(firstRead)
            fetchNodesFinish.emit(true)
            assertThat(awaitItem()).isEqualTo(secondRead)
        }
    }

    @Test
    fun `test that invoke emits the items again when a pinned node changes`() = runTest {
        whenever(pinnedItemsRepository.getPinnedItems()).thenReturn(firstRead, secondRead)

        underTest().test {
            assertThat(awaitItem()).isEqualTo(firstRead)
            nodeUpdates.emit(nodeUpdate(pinnedId))
            assertThat(awaitItem()).isEqualTo(secondRead)
        }
    }

    @Test
    fun `test that invoke does not read again when a node that is not pinned changes`() =
        runTest {
            whenever(pinnedItemsRepository.getPinnedItems()).thenReturn(firstRead, secondRead)

            underTest().test {
                assertThat(awaitItem()).isEqualTo(firstRead)
                nodeUpdates.emit(nodeUpdate(NodeId(99L)))
                expectNoEvents()
            }
            verify(pinnedItemsRepository, times(1)).getPinnedItems()
        }

    @Test
    fun `test that invoke does not emit when a re-read returns the same items`() = runTest {
        whenever(pinnedItemsRepository.getPinnedItems()).thenReturn(firstRead, firstRead)

        underTest().test {
            assertThat(awaitItem()).isEqualTo(firstRead)
            userUpdates.emit(UserChanges.PinnedItems)
            expectNoEvents()
        }
    }

    @Test
    fun `test that invoke throws when the repository fails`() = runTest {
        whenever(pinnedItemsRepository.getPinnedItems()).thenThrow(RuntimeException())

        underTest().test {
            assertThat(awaitError()).isInstanceOf(RuntimeException::class.java)
        }
    }

    private fun pinnedItem(nodeId: NodeId, position: Int) = PinnedHomeItem(
        nodeId = nodeId,
        position = position,
        pinnedAt = 1_700_000_000L,
        isAccessible = true,
        node = null,
    )

    private fun nodeUpdate(nodeId: NodeId): NodeUpdate {
        val node = mock<Node> { on { id } doReturn nodeId }
        return NodeUpdate(mapOf(node to listOf(NodeChanges.Attributes)))
    }
}
