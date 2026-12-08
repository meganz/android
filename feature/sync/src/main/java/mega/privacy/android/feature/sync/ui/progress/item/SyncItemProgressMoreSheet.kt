package mega.privacy.android.feature.sync.ui.progress.item

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.sheets.BottomSheetAction
import mega.android.core.ui.components.sheets.MegaModalBottomSheet
import mega.android.core.ui.components.sheets.MegaModalBottomSheetBackground
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.SyncProgressClearCompletedMenuItemEvent
import mega.privacy.mobile.analytics.event.SyncProgressSyncSettingsMenuItemEvent

/**
 * The ⋮ sheet of the progress screen of one sync: Clear completed and Sync settings. A row click
 * calls its callback and then [onDismiss].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SyncItemProgressMoreSheet(
    onClearCompletedClick: () -> Unit,
    onSyncSettingsClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden),
) {
    MegaModalBottomSheet(
        sheetState = sheetState,
        bottomSheetBackground = MegaModalBottomSheetBackground.Surface1,
        onDismissRequest = onDismiss,
        // fillMaxWidth before the sheet's own width limit makes the sheet use the full window
        // width in landscape, as the Transfers sheets do.
        modifier = modifier
            .testTag(SYNC_ITEM_PROGRESS_MORE_SHEET_TAG)
            .fillMaxWidth(),
    ) {
        SyncItemProgressMoreSheetContent(
            onClearCompletedClick = {
                onClearCompletedClick()
                onDismiss()
            },
            onSyncSettingsClick = {
                onSyncSettingsClick()
                onDismiss()
            },
        )
    }
}

/**
 * The rows of the sheet, hoisted so that previews and goldens can draw them without a sheet window.
 */
@Composable
internal fun SyncItemProgressMoreSheetContent(
    onClearCompletedClick: () -> Unit,
    onSyncSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        BottomSheetAction(
            modifier = Modifier.testTag(SYNC_ITEM_PROGRESS_CLEAR_COMPLETED_TAG),
            iconPainter = rememberVectorPainter(IconPack.Medium.Thin.Outline.Eraser),
            name = stringResource(sharedR.string.sync_progress_menu_clear_completed),
            onClick = {
                Analytics.tracker.trackEvent(SyncProgressClearCompletedMenuItemEvent)
                onClearCompletedClick()
            },
        )
        BottomSheetAction(
            modifier = Modifier.testTag(SYNC_ITEM_PROGRESS_SYNC_SETTINGS_TAG),
            iconPainter = rememberVectorPainter(IconPack.Medium.Thin.Outline.FolderGear01),
            name = stringResource(sharedR.string.sync_progress_menu_sync_settings),
            onClick = {
                Analytics.tracker.trackEvent(SyncProgressSyncSettingsMenuItemEvent)
                onSyncSettingsClick()
            },
        )
    }
}

internal const val SYNC_ITEM_PROGRESS_MORE_SHEET_TAG = "sync_item_progress:more_sheet"
internal const val SYNC_ITEM_PROGRESS_CLEAR_COMPLETED_TAG = "sync_item_progress:clear_completed"
internal const val SYNC_ITEM_PROGRESS_SYNC_SETTINGS_TAG = "sync_item_progress:sync_settings"

@CombinedThemePreviews
@Composable
private fun SyncItemProgressMoreSheetContentPreview() {
    AndroidThemeForPreviews {
        SyncItemProgressMoreSheetContent(onClearCompletedClick = {}, onSyncSettingsClick = {})
    }
}
