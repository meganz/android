package mega.privacy.android.feature.sync.ui.progress.item

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.list.SecondaryHeaderListItem
import mega.android.core.ui.components.scrollbar.fastscroll.FastScrollLazyColumn
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStatus
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveListItem
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveTransferUiModel
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import mega.privacy.android.shared.resources.R as sharedR

/** The rows of the two sections, in list order, and the files that have no row. */
internal data class SyncActiveSections(
    val inProgress: ImmutableList<SyncActiveTransferUiModel>,
    val queued: ImmutableList<SyncActiveTransferUiModel>,
    val moreWaiting: Int,
)

/**
 * A row is in progress when its status is Starting, Transferring or Completing; every other row is
 * queued. This must stay the rule of the state's in progress count, so the headers match the rows.
 */
internal fun SyncProgressBody.Transfers.toSections(): SyncActiveSections {
    val inProgress = mutableListOf<SyncActiveTransferUiModel>()
    val queued = mutableListOf<SyncActiveTransferUiModel>()
    var moreWaiting = 0
    items.forEach { item ->
        when (item) {
            is SyncActiveListItem.Row -> if (item.model.status in IN_PROGRESS_STATUSES) {
                inProgress += item.model
            } else {
                queued += item.model
            }

            is SyncActiveListItem.MoreWaiting -> moreWaiting += item.count
        }
    }
    return SyncActiveSections(
        inProgress = inProgress.toImmutableList(),
        queued = queued.toImmutableList(),
        moreWaiting = moreWaiting,
    )
}

private val SyncActiveSections.hasInProgressSection get() = inProgress.isNotEmpty()

private val SyncActiveSections.hasQueuedSection get() = queued.isNotEmpty() || moreWaiting > 0

/**
 * The index of the first item of [visibleKeys] (top first) that stays in the same section and band,
 * or null when that item is the first visible one, because the key anchor of the LazyColumn keeps
 * it in place. The key anchor keeps the old index when the first visible row finishes, and it
 * follows the row when the row moves to another section or band.
 */
internal fun SyncActiveSections.readingAnchor(
    previous: SyncActiveSections,
    visibleKeys: List<Any>,
): Int? {
    val previousGroups = previous.groupsByKey()
    val groups = groupsByKey()
    val anchor = visibleKeys.indexOfFirst { key ->
        groups[key]?.let { it == previousGroups[key] } == true
    }
    if (anchor <= 0) return null
    return groups.keys.indexOf(visibleKeys[anchor])
}

/** Group of each item, in the order in which the LazyColumn creates the items. */
private fun SyncActiveSections.groupsByKey(): Map<Any, Any> = buildMap {
    if (hasInProgressSection) {
        put(IN_PROGRESS_HEADER_KEY, IN_PROGRESS_HEADER_KEY)
        inProgress.forEach { put(it.tag, IN_PROGRESS_HEADER_KEY to it.band) }
    }
    if (hasQueuedSection) {
        put(QUEUED_HEADER_KEY, QUEUED_HEADER_KEY)
        queued.forEach { put(it.tag, QUEUED_HEADER_KEY to it.band) }
    }
    if (moreWaiting > 0) put(MORE_WAITING_KEY, MORE_WAITING_KEY)
}

/**
 * The Active tab of one sync: an "In progress" section, a "Queued" section and a footer for the
 * files that have no row. The headers read [inProgressCount] and [queuedCount]. Stateless and with
 * no callback: a row has no control.
 */
@Composable
internal fun SyncActiveList(
    body: SyncProgressBody.Transfers,
    inProgressCount: Int,
    queuedCount: Int,
    modifier: Modifier = Modifier,
    lazyListState: LazyListState = rememberLazyListState(),
) {
    val sections = remember(body) { body.toSections() }
    val previousSections = remember { PreviousSections() }
    val previous = previousSections.value
    // The request must be made in the composition, before the new list is measured. The previous
    // sections are saved in a SideEffect, so a composition that fails does not move them.
    SideEffect { previousSections.value = sections }
    // The layout info is still the layout of the previous list, because the new list is not
    // measured yet. Reads are not observed, so a scroll does not recompose this list.
    if (previous != null && previous != sections) {
        Snapshot.withoutReadObservation {
            // At the top, the key anchor follows the old first item down, so rows added above it
            // stay off screen. A request for the current position does not reset the item
            // animations. A request cancels a scroll, so no request is made during a drag or fling.
            val isAtTop = lazyListState.firstVisibleItemIndex == 0 &&
                lazyListState.firstVisibleItemScrollOffset == 0
            if (isAtTop) {
                if (!lazyListState.isScrollInProgress) lazyListState.requestScrollToItem(0)
            } else {
                // The item animator adds a row that moved above the viewport to the visible
                // items, so the rows before the first visible index must not be read as the
                // reading position.
                val firstVisibleIndex = lazyListState.firstVisibleItemIndex
                val visibleKeys = lazyListState.layoutInfo.visibleItemsInfo
                    .filter { it.index >= firstVisibleIndex }
                    .map { it.key }
                sections.readingAnchor(previous, visibleKeys)
                    ?.let { lazyListState.requestScrollToItem(it) }
            }
        }
    }
    val isScrolled by remember(lazyListState) {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex > 0 || lazyListState.firstVisibleItemScrollOffset > 0
        }
    }
    val fileTypeIconMapper = remember { FileTypeIconMapper() }
    val inProgressHeader = stringResource(
        sharedR.string.sync_progress_in_progress_header,
        rememberFormattedCount(inProgressCount),
    )
    val queuedHeader = stringResource(
        sharedR.string.sync_progress_queued_header,
        rememberFormattedCount(queuedCount),
    )
    val moreWaitingCount = rememberFormattedCount(sections.moreWaiting)
    Box(modifier = modifier) {
        FastScrollLazyColumn(
            totalItems = body.items.size,
            modifier = Modifier
                .fillMaxSize()
                .testTag(TEST_TAG_SYNC_ACTIVE_LIST),
            state = lazyListState,
        ) {
            if (sections.hasInProgressSection) {
                item(key = IN_PROGRESS_HEADER_KEY, contentType = HEADER_CONTENT_TYPE) {
                    SectionHeader(text = inProgressHeader, tag = TEST_TAG_SYNC_ACTIVE_IN_PROGRESS_HEADER)
                }
                items(
                    items = sections.inProgress,
                    key = { it.tag },
                    contentType = { IN_PROGRESS_ROW_CONTENT_TYPE },
                ) { model ->
                    SyncActiveTransferRow(
                        model = model,
                        isInProgress = true,
                        fileTypeResId = fileTypeIconMapper(model.fileName.substringAfterLast('.', "")),
                        modifier = rowAnimation(isScrolled),
                    )
                }
            }
            if (sections.hasQueuedSection) {
                item(key = QUEUED_HEADER_KEY, contentType = HEADER_CONTENT_TYPE) {
                    SectionHeader(text = queuedHeader, tag = TEST_TAG_SYNC_ACTIVE_QUEUED_HEADER)
                }
                items(
                    items = sections.queued,
                    key = { it.tag },
                    contentType = { QUEUED_ROW_CONTENT_TYPE },
                ) { model ->
                    SyncActiveTransferRow(
                        model = model,
                        isInProgress = false,
                        fileTypeResId = fileTypeIconMapper(model.fileName.substringAfterLast('.', "")),
                        modifier = rowAnimation(isScrolled),
                    )
                }
            }
            if (sections.moreWaiting > 0) {
                item(key = MORE_WAITING_KEY, contentType = MORE_WAITING_CONTENT_TYPE) {
                    MoreWaitingFooter(count = sections.moreWaiting, formattedCount = moreWaitingCount)
                }
            }
        }
    }
}

