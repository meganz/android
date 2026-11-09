package mega.privacy.android.feature.sync.ui.progress.item

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import mega.android.core.ui.components.list.SecondaryHeaderListItem
import mega.android.core.ui.components.state.EmptyStateView
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.feature.sync.R
import mega.privacy.android.feature.sync.ui.model.SolvedIssueUiItem
import mega.privacy.android.feature.sync.ui.model.StalledIssueUiItem
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemIssuesBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressAction
import mega.privacy.android.feature.sync.ui.views.SwipeToClearRow
import mega.privacy.android.feature.sync.ui.views.SyncIssueRow
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.SyncProgressResolvedIssueSwipeToClearEvent

/**
 * The Issues tab of one sync, the body of the issues slot. [body] selects Loading, Empty or the two
 * sections; the rows come from [needsAttention] and [resolved], never from [body].
 *
 * Needs-attention rows open the issue and do not swipe. Resolved rows swipe to clear.
 */
@Composable
internal fun SyncItemIssuesContent(
    body: SyncItemIssuesBody,
    needsAttention: ImmutableList<StalledIssueUiItem>,
    resolved: ImmutableList<SolvedIssueUiItem>,
    onAction: (SyncItemProgressAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        when {
            body is SyncItemIssuesBody.Empty -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(TEST_TAG_SYNC_ITEM_ISSUES_EMPTY),
            ) {
                EmptyStateView(
                    imagePainter = painterResource(noIssuesImage),
                    title = stringResource(R.string.sync_stalled_issues_empty_message),
                )
            }

            // The body and the two row lists come from different collectors, so [body] can be
            // Issues one frame before the rows are mapped. The skeleton is shown until then.
            body is SyncItemIssuesBody.Loading || (needsAttention.isEmpty() && resolved.isEmpty()) ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(TEST_TAG_SYNC_ITEM_ISSUES_LOADING),
                ) {
                    SyncItemLoadingSkeleton(modifier = Modifier.fillMaxSize())
                }

            else -> IssuesList(
                needsAttention = needsAttention,
                resolved = resolved,
                onAction = onAction,
            )
        }
    }
}

@Composable
private fun IssuesList(
    needsAttention: ImmutableList<StalledIssueUiItem>,
    resolved: ImmutableList<SolvedIssueUiItem>,
    onAction: (SyncItemProgressAction) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TEST_TAG_SYNC_ITEM_ISSUES_LIST),
        contentPadding = PaddingValues(bottom = 16.dp),
    ) {
        if (needsAttention.isNotEmpty()) {
            item(key = TEST_TAG_SYNC_ITEM_ISSUES_NEEDS_ATTENTION_HEADER) {
                IssuesHeader(
                    text = stringResource(sharedR.string.sync_progress_issues_needs_attention_header),
                    tag = TEST_TAG_SYNC_ITEM_ISSUES_NEEDS_ATTENTION_HEADER,
                )
            }
            items(items = needsAttention, key = { "stalled:${it.id}" }) { issue ->
                SyncIssueRow(
                    title = issue.displayedName,
                    icon = issue.icon,
                    subtitle = issue.conflictName.ifBlank { null },
                    path = issue.displayedPath,
                    onClick = if (issue.actions.isNotEmpty()) {
                        { onAction(SyncItemProgressAction.OpenIssue(issue.id)) }
                    } else {
                        null
                    },
                    modifier = Modifier
                        .animateItem()
                        .testTag(stalledIssueRowTag(issue.id)),
                )
            }
        }
        if (resolved.isNotEmpty()) {
            item(key = TEST_TAG_SYNC_ITEM_ISSUES_RESOLVED_HEADER) {
                IssuesHeader(
                    text = stringResource(sharedR.string.sync_progress_issues_resolved_header),
                    tag = TEST_TAG_SYNC_ITEM_ISSUES_RESOLVED_HEADER,
                )
            }
            itemsIndexed(
                items = resolved,
                key = { index, item -> item.id?.let { "solved:$it" } ?: "solved:index:$index" },
            ) { _, item ->
                SwipeToClearRow(
                    clearActionLabel = stringResource(sharedR.string.general_clear),
                    onClear = { item.id?.let { onAction(SyncItemProgressAction.ClearSolvedIssue(it)) } },
                    onSwipeCleared = {
                        Analytics.tracker.trackEvent(SyncProgressResolvedIssueSwipeToClearEvent)
                    },
                    modifier = Modifier.animateItem(),
                ) { clearActionModifier ->
                    SyncIssueRow(
                        title = item.nodeNames.firstOrNull() ?: item.localPaths.firstOrNull().orEmpty(),
                        icon = item.icon,
                        subtitle = resolvedSubtitle(item),
                        path = item.localPaths.firstOrNull(),
                        modifier = clearActionModifier.then(
                            item.id?.let { Modifier.testTag(solvedIssueRowTag(it)) } ?: Modifier
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun IssuesHeader(text: String, tag: String) {
    SecondaryHeaderListItem(
        text = text,
        modifier = Modifier
            .testTag(tag)
            .semantics { heading() },
        enableClick = false,
    )
}

@Composable
private fun resolvedSubtitle(item: SolvedIssueUiItem): String? {
    val outcome = item.resolutionExplanation
    val day = item.day?.let { rememberSyncDayLabel(it) }
    return when {
        outcome.isNotEmpty() && day != null ->
            stringResource(sharedR.string.sync_progress_issue_resolved_line, outcome, day)

        outcome.isNotEmpty() -> outcome
        else -> day
    }
}

internal fun stalledIssueRowTag(id: String) = "sync_item_issues:stalled_row:$id"

internal fun solvedIssueRowTag(id: Int) = "sync_item_issues:solved_row:$id"

private val noIssuesImage = IconPackR.drawable.ic_check_circle_color

internal const val TEST_TAG_SYNC_ITEM_ISSUES_LIST = "sync_item_issues:list"
internal const val TEST_TAG_SYNC_ITEM_ISSUES_LOADING = "sync_item_issues:loading"
internal const val TEST_TAG_SYNC_ITEM_ISSUES_EMPTY = "sync_item_issues:empty"
internal const val TEST_TAG_SYNC_ITEM_ISSUES_NEEDS_ATTENTION_HEADER =
    "sync_item_issues:header_needs_attention"
internal const val TEST_TAG_SYNC_ITEM_ISSUES_RESOLVED_HEADER = "sync_item_issues:header_resolved"
