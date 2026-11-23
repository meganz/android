package mega.privacy.android.feature.sync.ui.progress.item

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.usecase.GetNodePathByIdUseCase
import mega.privacy.android.domain.usecase.node.GetNodeByHandleUseCase
import mega.privacy.android.feature.sync.domain.entity.SolvedIssue
import mega.privacy.android.feature.sync.domain.usecase.solvedissue.MonitorSyncSolvedIssuesBySyncUseCase
import mega.privacy.android.feature.sync.ui.mapper.solvedissue.SolvedIssueItemMapper
import mega.privacy.android.feature.sync.ui.model.SolvedIssueUiItem
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemSolvedIssuesUiState
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import java.time.ZoneId

@ExtendWith(CoroutineMainDispatcherExtension::class)
internal class SyncItemSolvedIssuesViewModelTest {

    private lateinit var underTest: SyncItemSolvedIssuesViewModel

    private val monitorSyncSolvedIssuesBySyncUseCase = mock<MonitorSyncSolvedIssuesBySyncUseCase>()
    private val getNodeByHandleUseCase = mock<GetNodeByHandleUseCase>()
    private val getNodePathByIdUseCase = mock<GetNodePathByIdUseCase>()
    private val solvedIssueItemMapper = mock<SolvedIssueItemMapper>()

    @BeforeEach
    fun setUp() {
        solvedIssueItemMapper.stub {
            on { invoke(any(), any(), any(), anyOrNull()) } doAnswer { invocation ->
                uiItem(invocation.getArgument<SolvedIssue>(0).id)
            }
        }
        underTest = SyncItemSolvedIssuesViewModel(
            syncId = SYNC_ID,
            monitorSyncSolvedIssuesBySyncUseCase = monitorSyncSolvedIssuesBySyncUseCase,
            getNodeByHandleUseCase = getNodeByHandleUseCase,
            getNodePathByIdUseCase = getNodePathByIdUseCase,
            solvedIssueItemMapper = solvedIssueItemMapper,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(
            monitorSyncSolvedIssuesBySyncUseCase,
            getNodeByHandleUseCase,
            getNodePathByIdUseCase,
            solvedIssueItemMapper,
        )
    }

    @Test
    fun `test that the initial state is Loading`() = runTest {
        assertThat(underTest.uiState.value).isEqualTo(SyncItemSolvedIssuesUiState.Loading)
    }

    @Test
    fun `test that the state is Data with the mapped rows in the order of the use case when it emits`() =
        runTest {
            stubSolvedIssues(listOf(solvedIssue(id = 2), solvedIssue(id = 1)))

            underTest.uiState.test {
                val actual = awaitDataState()

                assertThat(actual.items.map { it.id }).containsExactly(2, 1).inOrder()
            }
        }

    @Test
    fun `test that the use case is called with the sync id and the global monitor is never used`() =
        runTest {
            stubSolvedIssues(listOf(solvedIssue(id = 1)))

            underTest.uiState.test {
                awaitDataState()
            }

            verify(monitorSyncSolvedIssuesBySyncUseCase).invoke(SYNC_ID)
        }

    @Test
    fun `test that rows without an id are skipped`() = runTest {
        val withoutId = solvedIssue(id = null)
        stubSolvedIssues(listOf(withoutId, solvedIssue(id = 3)))

        underTest.uiState.test {
            val actual = awaitDataState()

            assertThat(actual.items.map { it.id }).containsExactly(3)
        }
        verify(solvedIssueItemMapper, never()).invoke(eq(withoutId), any(), any(), anyOrNull())
    }

    @Test
    fun `test that the mapper gets the nodes found by the node ids and skips a failing lookup`() =
        runTest {
            val node = mock<FolderNode>()
            val issue = solvedIssue(id = 4, nodeIds = listOf(NodeId(10L), NodeId(20L)))
            getNodeByHandleUseCase.stub {
                on { invoke(eq(10L), any()) } doReturn node
                on { invoke(eq(20L), any()) } doThrow RuntimeException("lookup failed")
            }
            stubSolvedIssues(listOf(issue))

            underTest.uiState.test {
                val actual = awaitDataState()

                assertThat(actual.items.map { it.id }).containsExactly(4)
            }
            verify(solvedIssueItemMapper).invoke(
                eq(issue),
                eq(listOf(node)),
                eq(ZoneId.systemDefault()),
                anyOrNull(),
            )
        }

    @Test
    fun `test that the mapper gets the cloud path of the first node`() = runTest {
        val issue = solvedIssue(id = 5, nodeIds = listOf(NodeId(10L), NodeId(20L)))
        getNodePathByIdUseCase.stub {
            onBlocking { invoke(NodeId(10L)) } doReturn "/SPQA_SyncA/photo5.jpg"
        }
        stubSolvedIssues(listOf(issue))

        underTest.uiState.test { awaitDataState() }

        verify(solvedIssueItemMapper)
            .invoke(eq(issue), any(), any(), eq("/SPQA_SyncA/photo5.jpg"))
    }

    @Test
    fun `test that the mapper gets no cloud path when the path lookup fails`() = runTest {
        val issue = solvedIssue(id = 6, nodeIds = listOf(NodeId(10L)))
        getNodePathByIdUseCase.stub {
            onBlocking { invoke(NodeId(10L)) } doThrow RuntimeException("lookup failed")
        }
        stubSolvedIssues(listOf(issue))

        underTest.uiState.test {
            assertThat(awaitDataState().items.map { it.id }).containsExactly(6)
        }

        verify(solvedIssueItemMapper).invoke(eq(issue), any(), any(), eq(null))
    }

    private fun stubSolvedIssues(issues: List<SolvedIssue>) {
        monitorSyncSolvedIssuesBySyncUseCase.stub {
            on { invoke(SYNC_ID) } doReturn flow {
                emit(issues)
                awaitCancellation()
            }
        }
    }

    private fun solvedIssue(id: Int?, nodeIds: List<NodeId> = emptyList()) = SolvedIssue(
        syncId = SYNC_ID,
        nodeIds = nodeIds,
        localPaths = listOf("/storage/emulated/0/DCIM/photo$id.jpg"),
        resolutionExplanation = "RENAME_ALL_ITEMS",
        id = id,
        solvedAt = 1_000L,
    )

    private fun uiItem(id: Int?) = SolvedIssueUiItem(
        nodeIds = emptyList(),
        nodeNames = emptyList(),
        localPaths = listOf("photo$id.jpg"),
        resolutionExplanation = "Rename all items",
        icon = 0,
        id = id,
    )

    private suspend fun ReceiveTurbine<SyncItemSolvedIssuesUiState>.awaitDataState(): SyncItemSolvedIssuesUiState.Data {
        var item = awaitItem()
        while (item !is SyncItemSolvedIssuesUiState.Data) {
            item = awaitItem()
        }
        return item
    }

    private companion object {
        const val SYNC_ID = 42L
    }
}
