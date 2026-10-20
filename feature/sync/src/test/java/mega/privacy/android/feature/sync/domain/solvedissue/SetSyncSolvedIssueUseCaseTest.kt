package mega.privacy.android.feature.sync.domain.solvedissue

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.feature.sync.domain.entity.SolvedIssue
import mega.privacy.android.feature.sync.domain.repository.SyncSolvedIssuesRepository
import mega.privacy.android.feature.sync.domain.usecase.solvedissue.SetSyncSolvedIssueUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SetSyncSolvedIssueUseCaseTest {

    private val syncSolvedIssuesRepository: SyncSolvedIssuesRepository = mock()
    private var now = 0L
    private val underTest = SetSyncSolvedIssueUseCase(
        syncSolvedIssuesRepository = syncSolvedIssuesRepository,
        currentTimeProvider = { now },
    )

    private val solvedIssue = SolvedIssue(
        syncId = 11L,
        nodeIds = listOf(NodeId(1L), NodeId(2L)),
        localPaths = listOf("/storage/Documents/a.txt", "/storage/Documents/b.txt"),
        resolutionExplanation = "Kept the file in MEGA",
        id = 5,
    )

    @BeforeEach
    fun resetMocks() {
        reset(syncSolvedIssuesRepository)
        now = 0L
    }

    @Test
    fun `test that invoke inserts the solved issue with the time read from the clock`() = runTest {
        now = 1_700_000_000_000L

        underTest(solvedIssue)

        verify(syncSolvedIssuesRepository).insertSolvedIssues(
            solvedIssue.copy(solvedAt = 1_700_000_000_000L)
        )
    }

    @Test
    fun `test that invoke keeps every other field of the solved issue when it stamps the time`() =
        runTest {
            now = 1_700_000_000_000L

            underTest(solvedIssue)

            verify(syncSolvedIssuesRepository).insertSolvedIssues(
                SolvedIssue(
                    syncId = 11L,
                    nodeIds = listOf(NodeId(1L), NodeId(2L)),
                    localPaths = listOf("/storage/Documents/a.txt", "/storage/Documents/b.txt"),
                    resolutionExplanation = "Kept the file in MEGA",
                    id = 5,
                    solvedAt = 1_700_000_000_000L,
                )
            )
        }

    @Test
    fun `test that invoke replaces a solved time already set on the solved issue`() = runTest {
        now = 1_700_000_000_000L

        underTest(solvedIssue.copy(solvedAt = 42L))

        verify(syncSolvedIssuesRepository).insertSolvedIssues(
            solvedIssue.copy(solvedAt = 1_700_000_000_000L)
        )
    }
}
