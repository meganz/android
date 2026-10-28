package mega.privacy.android.feature.sync.ui.views

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.SyncStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.ui.model.SyncUiItem

class SyncCardProgressScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncCardStatusesDefault() {
        CardColumn {
            ProgressCard(
                sync = sync("MegaSyncFiles", SyncType.TYPE_BACKUP, SyncStatus.SYNCED),
                progress = progress(SyncCardStatus.UpToDate, percent = null, itemsLeft = 0),
            )
            ProgressCard(
                sync = sync("Assets", SyncType.TYPE_TWOWAY, SyncStatus.SYNCING),
                progress = progress(
                    status = SyncCardStatus.Updating,
                    percent = 42,
                    itemsLeft = 172,
                    uploadSpeed = 4_404_019L,
                ),
            )
            ProgressCard(
                sync = sync("Photos 2026", SyncType.TYPE_BACKUP, SyncStatus.SYNCING)
                    .copy(hasStalledIssues = true),
                progress = progress(SyncCardStatus.CantSync(3), percent = null, itemsLeft = 0),
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncCardStatusesMoreStates() {
        CardColumn {
            ProgressCard(
                sync = sync("Assets", SyncType.TYPE_TWOWAY, SyncStatus.SYNCING),
                progress = progress(SyncCardStatus.Scanning, percent = null, itemsLeft = 0),
            )
            ProgressCard(
                sync = sync("Photos 2026", SyncType.TYPE_BACKUP, SyncStatus.PAUSED),
                progress = progress(
                    status = SyncCardStatus.Paused(SyncPauseCause.Condition(SyncPauseReason.NoWifi)),
                    percent = 8,
                    itemsLeft = 1_204,
                ),
            )
            ProgressCard(
                sync = sync("MegaSyncFiles", SyncType.TYPE_BACKUP, SyncStatus.PAUSED),
                progress = progress(
                    status = SyncCardStatus.Paused(SyncPauseCause.StorageOverQuota),
                    percent = null,
                    itemsLeft = 0,
                ),
                isStorageOverQuota = true,
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncCardStatusesPausedByUser() {
        CardColumn {
            ProgressCard(
                sync = sync("MegaSyncFiles", SyncType.TYPE_BACKUP, SyncStatus.SYNCED),
                progress = progress(SyncCardStatus.UpToDate, percent = null, itemsLeft = 0),
            )
            ProgressCard(
                sync = sync("Assets", SyncType.TYPE_TWOWAY, SyncStatus.PAUSED)
                    .copy(isPausedByTheUser = true),
                progress = progress(
                    status = SyncCardStatus.Paused(SyncPauseCause.User),
                    percent = 42,
                    itemsLeft = 172,
                    pauseAction = SyncPauseAction.Resume,
                ),
            )
            ProgressCard(
                sync = sync("Photos 2026", SyncType.TYPE_BACKUP, SyncStatus.SYNCING)
                    .copy(hasStalledIssues = true),
                progress = progress(SyncCardStatus.CantSync(3), percent = null, itemsLeft = 0),
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncCardStatusesBatteryPauses() {
        CardColumn {
            listOf(
                SyncPauseReason.LowBattery to "Assets",
                SyncPauseReason.BatterySaver to "Photos 2026",
                SyncPauseReason.NotCharging to "MegaSyncFiles",
            ).forEach { (reason, name) ->
                ProgressCard(
                    sync = sync(name, SyncType.TYPE_TWOWAY, SyncStatus.PAUSED),
                    progress = progress(
                        status = SyncCardStatus.Paused(SyncPauseCause.Condition(reason)),
                        percent = 42,
                        itemsLeft = 172,
                    ),
                    isLowBatteryLevel = reason == SyncPauseReason.LowBattery,
                )
            }
        }
    }

    /** The card checks the sync type itself, so an entry passed for these cards draws nothing. */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncCardCameraUploadsWithoutPanel() {
        CardColumn {
            listOf(
                SyncType.TYPE_CAMERA_UPLOADS to "Camera uploads",
                SyncType.TYPE_MEDIA_UPLOADS to "Media uploads",
            ).forEach { (syncType, name) ->
                ProgressCard(
                    sync = sync(name, syncType, SyncStatus.SYNCING),
                    progress = progress(
                        status = SyncCardStatus.Updating,
                        percent = 42,
                        itemsLeft = 172,
                        uploadSpeed = 4_404_019L,
                    ),
                )
            }
        }
    }

    @Composable
    private fun CardColumn(content: @Composable () -> Unit) {
        AndroidThemeForPreviews {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                content()
            }
        }
    }

    @Composable
    private fun ProgressCard(
        sync: SyncUiItem,
        progress: SyncCardProgress,
        isLowBatteryLevel: Boolean = false,
        isStorageOverQuota: Boolean = false,
    ) {
        SyncCard(
            sync = sync,
            expandClicked = {},
            pauseRunClicked = {},
            removeFolderClicked = {},
            issuesInfoClicked = {},
            onOpenDeviceFolderClicked = {},
            onOpenMegaFolderClicked = {},
            onCameraUploadsSettingsClicked = {},
            isLowBatteryLevel = isLowBatteryLevel,
            isStorageOverQuota = isStorageOverQuota,
            errorRes = null,
            deviceName = "Device Name",
            progress = progress,
            isSyncProgressEnabled = true,
        )
    }

    private fun sync(folderPairName: String, syncType: SyncType, status: SyncStatus) = SyncUiItem(
        id = folderPairName.hashCode().toLong(),
        syncType = syncType,
        folderPairName = folderPairName,
        status = status,
        hasStalledIssues = false,
        deviceStoragePath = "/storage/emulated/0/Download",
        megaStoragePath = folderPairName,
        megaStorageNodeId = NodeId(1234L),
        expanded = false,
        uriPath = UriPath("/storage/emulated/0/Download"),
    )

    private fun progress(
        status: SyncCardStatus,
        percent: Int?,
        itemsLeft: Int,
        uploadSpeed: Long? = null,
        pauseAction: SyncPauseAction = SyncPauseAction.Pause,
    ) = SyncCardProgress(
        status = status,
        percent = percent,
        itemsLeft = itemsLeft,
        uploadSpeed = uploadSpeed,
        downloadSpeed = null,
        pauseAction = pauseAction,
    )
}
