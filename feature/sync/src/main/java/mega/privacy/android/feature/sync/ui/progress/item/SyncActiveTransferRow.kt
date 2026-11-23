package mega.privacy.android.feature.sync.ui.progress.item

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.indicators.ProgressBarIndicator
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.SupportColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.core.transfers.extension.getProgressPercentString
import mega.privacy.android.core.transfers.extension.getProgressSizeString
import mega.privacy.android.core.transfers.extension.getSpeedString
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStatus
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveTransferUiModel
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.nodes.components.NodeThumbnailView
import mega.privacy.android.shared.nodes.components.ThumbnailLayoutType

/**
 * One transfer of the Active tab. It has no control: no tap, swipe, handle or pause button. An in
 * progress row reads "percent · size · speed" over a progress line; a queued row reads its status
 * label only. The row has a minimum height, so it grows with the font size.
 */
@Composable
internal fun SyncActiveTransferRow(
    model: SyncActiveTransferUiModel,
    isInProgress: Boolean,
    @DrawableRes fileTypeResId: Int,
    modifier: Modifier = Modifier,
) {
    val transfer = remember(model) { model.toInProgressTransfer() }
    // The per-sync state has no app-wide pause flag: the paused statuses set isPaused instead.
    val label = transfer.getSpeedString(
        areTransfersPaused = false,
        isTransferOverQuota = model.isTransferOverQuota,
        isStorageOverQuota = model.isStorageOverQuota,
    )
    val subtitle = if (isInProgress) {
        listOf(transfer.getProgressPercentString(), transfer.getProgressSizeString(), label)
            .joinToString(separator = " · ")
    } else {
        label
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp)
            .semantics(mergeDescendants = true) {}
            .testTag(syncActiveRowTag(model.tag)),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NodeThumbnailView(
                data = model.thumbnailData,
                contentDescription = null,
                defaultImage = fileTypeResId,
                modifier = Modifier.size(32.dp),
                layoutType = ThumbnailLayoutType.List,
            )
            Column(
                modifier = Modifier
                    .padding(start = 12.dp)
                    .weight(1f),
            ) {
                MegaText(
                    text = model.fileName,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                    style = AppTheme.typography.titleMedium.copy(fontWeight = FontWeight.W400),
                    textColor = TextColor.Primary,
                )
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    DirectionArrow(
                        isDownload = model.direction == SyncTransferDirection.Download,
                        hasIssues = model.hasIssues,
                    )
                    MegaText(
                        text = subtitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = AppTheme.typography.bodySmall,
                        textColor = TextColor.Secondary,
                        modifier = Modifier.testTag(TEST_TAG_SYNC_ACTIVE_ROW_SUBTITLE),
                    )
                }
            }
        }
        if (isInProgress) {
            ProgressBarIndicator(
                // The percent is already in the row text, so the bar must not be a second node.
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .height(2.dp)
                    .testTag(TEST_TAG_SYNC_ACTIVE_ROW_PROGRESS)
                    .clearAndSetSemantics {},
                progressPercentage = transfer.progress.floatValue * 100f,
                supportColor = if (model.hasIssues) SupportColor.Warning else SupportColor.Success,
            )
        }
    }
}

@Composable
private fun DirectionArrow(isDownload: Boolean, hasIssues: Boolean) {
    val icon = if (isDownload) {
        IconPack.Small.Thin.Outline.ArrowDown
    } else {
        IconPack.Small.Thin.Outline.ArrowUp
    }
    val modifier = Modifier
        .size(16.dp)
        .testTag(
            if (isDownload) TEST_TAG_SYNC_ACTIVE_ROW_DOWNLOAD_ARROW else TEST_TAG_SYNC_ACTIVE_ROW_UPLOAD_ARROW
        )
    if (hasIssues) {
        MegaIcon(imageVector = icon, tint = SupportColor.Warning, modifier = modifier)
    } else {
        MegaIcon(imageVector = icon, tint = IconColor.Primary, modifier = modifier)
    }
}

internal fun syncActiveRowTag(tag: Int): String = "sync_active_row:$tag"
internal const val TEST_TAG_SYNC_ACTIVE_ROW_SUBTITLE = "sync_active_row:subtitle"
internal const val TEST_TAG_SYNC_ACTIVE_ROW_PROGRESS = "sync_active_row:progress"
internal const val TEST_TAG_SYNC_ACTIVE_ROW_UPLOAD_ARROW = "sync_active_row:upload_arrow"
internal const val TEST_TAG_SYNC_ACTIVE_ROW_DOWNLOAD_ARROW = "sync_active_row:download_arrow"

@CombinedThemePreviews
@Composable
private fun SyncActiveTransferRowPreview() {
    AndroidThemeForPreviews {
        Column {
            SyncActiveTransferRow(
                model = previewModel(tag = 1, status = SyncTransferStatus.Transferring),
                isInProgress = true,
                fileTypeResId = iconPackR.drawable.ic_image_medium_solid,
            )
            SyncActiveTransferRow(
                model = previewModel(tag = 2, status = SyncTransferStatus.Queued),
                isInProgress = false,
                fileTypeResId = iconPackR.drawable.ic_image_medium_solid,
            )
        }
    }
}

private fun previewModel(tag: Int, status: SyncTransferStatus) = SyncActiveTransferUiModel(
    tag = tag,
    fileName = "IMG_234335$tag.jpg",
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
