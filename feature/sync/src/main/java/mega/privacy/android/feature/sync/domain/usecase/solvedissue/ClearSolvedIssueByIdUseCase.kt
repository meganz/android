package mega.privacy.android.feature.sync.domain.usecase.solvedissue

import mega.privacy.android.feature.sync.domain.repository.SyncSolvedIssuesRepository
import javax.inject.Inject

/**
 * Removes one solved issue by the id of its row.
 *
 * An id that no row has changes nothing. A failure of the repository propagates to the caller.
 */
internal class ClearSolvedIssueByIdUseCase @Inject constructor(
    private val syncSolvedIssuesRepository: SyncSolvedIssuesRepository,
) {

    /** @param id [mega.privacy.android.feature.sync.domain.entity.SolvedIssue.id] of the row */
    suspend operator fun invoke(id: Int) {
        syncSolvedIssuesRepository.removeById(id)
    }
}
