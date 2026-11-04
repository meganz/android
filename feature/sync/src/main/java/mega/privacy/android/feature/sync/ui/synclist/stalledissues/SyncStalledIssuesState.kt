package mega.privacy.android.feature.sync.ui.synclist.stalledissues

import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.privacy.android.feature.sync.domain.entity.StalledIssueResolutionActionType
import mega.privacy.android.feature.sync.ui.model.StalledIssueDetailedInfo
import mega.privacy.android.feature.sync.ui.model.StalledIssueUiItem

internal data class SyncStalledIssuesState(
    val stalledIssues: List<StalledIssueUiItem>,
    val stalledIssueDetailedInfo: StalledIssueDetailedInfo? = null,
    val snackbarMessageContent: StateEventWithContent<Int> = consumed(),
) {
    /**
     * The issues that [actionType] can resolve together with [issue]. Each one must have the same
     * type as [issue] and offer [actionType], because an issue that does not offer the action
     * cannot be resolved with it.
     */
    fun issuesResolvableWith(
        issue: StalledIssueUiItem,
        actionType: StalledIssueResolutionActionType,
    ) = stalledIssues.filter { candidate ->
        candidate.issueType == issue.issueType &&
            candidate.actions.any { it.resolutionActionType == actionType }
    }
}
