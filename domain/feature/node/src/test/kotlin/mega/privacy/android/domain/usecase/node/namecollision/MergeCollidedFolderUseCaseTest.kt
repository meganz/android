package mega.privacy.android.domain.usecase.node.namecollision

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.MoveRequestResult
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeNameCollisionType
import mega.privacy.android.domain.entity.node.namecollision.FolderMergePlan
import mega.privacy.android.domain.entity.node.namecollision.FolderMergeTransfer
import mega.privacy.android.domain.exception.NotEnoughQuotaMegaException
import mega.privacy.android.domain.exception.QuotaExceededMegaException
import mega.privacy.android.domain.exception.node.ForeignNodeException
import mega.privacy.android.domain.repository.AccountRepository
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.usecase.node.MoveNodeUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class MergeCollidedFolderUseCaseTest {
    private lateinit var underTest: MergeCollidedFolderUseCase

    private val nodeRepository = mock<NodeRepository>()
    private val moveNodeUseCase = mock<MoveNodeUseCase>()
    private val accountRepository = mock<AccountRepository>()

    private val firstTransfer = FolderMergeTransfer(NodeId(1L), NodeId(10L))
    private val secondTransfer = FolderMergeTransfer(NodeId(2L), NodeId(20L))
    private val plan = FolderMergePlan(
        transfers = listOf(firstTransfer, secondTransfer),
        collisions = emptyList(),
        mergedSourceFolders = listOf(NodeId(100L)),
    )

    @BeforeAll
    fun setUp() {
        underTest = MergeCollidedFolderUseCase(
            nodeRepository = nodeRepository,
            moveNodeUseCase = moveNodeUseCase,
            accountRepository = accountRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(nodeRepository, moveNodeUseCase, accountRepository)
    }

    @Test
    fun `test that invoke copies each transfer to its destination parent when type is copy`() =
        runTest {
            whenever(nodeRepository.copyNode(any<NodeId>(), any(), anyOrNull()))
                .thenReturn(NodeId(99L))

            val result = underTest(plan, NodeNameCollisionType.COPY)

            verify(nodeRepository).copyNode(NodeId(1L), NodeId(10L), null)
            verify(nodeRepository).copyNode(NodeId(2L), NodeId(20L), null)
            assertThat(result).isInstanceOf(MoveRequestResult.Copy::class.java)
            assertThat(result.count).isEqualTo(2)
            assertThat(result.errorCount).isEqualTo(0)
            verifyNoInteractions(moveNodeUseCase)
        }

    @Test
    fun `test that invoke moves each transfer to its destination parent when type is move`() =
        runTest {
            whenever(moveNodeUseCase(any(), any(), anyOrNull())).thenReturn(NodeId(99L))

            val result = underTest(plan, NodeNameCollisionType.MOVE)

            verify(moveNodeUseCase).invoke(NodeId(1L), NodeId(10L), null)
            verify(moveNodeUseCase).invoke(NodeId(2L), NodeId(20L), null)
            assertThat(result).isInstanceOf(MoveRequestResult.GeneralMovement::class.java)
            assertThat(result.count).isEqualTo(2)
            assertThat(result.errorCount).isEqualTo(0)
            verify(nodeRepository, never()).copyNode(any<NodeId>(), any(), anyOrNull())
        }

    @Test
    fun `test that invoke counts failed copies when some copies fail`() = runTest {
        whenever(nodeRepository.copyNode(NodeId(1L), NodeId(10L), null)).thenReturn(NodeId(99L))
        whenever(nodeRepository.copyNode(NodeId(2L), NodeId(20L), null))
            .thenAnswer { throw RuntimeException() }

        val result = underTest(plan, NodeNameCollisionType.COPY)

        assertThat(result.count).isEqualTo(2)
        assertThat(result.errorCount).isEqualTo(1)
    }

    @Test
    fun `test that invoke counts failed moves when some moves fail`() = runTest {
        whenever(moveNodeUseCase(NodeId(1L), NodeId(10L), null)).thenReturn(NodeId(99L))
        whenever(moveNodeUseCase(NodeId(2L), NodeId(20L), null))
            .thenAnswer { throw RuntimeException() }

        val result = underTest(plan, NodeNameCollisionType.MOVE)

        assertThat(result.count).isEqualTo(2)
        assertThat(result.errorCount).isEqualTo(1)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("provideBatchStoppingExceptions")
    fun `test that invoke throws the failure when a copy fails with a batch stopping error`(
        exception: Throwable,
    ) = runTest {
        whenever(nodeRepository.copyNode(any<NodeId>(), any(), anyOrNull()))
            .thenAnswer { throw exception }

        assertThrows<Throwable> { underTest(plan, NodeNameCollisionType.COPY) }
            .also { assertThat(it).isInstanceOf(exception::class.java) }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("provideBatchStoppingExceptions")
    fun `test that invoke throws the failure when a move fails with a batch stopping error`(
        exception: Throwable,
    ) = runTest {
        whenever(moveNodeUseCase(any(), any(), anyOrNull())).thenAnswer { throw exception }

        assertThrows<Throwable> { underTest(plan, NodeNameCollisionType.MOVE) }
            .also { assertThat(it).isInstanceOf(exception::class.java) }
    }

    @ParameterizedTest(name = "type {0}")
    @EnumSource(value = NodeNameCollisionType::class, names = ["COPY", "MOVE"])
    fun `test that invoke throws CancellationException when a transfer is cancelled`(
        type: NodeNameCollisionType,
    ) = runTest {
        whenever(nodeRepository.copyNode(any<NodeId>(), any(), anyOrNull()))
            .thenAnswer { throw CancellationException() }
        whenever(moveNodeUseCase(any(), any(), anyOrNull()))
            .thenAnswer { throw CancellationException() }

        assertThrows<CancellationException> { underTest(plan, type) }
        verifyNoInteractions(accountRepository)
    }

    private fun provideBatchStoppingExceptions() = listOf(
        QuotaExceededMegaException(1, ""),
        NotEnoughQuotaMegaException(1, ""),
        ForeignNodeException(),
    )

    @Test
    fun `test that invoke resets the account details time stamp when at least one copy succeeds`() =
        runTest {
            whenever(nodeRepository.copyNode(NodeId(1L), NodeId(10L), null))
                .thenAnswer { throw RuntimeException() }
            whenever(nodeRepository.copyNode(NodeId(2L), NodeId(20L), null))
                .thenReturn(NodeId(99L))

            underTest(plan, NodeNameCollisionType.COPY)

            verify(accountRepository).resetAccountDetailsTimeStamp()
        }

    @Test
    fun `test that invoke does not reset the account details time stamp when every copy fails`() =
        runTest {
            whenever(nodeRepository.copyNode(any<NodeId>(), any(), anyOrNull()))
                .thenAnswer { throw RuntimeException() }

            underTest(plan, NodeNameCollisionType.COPY)

            verify(accountRepository, never()).resetAccountDetailsTimeStamp()
        }

    @Test
    fun `test that invoke does not reset the account details time stamp when type is move`() =
        runTest {
            whenever(moveNodeUseCase(any(), any(), anyOrNull())).thenReturn(NodeId(99L))

            underTest(plan, NodeNameCollisionType.MOVE)

            verifyNoInteractions(accountRepository)
        }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = NodeNameCollisionType::class, names = ["COPY", "MOVE"])
    fun `test that invoke returns a zero count result when the plan has no transfers`(
        type: NodeNameCollisionType,
    ) = runTest {
        val result = underTest(plan.copy(transfers = emptyList()), type)

        assertThat(result.count).isEqualTo(0)
        assertThat(result.errorCount).isEqualTo(0)
        verifyNoInteractions(nodeRepository, moveNodeUseCase, accountRepository)
    }

    @Test
    fun `test that invoke throws IllegalArgumentException when type is restore`() = runTest {
        assertThrows<IllegalArgumentException> {
            underTest(plan, NodeNameCollisionType.RESTORE)
        }
        verifyNoInteractions(nodeRepository, moveNodeUseCase, accountRepository)
    }
}
