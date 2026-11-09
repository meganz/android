package mega.privacy.android.feature.sync.ui.progress.item

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.surface.BoxSurface
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.sync.domain.entity.StallIssueType
import mega.privacy.android.feature.sync.domain.entity.StalledIssueResolutionAction
import mega.privacy.android.feature.sync.domain.entity.StalledIssueResolutionActionType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay
import mega.privacy.android.feature.sync.ui.model.SolvedIssueUiItem
import mega.privacy.android.feature.sync.ui.model.StalledIssueDetailedInfo
import mega.privacy.android.feature.sync.ui.model.StalledIssueUiItem
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemIssuesBody
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.original.core.ui.preview.CombinedTextAndThemePreviews

class SyncItemIssuesContentScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemIssuesContentBothSections() {
        IssuesContent(needsAttention = needsAttentionRows, resolved = resolvedRows)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemIssuesContentOnlyNeedsAttention() {
        IssuesContent(needsAttention = needsAttentionRows)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemIssuesContentOnlyResolved() {
        IssuesContent(resolved = resolvedRows)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemIssuesContentEmpty() {
        IssuesContent(body = SyncItemIssuesBody.Empty)
    }

    @PreviewTest
    @CombinedTextAndThemePreviews
    @Composable
    fun SyncItemIssuesContentLargeFontAndFrench() {
        IssuesContent(needsAttention = longNeedsAttentionRows, resolved = longResolvedRows)
    }
}

@Composable
private fun IssuesContent(
    body: SyncItemIssuesBody = SyncItemIssuesBody.Issues(persistentListOf(), persistentListOf()),
    needsAttention: ImmutableList<StalledIssueUiItem> = persistentListOf(),
    resolved: ImmutableList<SolvedIssueUiItem> = persistentListOf(),
) {
    AndroidThemeForPreviews {
        BoxSurface(
            surfaceColor = SurfaceColor.PageBackground,
            modifier = Modifier.fillMaxSize(),
        ) {
            SyncItemIssuesContent(
                body = body,
                needsAttention = needsAttention,
                resolved = resolved,
                onAction = {},
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private fun stalled(
    id: String,
    name: String,
    reason: String,
    hasActions: Boolean = true,
    path: String = "",
) = StalledIssueUiItem(
    id = id,
    syncId = 1L,
    nodeIds = emptyList(),
    localPaths = emptyList(),
    issueType = StallIssueType.LocalAndRemoteChangedSinceLastSyncedStateUserMustChoose,
    conflictName = reason,
    nodeNames = emptyList(),
    displayedName = name,
    displayedPath = path,
    icon = IconPackR.drawable.ic_image_medium_solid,
    detailedInfo = StalledIssueDetailedInfo("", ""),
    actions = if (hasActions) {
        listOf(
            StalledIssueResolutionAction(
                actionName = "Choose the local file",
                resolutionActionType = StalledIssueResolutionActionType.CHOOSE_LOCAL_FILE,
            )
        )
    } else {
        emptyList()
    },
)

private fun solved(
    id: Int,
    name: String,
    outcome: String,
    day: SyncCompletedDay?,
    path: String = "",
) =
    SolvedIssueUiItem(
        nodeIds = emptyList(),
        nodeNames = listOf(name),
        localPaths = listOf(path),
        resolutionExplanation = outcome,
        icon = IconPackR.drawable.ic_pdf_medium_solid,
        id = id,
        day = day,
    )

private val needsAttentionRows = persistentListOf(
    stalled("1", "IMG_2041.jpg", "Local and remote changes conflict", path = "/Camera/2026"),
    stalled(
        "2",
        "Summer holidays in the mountains with the whole family 2026 final edit.jpg",
        "File names are too similar",
        path = "/Photos/Holidays",
    ),
    stalled("3", "notes.txt", "Can't read the file", hasActions = false),
)

private val resolvedRows = persistentListOf(
    solved(1, "Invoice.pdf", "Choose the file stored in MEGA", SyncCompletedDay.Today, "/Work/2026"),
    solved(2, "Report.pdf", "Rename all items", SyncCompletedDay.Yesterday, "/Work/Reports"),
    solved(3, "Plan.pdf", "Choose the local file", SyncCompletedDay.Date(20444L)),
    solved(4, "Old.pdf", "Choose the last modified file", null),
)

private val longNeedsAttentionRows = persistentListOf(
    stalled(
        "1",
        "Summer holidays in the mountains with the whole family 2026 final edit.jpg",
        "Local and remote changes conflict and the app cannot decide which file to keep",
        path = "/Family archive/Photos 2026/Summer holidays/Mountains/Day three/Edited",
    ),
)

private val longResolvedRows = persistentListOf(
    solved(
        1,
        "Quarterly report draft.pdf",
        "Merge folders and rename files",
        SyncCompletedDay.Yesterday,
        "/Work/Finance/Reports/Quarterly",
    ),
)
