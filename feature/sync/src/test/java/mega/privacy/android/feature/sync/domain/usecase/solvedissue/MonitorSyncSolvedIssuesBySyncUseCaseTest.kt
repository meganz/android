package mega.privacy.android.feature.sync.domain.usecase.solvedissue

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.feature.sync.domain.entity.SolvedIssue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class MonitorSyncSolvedIssuesBySyncUseCaseTest {

    private val monitorSyncSolvedIssuesUseCase = mock<MonitorSyncSolvedIssuesUseCase>()

    private lateinit var underTest: MonitorSyncSolvedIssuesBySyncUseCase

    // The ids are not in time order, so a sort by id differs from a sort by time.
    private val a1 = solvedIssue(id = 3, syncId = 1L, solvedAt = 1_000L)
    private val a2 = solvedIssue(id = 1, syncId = 1L, solvedAt = 2_000L)
    private val t2 = solvedIssue(id = 4, syncId = 1L, solvedAt = 2_000L)
    private val a3 = solvedIssue(id = 2, syncId = 1L, solvedAt = 3_000L)
    private val o1 = solvedIssue(id = 5, syncId = 1L, solvedAt = 0L)
    private val o2 = solvedIssue(id = 6, syncId = 1L, solvedAt = 0L)
    private val b1 = solvedIssue(id = 7, syncId = 2L, solvedAt = 1_500L)
    private val b2 = solvedIssue(id = 8, syncId = 2L, solvedAt = 2_500L)
    private val u1 = solvedIssue(id = 9, syncId = -1L, solvedAt = 9_000L)

    @BeforeAll
    fun setUp() {
        underTest = MonitorSyncSolvedIssuesBySyncUseCase(monitorSyncSolvedIssuesUseCase)
    }

    @BeforeEach
    fun resetMocks() {
        reset(monitorSyncSolvedIssuesUseCase)
    }

    @Test
    fun `test that invoke emits only the solved issues of the sync`() = runTest {
        stubGlobalSolvedIssues(listOf(a2, b2, a1, b1))

        underTest(1L).test {
            assertThat(awaitItem()).containsExactly(a2, a1).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke emits the newest solved issue first`() = runTest {
        stubGlobalSolvedIssues(listOf(a1, a3, a2))

        underTest(1L).test {
            assertThat(awaitItem()).containsExactly(a3, a2, a1).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke keeps the stored order of solved issues solved at the same time`() =
        runTest {
            stubGlobalSolvedIssues(listOf(a2, t2), listOf(t2, a2))

            underTest(1L).test {
                assertThat(awaitItem()).containsExactly(a2, t2).inOrder()
                assertThat(awaitItem()).containsExactly(t2, a2).inOrder()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that invoke puts solved issues without a time after the timed ones`() = runTest {
        stubGlobalSolvedIssues(listOf(o1, a1, o2, a3))

        underTest(1L).test {
            assertThat(awaitItem()).containsExactly(a3, a1, o1, o2).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke keeps the stored order of solved issues without a time`() = runTest {
        stubGlobalSolvedIssues(listOf(o2, o1))

        underTest(1L).test {
            assertThat(awaitItem()).containsExactly(o2, o1).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke emits an empty list for a sync without solved issues`() = runTest {
        stubGlobalSolvedIssues(listOf(a1, b1))

        underTest(3L).test {
            assertThat(awaitItem()).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke leaves out a solved issue that belongs to no sync`() = runTest {
        stubGlobalSolvedIssues(listOf(u1, a1))

        underTest(1L).test {
            assertThat(awaitItem()).containsExactly(a1)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke does not emit again when the solved issues repeat unchanged`() =
        runTest {
            stubGlobalSolvedIssues(listOf(a1, b1), listOf(a1, b1), listOf(a1, a2, b1))

            underTest(1L).test {
                assertThat(awaitItem()).containsExactly(a1)
                assertThat(awaitItem()).containsExactly(a2, a1).inOrder()
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that invoke does not emit again when only the solved issues of other syncs change`() =
        runTest {
            stubGlobalSolvedIssues(listOf(a1, b1), listOf(a1, b1, b2), listOf(a1, a2, b2))

            underTest(1L).test {
                assertThat(awaitItem()).containsExactly(a1)
                assertThat(awaitItem()).containsExactly(a2, a1).inOrder()
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that invoke does not emit again when the stored order changes but the sorted result stays`() =
        runTest {
            stubGlobalSolvedIssues(listOf(a1, a2), listOf(a2, a1))

            underTest(1L).test {
                assertThat(awaitItem()).containsExactly(a2, a1).inOrder()
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that invoke emits the new list when a solved issue of the sync is cleared`() =
        runTest {
            stubGlobalSolvedIssues(listOf(a1, a2, b1), listOf(a1, b1), listOf(b1))

            underTest(1L).test {
                assertThat(awaitItem()).containsExactly(a2, a1).inOrder()
                assertThat(awaitItem()).containsExactly(a1)
                assertThat(awaitItem()).isEmpty()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that invoke puts a newly solved issue first`() = runTest {
        stubGlobalSolvedIssues(listOf(a1, a2), listOf(a1, a2, a3))

        underTest(1L).test {
            assertThat(awaitItem()).containsExactly(a2, a1).inOrder()
            assertThat(awaitItem()).containsExactly(a3, a2, a1).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun stubGlobalSolvedIssues(vararg emissions: List<SolvedIssue>) {
        whenever(monitorSyncSolvedIssuesUseCase()).thenReturn(
            flow {
                emissions.forEach { emit(it) }
                awaitCancellation()
            }
        )
    }

    private fun solvedIssue(id: Int, syncId: Long, solvedAt: Long) = SolvedIssue(
        id = id,
        syncId = syncId,
        nodeIds = emptyList(),
        localPaths = emptyList(),
        resolutionExplanation = "RENAME_ALL_ITEMS",
        solvedAt = solvedAt,
    )
}
