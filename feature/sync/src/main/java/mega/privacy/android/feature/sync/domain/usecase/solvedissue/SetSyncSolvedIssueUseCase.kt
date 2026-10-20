package mega.privacy.android.feature.sync.domain.usecase.solvedissue

import mega.privacy.android.domain.qualifier.SystemTime
import mega.privacy.android.feature.sync.domain.entity.SolvedIssue
import mega.privacy.android.feature.sync.domain.repository.SyncSolvedIssuesRepository
import javax.inject.Inject

/**
 * Stores a solved stalled issue and stamps the time it was solved.
 * The clock is read here, once per call, so the stored time is the time of the insert.
 */
internal class SetSyncSolvedIssueUseCase @Inject constructor(
    private val syncSolvedIssuesRepository: SyncSolvedIssuesRepository,
    @SystemTime private val currentTimeProvider: () -> Long,
) {

    suspend operator fun invoke(solvedIssue: SolvedIssue) {
        syncSolvedIssuesRepository.insertSolvedIssues(
            solvedIssue.copy(solvedAt = currentTimeProvider())
        )
    }
}