// While the list is scrolled, the item animator draws a row that moved above the viewport over the
// first visible row until the next measure, also with null specs. So no row animates while scrolled.
private fun LazyItemScope.rowAnimation(isScrolled: Boolean): Modifier =
    if (isScrolled) Modifier else Modifier.animateItem()

/** The sections of the last composition that was applied. It is not state, so a write recomposes nothing. */
private class PreviousSections {
    var value: SyncActiveSections? = null
}

@Composable
private fun SectionHeader(text: String, tag: String) {
    SecondaryHeaderListItem(
        text = text,
        enableClick = false,
        modifier = Modifier.testTag(tag),
    )
}

@Composable
private fun MoreWaitingFooter(count: Int, formattedCount: String) {
    MegaText(
        text = pluralStringResource(sharedR.plurals.sync_progress_more_files_waiting, count, formattedCount),
        textColor = TextColor.Secondary,
        style = AppTheme.typography.bodyMedium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(TEST_TAG_SYNC_ACTIVE_MORE_WAITING),
    )
}

private val IN_PROGRESS_STATUSES = setOf(
    SyncTransferStatus.Starting,
    SyncTransferStatus.Transferring,
    SyncTransferStatus.Completing,
)

// Row keys are Int tags, so these String keys can never clash with a row.
private const val IN_PROGRESS_HEADER_KEY = "header:in_progress"
private const val QUEUED_HEADER_KEY = "header:queued"
private const val MORE_WAITING_KEY = "footer:more_waiting"

// An in progress row has a progress line and a queued row has none, so they must not share slots.
private const val HEADER_CONTENT_TYPE = "header"
private const val IN_PROGRESS_ROW_CONTENT_TYPE = "row:in_progress"
private const val QUEUED_ROW_CONTENT_TYPE = "row:queued"
private const val MORE_WAITING_CONTENT_TYPE = "footer"

internal const val TEST_TAG_SYNC_ACTIVE_LIST = "sync_active_list"
internal const val TEST_TAG_SYNC_ACTIVE_IN_PROGRESS_HEADER = "sync_active_list:in_progress_header"
internal const val TEST_TAG_SYNC_ACTIVE_QUEUED_HEADER = "sync_active_list:queued_header"
internal const val TEST_TAG_SYNC_ACTIVE_MORE_WAITING = "sync_active_list:more_waiting"

@CombinedThemePreviews
@Composable
private fun SyncActiveListPreview() {
    AndroidThemeForPreviews {
        SyncActiveList(
            body = SyncProgressBody.Transfers(
                listOf(
                    previewRow(1, "IMG_2343353.jpg", SyncTransferStatus.Transferring),
                    previewRow(2, "VID_2343243243.mp4", SyncTransferStatus.Transferring),
                    previewRow(3, "IMG_2343243243.jpg", SyncTransferStatus.Queued),
                    SyncActiveListItem.MoreWaiting(163),
                ).toImmutableList(),
            ),
            inProgressCount = 2,
            queuedCount = 164,
        )
    }
}

private fun previewRow(tag: Int, name: String, status: SyncTransferStatus) = SyncActiveListItem.Row(
    SyncActiveTransferUiModel(
        tag = tag,
        fileName = name,
        direction = SyncTransferDirection.Upload,
        status = status,
        transferredBytes = 786_432L,
        totalBytes = 1_048_576L,
        progressPermille = 750,
        speed = 4_404_019L,
        etaSeconds = null,
        isOwnPause = false,
        isStorageOverQuota = false,
        isTransferOverQuota = false,
        hasIssues = false,
        lastErrorCode = null,
        isDraggable = true,
        band = 0,
    )
)
