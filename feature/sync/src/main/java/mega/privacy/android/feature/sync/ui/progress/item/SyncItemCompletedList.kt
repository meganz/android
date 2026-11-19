package mega.privacy.android.feature.sync.ui.progress.item

import android.net.Uri
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.list.SecondaryHeaderListItem
import mega.android.core.ui.components.scrollbar.fastscroll.FastScrollLazyColumn
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.formatter.formatFileSize
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.ui.model.progress.SyncCompletedTransferUiModel
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemCompletedBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemCompletedDay
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressAction
import mega.privacy.android.feature.transfers.components.CompletedTransferItem
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.SyncProgressCompletedTransferMoreButtonPressedEvent
import mega.privacy.mobile.analytics.event.SyncProgressCompletedTransferSwipeToClearEvent
import java.util.Date
import java.util.TimeZone

/** Draws the menu of one completed row; [onDismiss] closes it. */
internal typealias SyncCompletedRowActionsSlot =
    @Composable (row: SyncCompletedTransferUiModel, onDismiss: () -> Unit) -> Unit

/** Gives the thumbnail of one completed row, or null to draw its file type icon. */
internal typealias SyncCompletedRowThumbnailSlot =
    @Composable (row: SyncCompletedTransferUiModel) -> Uri?

/**
 * The Completed tab of one sync: day headers and rows, an empty state, or the loading skeleton.
 * The first three parameters fill [SyncItemCompletedSlot]. A swipe clears a row through
 * [onAction]; the more button of a row opens [rowActions] for that row.
 */
@Composable
internal fun SyncItemCompletedList(
    body: SyncItemCompletedBody,
    onAction: (SyncItemProgressAction) -> Unit,
    modifier: Modifier = Modifier,
    rowActions: SyncCompletedRowActionsSlot = { _, _ -> },
    rowThumbnail: SyncCompletedRowThumbnailSlot = { null },
    lazyListState: LazyListState = rememberLazyListState(),
) {
    when (body) {
        SyncItemCompletedBody.Loading -> SyncItemLoadingSkeleton(modifier)
        SyncItemCompletedBody.Empty -> SyncItemCompletedEmpty(modifier)
        is SyncItemCompletedBody.Days -> SyncItemCompletedDays(
            body = body,
            onAction = onAction,
            rowActions = rowActions,
            rowThumbnail = rowThumbnail,
            lazyListState = lazyListState,
            modifier = modifier,
        )
    }
}

internal fun completedRowTestTag(tag: Int): String = "$SYNC_ITEM_COMPLETED_ROW_TAG_PREFIX$tag"

/** The tag of a day header: the prefix plus the list key of the day. */
internal fun completedHeaderTestTag(day: SyncCompletedDay): String =
    "$SYNC_ITEM_COMPLETED_HEADER_TAG_PREFIX${day.listKey()}"

internal const val SYNC_ITEM_COMPLETED_LIST_TAG = "sync_item_progress:completed_list"
internal const val SYNC_ITEM_COMPLETED_EMPTY_TAG = "sync_item_progress:completed_empty"
internal const val SYNC_ITEM_COMPLETED_ROW_TAG_PREFIX = "sync_item_progress:completed_row_"
internal const val SYNC_ITEM_COMPLETED_HEADER_TAG_PREFIX = "sync_item_progress:completed_header_"

@Composable
private fun SyncItemCompletedEmpty(modifier: Modifier) {
    Box(modifier = modifier) {
        EmptyStateView(
            imagePainter = painterResource(iconPackR.drawable.ic_arrow_up_down_glass),
            title = stringResource(sharedR.string.transfers_no_completed_transfers_empty_text),
            modifier = Modifier
                .fillMaxSize()
                .testTag(SYNC_ITEM_COMPLETED_EMPTY_TAG),
        )
    }
}

