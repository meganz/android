package mega.privacy.android.feature.sync.ui.synclist.stalledissues

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.feature.sync.domain.entity.StallIssueType
import mega.privacy.android.feature.sync.domain.entity.StalledIssueResolutionAction
import mega.privacy.android.feature.sync.domain.entity.StalledIssueResolutionActionType
import mega.privacy.android.feature.sync.ui.model.StalledIssueDetailedInfo
import mega.privacy.android.feature.sync.ui.model.StalledIssueUiItem
import org.junit.jupiter.api.Test

internal class SyncStalledIssuesStateTest {

    private val renameAction = StalledIssueResolutionAction(
        actionName = "Rename all items",
        resolutionActionType = StalledIssueResolutionActionType.RENAME_ALL_ITEMS,
    )

    private val mergeAction = StalledIssueResolutionAction(
        actionName = "Merge folders",
        resolutionActionType = StalledIssueResolutionActionType.MERGE_FOLDERS,
    )

    private val chooseLocalAction = StalledIssueResolutionAction(
        actionName = "Choose local file",
        resolutionActionType = StalledIssueResolutionActionType.CHOOSE_LOCAL_FILE,
    )

    private val folderClash = uiItem(
        id = "1_1_0",
        issueType = StallIssueType.NamesWouldClashWhenSynced,
        actions = listOf(renameAction, mergeAction),
    )

    private val fileClash = uiItem(
        id = "1_2_0",
        issueType = StallIssueType.NamesWouldClashWhenSynced,
        actions = listOf(renameAction),
    )

    private val changedSinceLastSynced = uiItem(
        id = "1_3_0",
        issueType = StallIssueType.LocalAndRemoteChangedSinceLastSyncedStateUserMustChoose,
        actions = listOf(chooseLocalAction),
    )

    private val previouslyNotSynced = uiItem(
        id = "1_4_0",
        issueType = StallIssueType.LocalAndRemotePreviouslyNotSyncedDifferUserMustChoose,
        actions = listOf(chooseLocalAction),
    )

    @Test
    fun `test that issuesResolvableWith returns only the issues of the same type`() {
        val underTest = SyncStalledIssuesState(
            stalledIssues = listOf(folderClash, fileClash, changedSinceLastSynced),
        )

        assertThat(
            underTest.issuesResolvableWith(fileClash, StalledIssueResolutionActionType.RENAME_ALL_ITEMS)
        ).containsExactly(folderClash, fileClash)
    }

    @Test
    fun `test that issuesResolvableWith excludes another type when both types offer the action`() {
        val underTest = SyncStalledIssuesState(
            stalledIssues = listOf(changedSinceLastSynced, previouslyNotSynced),
        )

        assertThat(
            underTest.issuesResolvableWith(
                changedSinceLastSynced,
                StalledIssueResolutionActionType.CHOOSE_LOCAL_FILE,
            )
        ).containsExactly(changedSinceLastSynced)
    }

    @Test
    fun `test that issuesResolvableWith excludes an issue of the same type when it does not offer the action`() {
        val underTest = SyncStalledIssuesState(stalledIssues = listOf(folderClash, fileClash))

        assertThat(
            underTest.issuesResolvableWith(folderClash, StalledIssueResolutionActionType.MERGE_FOLDERS)
        ).containsExactly(folderClash)
    }

    @Test
    fun `test that issuesResolvableWith returns the issue itself when it is the only match`() {
        val underTest = SyncStalledIssuesState(stalledIssues = listOf(fileClash))

        assertThat(
            underTest.issuesResolvableWith(fileClash, StalledIssueResolutionActionType.RENAME_ALL_ITEMS)
        ).containsExactly(fileClash)
    }

    private fun uiItem(
        id: String,
        issueType: StallIssueType,
        actions: List<StalledIssueResolutionAction>,
    ) = StalledIssueUiItem(
        id = id,
        syncId = 1L,
        nodeIds = listOf(NodeId(1L)),
        localPaths = listOf("/storage/emulated/0/DCIM"),
        issueType = issueType,
        conflictName = "Camera",
        nodeNames = listOf("Camera"),
        displayedName = "Camera",
        displayedPath = "/storage/emulated/0/DCIM",
        icon = 0,
        detailedInfo = StalledIssueDetailedInfo("", ""),
        actions = actions,
    )
}
