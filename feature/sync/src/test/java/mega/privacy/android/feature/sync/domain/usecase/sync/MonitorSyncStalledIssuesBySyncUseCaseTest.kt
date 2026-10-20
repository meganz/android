package mega.privacy.android.feature.sync.domain.usecase.sync

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.feature.sync.domain.entity.StallIssueType
import mega.privacy.android.feature.sync.domain.entity.StalledIssue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class MonitorSyncStalledIssuesBySyncUseCaseTest {

    private val monitorSyncStalledIssuesUseCase = mock<MonitorSyncStalledIssuesUseCase>()

    private lateinit var underTest: MonitorSyncStalledIssuesBySyncUseCase

    private val a1 = stalledIssue(id = "a1", syncId = 1L)
    private val a2 = stalledIssue(id = "a2", syncId = 1L)
    private val a3 = stalledIssue(id = "a3", syncId = 1L)
    private val b1 = stalledIssue(id = "b1", syncId = 2L)
    private val b2 = stalledIssue(id = "b2", syncId = 2L)
    private val u1 = stalledIssue(id = "u1", syncId = -1L)

    @BeforeAll
    fun setUp() {
        underTest = MonitorSyncStalledIssuesBySyncUseCase(monitorSyncStalledIssuesUseCase)
    }

    @BeforeEach
    fun resetMocks() {
        reset(monitorSyncStalledIssuesUseCase)
    }

    @Test
    fun `test that invoke emits only the issues of the sync`() = runTest {
        stubGlobalIssues(listOf(a1, b1, a2, b2))

        underTest(1L).test {
            assertThat(awaitItem()).containsExactly(a1, a2).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke keeps the order of the global list`() = runTest {
        stubGlobalIssues(listOf(a3, b1, a1, a2))

        underTest(1L).test {
            assertThat(awaitItem()).containsExactly(a3, a1, a2).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke emits an empty list for a sync without issues`() = runTest {
        stubGlobalIssues(listOf(a1, b1))

        underTest(3L).test {
            assertThat(awaitItem()).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke leaves out an issue that has no sync`() = runTest {
        stubGlobalIssues(listOf(u1, a1))

        underTest(1L).test {
            assertThat(awaitItem()).containsExactly(a1)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke does not emit again when the global list repeats unchanged`() = runTest {
        stubGlobalIssues(
            listOf(a1, b1),
            listOf(a1, b1),
            listOf(a1, a2, b1),
        )

        underTest(1L).test {
            assertThat(awaitItem()).containsExactly(a1)
            assertThat(awaitItem()).containsExactly(a1, a2).inOrder()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke does not emit again when only the issues of other syncs change`() =
        runTest {
            stubGlobalIssues(
                listOf(a1, b1),
                listOf(a1, b2),
                listOf(a1, a2, b2),
            )

            underTest(1L).test {
                assertThat(awaitItem()).containsExactly(a1)
                assertThat(awaitItem()).containsExactly(a1, a2).inOrder()
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that invoke emits the new list when an issue of the sync is removed`() = runTest {
        stubGlobalIssues(
            listOf(a1, a2, b1),
            listOf(a2, b1),
            listOf(b1),
        )

        underTest(1L).test {
            assertThat(awaitItem()).containsExactly(a1, a2).inOrder()
            assertThat(awaitItem()).containsExactly(a2)
            assertThat(awaitItem()).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun stubGlobalIssues(vararg emissions: List<StalledIssue>) {
        whenever(monitorSyncStalledIssuesUseCase()).thenReturn(
            flow {
                emissions.forEach { emit(it) }
                awaitCancellation()
            }
        )
    }

    private fun stalledIssue(id: String, syncId: Long) = StalledIssue(
        id = id,
        syncId = syncId,
        nodeIds = emptyList(),
        localPaths = emptyList(),
        issueType = StallIssueType.DownloadIssue,
        conflictName = "",
        nodeNames = emptyList(),
    )
}
