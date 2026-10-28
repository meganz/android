package mega.privacy.android.feature.sync.ui.views

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardProgress
import mega.privacy.android.feature.sync.ui.model.SyncUiItem

@Composable
internal fun SyncItemView(
    modifier: Modifier,
    sync: SyncUiItem,
    cardExpanded: (SyncUiItem, Boolean) -> Unit,
    pauseRunClicked: (SyncUiItem) -> Unit,
    removeFolderClicked: (SyncUiItem) -> Unit,
    issuesInfoClicked: () -> Unit,
    onOpenDeviceFolderClicked: (String) -> Unit,
    onOpenMegaFolderClicked: (SyncUiItem) -> Unit,
    onCameraUploadsSettingsClicked: () -> Unit,
    isLowBatteryLevel: Boolean,
    isStorageOverQuota: Boolean,
    deviceName: String,
    @StringRes errorRes: Int? = null,
    syncPauseReason: SyncPauseReason? = null,
    onLocalFolderSelected: (SyncUiItem, Uri) -> Unit = { _, _ -> },
    isExclusionsEnabled: Boolean = false,
    onExclusionsClicked: (SyncUiItem) -> Unit = {},
    progress: SyncCardProgress? = null,
    isSyncProgressEnabled: Boolean = false,
    onProgressPanelClicked: (SyncUiItem) -> Unit = {},
    onReviewIssuesClicked: (SyncUiItem) -> Unit = {},
) {
    SyncCard(
        modifier = modifier.testTag(TEST_TAG_SYNC_ITEM_VIEW),
        sync = sync,
        expandClicked = {
            cardExpanded(sync, !sync.expanded)
        },
        pauseRunClicked = {
            pauseRunClicked(sync)
        },
        removeFolderClicked = {
            removeFolderClicked(sync)
        },
        issuesInfoClicked = issuesInfoClicked,
        onOpenDeviceFolderClicked = onOpenDeviceFolderClicked,
        onOpenMegaFolderClicked = {
            onOpenMegaFolderClicked(sync)
        },
        onCameraUploadsSettingsClicked = onCameraUploadsSettingsClicked,
        isLowBatteryLevel = isLowBatteryLevel,
        isStorageOverQuota = isStorageOverQuota,
        errorRes = errorRes,
        deviceName = deviceName,
        syncPauseReason = syncPauseReason,
        onLocalFolderSelected = {
            onLocalFolderSelected(sync, it)
        },
        isExclusionsEnabled = isExclusionsEnabled,
        onExclusionsClicked = {
            onExclusionsClicked(sync)
        },
        progress = progress,
        isSyncProgressEnabled = isSyncProgressEnabled,
        onProgressPanelClicked = {
            onProgressPanelClicked(sync)
        },
        onReviewIssuesClicked = {
            onReviewIssuesClicked(sync)
        },
    )
}

internal const val TEST_TAG_SYNC_ITEM_VIEW = "sync_item_view:root"
