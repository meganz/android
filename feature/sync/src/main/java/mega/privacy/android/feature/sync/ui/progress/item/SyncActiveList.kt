package mega.privacy.android.feature.sync.ui.progress.item

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
            if (sections.inProgress.isNotEmpty()) {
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
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            if (sections.queued.isNotEmpty() || sections.moreWaiting > 0) {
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
                        modifier = Modifier.animateItem(),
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