@Composable
private fun SyncItemCompletedDays(
    body: SyncItemCompletedBody.Days,
    onAction: (SyncItemProgressAction) -> Unit,
    rowActions: SyncCompletedRowActionsSlot,
    rowThumbnail: SyncCompletedRowThumbnailSlot,
    lazyListState: LazyListState,
    modifier: Modifier,
) {
    // The tag, not the row, is kept, because a row can leave the list while its menu is open.
    var actionsTag by rememberSaveable { mutableStateOf<Int?>(null) }
    val context = LocalContext.current
    val timeZoneId = TimeZone.getDefault().id
    val is24Hour = DateFormat.is24HourFormat(context)
    val timeFormat = remember(context, timeZoneId, is24Hour) { DateFormat.getTimeFormat(context) }
    val fileTypeIconMapper = remember { FileTypeIconMapper() }
    Box(modifier = modifier) {
        FastScrollLazyColumn(
            totalItems = body.days.size + body.days.sumOf { it.items.size },
            state = lazyListState,
            modifier = Modifier
                .fillMaxSize()
                .testTag(SYNC_ITEM_COMPLETED_LIST_TAG),
        ) {
            body.days.forEach { day ->
                item(key = day.day.listKey(), contentType = "header") {
                    SecondaryHeaderListItem(
                        text = rememberSyncDayLabel(day.day),
                        enableClick = false,
                        modifier = Modifier.testTag(completedHeaderTestTag(day.day)),
                    )
                }
                items(
                    items = day.items,
                    key = { "row:${it.tag}" },
                    contentType = { "row" },
                ) { row ->
                    CompletedTransferItem(
                        isDownload = row.direction == SyncTransferDirection.Download,
                        fileTypeResId = fileTypeIconMapper(row.fileName.substringAfterLast('.', "")),
                        previewUri = rowThumbnail(row),
                        fileName = row.fileName,
                        location = row.location,
                        sizeString = formatFileSize(row.sizeBytes, context),
                        date = timeFormat.format(Date(row.finishedAtMillis)),
                        isSelected = null,
                        enableSwipeToDismiss = true,
                        onMoreClicked = {
                            Analytics.tracker.trackEvent(
                                SyncProgressCompletedTransferMoreButtonPressedEvent
                            )
                            actionsTag = row.tag
                        },
                        onClear = {
                            Analytics.tracker.trackEvent(
                                SyncProgressCompletedTransferSwipeToClearEvent
                            )
                            onAction(SyncItemProgressAction.ClearCompletedRow(row.tag))
                        },
                        modifier = Modifier
                            .testTag(completedRowTestTag(row.tag))
                            .animateItem(),
                    )
                }
            }
        }
        actionsTag?.let { tag ->
            val row = body.days.firstNotNullOfOrNull { day ->
                day.items.firstOrNull { it.tag == tag }
            }
            // A tag with no row is dropped, because a restored tag can match a later transfer:
            // the SDK restarts its tags in each process.
            if (row == null) {
                LaunchedEffect(tag) { actionsTag = null }
            } else {
                rowActions(row) { actionsTag = null }
            }
        }
    }
}

private fun SyncCompletedDay.listKey(): String = when (this) {
    SyncCompletedDay.Today -> "day:today"
    SyncCompletedDay.Yesterday -> "day:yesterday"
    is SyncCompletedDay.Date -> "day:$epochDay"
}

@CombinedThemePreviews
@Composable
private fun SyncItemCompletedListPreview() {
    AndroidThemeForPreviews {
        SyncItemCompletedList(
            body = SyncItemCompletedBody.Days(
                persistentListOf(
                    SyncItemCompletedDay(
                        day = SyncCompletedDay.Today,
                        items = persistentListOf(
                            previewRow(3, "IMG_2041.jpg", SyncTransferDirection.Upload),
                            previewRow(2, "Budget.xlsx", SyncTransferDirection.Download),
                        ),
                    ),
                    SyncItemCompletedDay(
                        day = SyncCompletedDay.Yesterday,
                        items = persistentListOf(
                            previewRow(1, "Holiday.mp4", SyncTransferDirection.Upload),
                        ),
                    ),
                ),
            ),
            onAction = {},
        )
    }
}

private fun previewRow(tag: Int, name: String, direction: SyncTransferDirection) =
    SyncCompletedTransferUiModel(
        tag = tag,
        fileName = name,
        direction = direction,
        location = "Camera",
        sizeBytes = 1_048_576L,
        finishedAtMillis = 1_760_538_420_000L,
        averageSpeed = 0L,
    )
