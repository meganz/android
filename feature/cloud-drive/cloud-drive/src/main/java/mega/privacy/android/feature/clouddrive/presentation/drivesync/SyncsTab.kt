package mega.privacy.android.feature.clouddrive.presentation.drivesync

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import mega.privacy.android.feature.sync.navigation.ManageSyncExclusionsNavKey
import mega.privacy.android.feature.sync.navigation.SyncProgressNavKey
import mega.privacy.android.feature.sync.ui.synclist.SyncListFabState
import mega.privacy.android.feature.sync.ui.synclist.SyncListRoute
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.CloudDriveNavKey
import mega.privacy.android.navigation.destination.SettingsCameraUploadsNavKey
import mega.privacy.android.navigation.destination.SyncStalledIssueResolutionNavKey
import mega.privacy.android.navigation.destination.UpgradeAccountNavKey
import mega.privacy.android.shared.nodes.dialog.stopbackup.StopBackupDialogNavKey
import mega.privacy.android.shared.nodes.dialog.stopsync.StopSyncDialogNavKey

/**
 * The Syncs tab of the Drive screen, shared by [DriveSyncScreen] and [LegacyDriveSyncScreen] so a
 * change to it lands in both during the pagination flag window.
 *
 * @param contentPadding The padding the host scaffold gives its content. The start, end and bottom
 * values are applied, so that the cards stay clear of a side navigation bar and of the system bar
 * in landscape. The host applies the top value, and the sync list adds its own bottom space for
 * the FAB, which the scaffold places above the bottom value.
 */
@Composable
internal fun SyncsTab(
    navigationHandler: NavigationHandler,
    fabState: SyncListFabState,
    onSyncFolderClicked: () -> Unit,
    onBackupFolderClicked: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val layoutDirection = LocalLayoutDirection.current
    Box(
        modifier = Modifier.padding(
            start = contentPadding.calculateStartPadding(layoutDirection),
            end = contentPadding.calculateEndPadding(layoutDirection),
            bottom = contentPadding.calculateBottomPadding(),
        )
    ) {
        SyncListRoute(
            isInCloudDrive = true,
            onStalledIssueMoreClicked = { issueId ->
                navigationHandler.navigate(SyncStalledIssueResolutionNavKey(issueId = issueId))
            },
            onSyncFolderClicked = onSyncFolderClicked,
            onBackupFolderClicked = onBackupFolderClicked,
            onStopSyncClicked = { syncId ->
                navigationHandler.navigate(StopSyncDialogNavKey(syncId = syncId))
            },
            onStopBackupClicked = { syncId, rootNodeId, folderName ->
                navigationHandler.navigate(
                    StopBackupDialogNavKey(
                        syncId = syncId,
                        rootNodeId = rootNodeId,
                        folderName = folderName,
                    )
                )
            },
            onOpenUpgradeAccountClicked = {
                navigationHandler.navigate(UpgradeAccountNavKey())
            },
            onOpenMegaFolderClicked = { handle ->
                navigationHandler.navigate(CloudDriveNavKey(nodeHandle = handle))
            },
            onExclusionsClicked = { syncId, localRoot ->
                navigationHandler.navigate(ManageSyncExclusionsNavKey(syncId, localRoot))
            },
            onOpenSyncProgress = { syncId, initialTab ->
                navigationHandler.navigate(SyncProgressNavKey(syncId, initialTab))
            },
            onCameraUploadsSettingsClicked = {
                navigationHandler.navigate(SettingsCameraUploadsNavKey())
            },
            fabState = fabState,
        )
    }
}
