package mega.privacy.android.feature.sync.ui.synclist.folders

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.feature.sync.domain.entity.SyncStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.ui.model.SyncUiItem

class SyncFoldersScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncFoldersScreenEmpty() {
        AndroidThemeForPreviews {
            SyncFoldersScreen(
                syncUiItems = persistentListOf(),
                cardExpanded = {},
                pauseRunClicked = {},
                removeFolderClicked = {},
                onAddNewSyncClicked = {},
                onAddNewBackupClicked = {},
                issuesInfoClicked = {},
                onOpenDeviceFolderClicked = {},
                onOpenMegaFolderClicked = {},
                onCameraUploadsSettingsClicked = {},
                isLowBatteryLevel = false,
                isStorageOverQuota = false,
                isLoading = false,
                deviceName = "Device Name",
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncFoldersScreenLoading() {
        AndroidThemeForPreviews {
            SyncFoldersScreen(
                syncUiItems = persistentListOf(),
                cardExpanded = {},
                pauseRunClicked = {},
                removeFolderClicked = {},
                onAddNewSyncClicked = {},
                onAddNewBackupClicked = {},
                issuesInfoClicked = {},
                onOpenDeviceFolderClicked = {},
                onOpenMegaFolderClicked = {},
                onCameraUploadsSettingsClicked = {},
                isLowBatteryLevel = false,
                isStorageOverQuota = false,
                isLoading = true,
                deviceName = "Device Name",
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncFoldersScreenWithSyncs() {
        AndroidThemeForPreviews {
            SyncFoldersScreen(
                syncUiItems = persistentListOf(
                    syncUiItem(1L, "Competitors documentation", SyncStatus.SYNCED),
                    syncUiItem(2L, "Product roadmap", SyncStatus.SYNCING),
                ),
                cardExpanded = {},
                pauseRunClicked = {},
                removeFolderClicked = {},
                onAddNewSyncClicked = {},
                onAddNewBackupClicked = {},
                issuesInfoClicked = {},
                onOpenDeviceFolderClicked = {},
                onOpenMegaFolderClicked = {},
                onCameraUploadsSettingsClicked = {},
                isLowBatteryLevel = false,
                isStorageOverQuota = false,
                isLoading = false,
                deviceName = "Device Name",
            )
        }
    }

    /**
     * Three sync cards with their progress, and a Camera Uploads card whose entry the list must
     * not draw, because Camera Uploads is not an SDK sync.
     */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncFoldersScreenWithProgressPanels() {
        AndroidThemeForPreviews {
            SyncFoldersScreen(
                syncUiItems = persistentListOf(
                    syncUiItem(1L, "MegaSyncFiles", SyncStatus.SYNCED, SyncType.TYPE_BACKUP),
                    syncUiItem(2L, "Assets", SyncStatus.SYNCING),
                    syncUiItem(3L, "Photos 2026", SyncStatus.SYNCING, SyncType.TYPE_BACKUP)
                        .copy(hasStalledIssues = true),
                    syncUiItem(
                        4L,
                        "Camera uploads",
                        SyncStatus.SYNCING,
                        SyncType.TYPE_CAMERA_UPLOADS,
                    ),
                ),
                cardExpanded = {},
                pauseRunClicked = {},
                removeFolderClicked = {},
                onAddNewSyncClicked = {},
                onAddNewBackupClicked = {},
                issuesInfoClicked = {},
                onOpenDeviceFolderClicked = {},
                onOpenMegaFolderClicked = {},
                onCameraUploadsSettingsClicked = {},
                isLowBatteryLevel = false,
                isStorageOverQuota = false,
                isLoading = false,
                deviceName = "Device Name",
                isExclusionsEnabled = true,
                cardProgress = persistentMapOf(
                    1L to progress(SyncCardStatus.UpToDate, percent = null, itemsLeft = 0),
                    2L to progress(
                        status = SyncCardStatus.Updating,
                        percent = 42,
                        itemsLeft = 172,
                        uploadSpeed = 4_404_019L,
                    ),
                    3L to progress(SyncCardStatus.CantSync(3), percent = null, itemsLeft = 0),
                    4L to progress(
                        status = SyncCardStatus.Updating,
                        percent = 42,
                        itemsLeft = 172,
                        uploadSpeed = 4_404_019L,
                    ),
                ),
                isSyncProgressEnabled = true,
            )
        }
    }

    private fun progress(
        status: SyncCardStatus,
        percent: Int?,
        itemsLeft: Int,
        uploadSpeed: Long? = null,
    ) = SyncCardProgress(
        status = status,
        percent = percent,
        itemsLeft = itemsLeft,
        uploadSpeed = uploadSpeed,
        downloadSpeed = null,
        pauseAction = SyncPauseAction.Pause,
    )

    private fun syncUiItem(
        id: Long,
        name: String,
        status: SyncStatus,
        syncType: SyncType = SyncType.TYPE_TWOWAY,
    ) = SyncUiItem(
        id = id,
        syncType = syncType,
        folderPairName = name,
        status = status,
        hasStalledIssues = false,
        deviceStoragePath = "/storage/emulated/0/Download",
        megaStoragePath = name,
        megaStorageNodeId = NodeId(id),
        expanded = false,
        uriPath = UriPath("/storage/emulated/0/Download"),
    )
}
