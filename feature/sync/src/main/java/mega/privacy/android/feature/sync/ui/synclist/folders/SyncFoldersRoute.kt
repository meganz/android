package mega.privacy.android.feature.sync.ui.synclist.folders

import android.content.Intent
import android.provider.DocumentsContract
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.feature.sync.navigation.SyncProgressInitialTab
import mega.privacy.android.feature.sync.ui.synclist.folders.SyncFoldersAction.PauseRunClicked

@Composable
internal fun SyncFoldersRoute(
    onAddNewSyncClicked: () -> Unit,
    onAddNewBackupClicked: () -> Unit,
    onStopSyncClicked: (syncId: Long) -> Unit,
    onStopBackupClicked: (syncId: Long, rootNodeId: NodeId, folderName: String) -> Unit,
    issuesInfoClicked: () -> Unit,
    onOpenMegaFolderClicked: (handle: Long) -> Unit,
    onExclusionsClicked: (syncId: Long, localRoot: UriPath) -> Unit,
    onOpenSyncProgress: (syncId: Long, initialTab: SyncProgressInitialTab) -> Unit,
    onCameraUploadsSettingsClicked: () -> Unit,
    onAction: (SyncFoldersAction) -> Unit,
    uiState: SyncFoldersUiState,
    deviceName: String,
) {
    val context = LocalContext.current

    SyncFoldersScreen(
        syncUiItems = uiState.syncUiItems,
        cardExpanded = onAction,
        pauseRunClicked = {
            onAction(PauseRunClicked(it))
        },
        removeFolderClicked = { sync ->
            if (sync.syncType == SyncType.TYPE_BACKUP) {
                onStopBackupClicked(sync.id, sync.megaStorageNodeId, sync.folderPairName)
            } else {
                onStopSyncClicked(sync.id)
            }
        },
        onAddNewSyncClicked = onAddNewSyncClicked,
        onAddNewBackupClicked = onAddNewBackupClicked,
        issuesInfoClicked = issuesInfoClicked,
        onOpenDeviceFolderClicked = { deviceStoragePath ->
            context.startActivity(
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(
                        deviceStoragePath.toUri(),
                        DocumentsContract.Document.MIME_TYPE_DIR,
                    )
                }
            )
        },
        onOpenMegaFolderClicked = { syncUiItem ->
            onOpenMegaFolderClicked(syncUiItem.megaStorageNodeId.longValue)
        },
        onCameraUploadsSettingsClicked = onCameraUploadsSettingsClicked,
        isLowBatteryLevel = uiState.isLowBatteryLevel,
        isStorageOverQuota = uiState.isStorageOverQuota,
        isLoading = uiState.isLoading,
        deviceName = deviceName,
        syncPauseReason = uiState.syncPauseReason,
        onLocalFolderSelected = { sync, uri ->
            onAction(
                SyncFoldersAction.LocalFolderSelected(
                    syncUiItem = sync,
                    uri = uri,
                )
            )
        },
        isExclusionsEnabled = uiState.isExclusionsEnabled,
        onExclusionsClicked = { sync ->
            onExclusionsClicked(sync.id, sync.uriPath)
        },
        cardProgress = uiState.visibleCardProgress,
        isSyncProgressEnabled = uiState.isSyncProgressEnabled,
        onOpenSyncProgress = onOpenSyncProgress,
    )
}
