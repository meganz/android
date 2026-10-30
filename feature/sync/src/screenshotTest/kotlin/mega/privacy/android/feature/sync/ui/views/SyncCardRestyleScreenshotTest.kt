package mega.privacy.android.feature.sync.ui.views

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.test.weblate.WeblateContentDescriptionScreenshot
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
import mega.privacy.android.feature.sync.ui.preview.CombinedThemeLargeFontPreviews
import mega.privacy.android.feature.sync.ui.preview.CombinedThemePhoneLandscapePreviews
import mega.privacy.android.shared.resources.R as sharedR

class SyncCardRestyleScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncCardDetailsOpen() {
        CardColumn {
            RestyledCard(
                sync = sync("MegaSyncFiles", SyncType.TYPE_BACKUP, SyncStatus.SYNCED),
                progress = upToDate(),
                isExclusionsEnabled = true,
            )
            RestyledCard(
                sync = sync("Assets", SyncType.TYPE_TWOWAY, SyncStatus.SYNCING)
                    .copy(expanded = true),
                progress = updating(),
                isExclusionsEnabled = true,
            )
            RestyledCard(
                sync = sync("Photos 2026", SyncType.TYPE_BACKUP, SyncStatus.SYNCED),
                progress = upToDate(),
                isExclusionsEnabled = true,
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncCardLongNames() {
        CardColumn(modifier = Modifier.width(411.dp)) {
            RestyledCard(
                sync = sync(LONG_NAME, SyncType.TYPE_TWOWAY, SyncStatus.SYNCING),
                progress = updating(),
            )
            RestyledCard(
                sync = sync("Photos 2026", SyncType.TYPE_BACKUP, SyncStatus.PAUSED),
                progress = pausedNoWifi(),
            )
        }
    }

    /** Two cards, because a third at font scale 2.0 runs past the bottom of the preview. */
    @PreviewTest
    @CombinedThemeLargeFontPreviews
    @Composable
    fun SyncCardLargeFont() {
        CardColumn {
            RestyledCard(
                sync = sync("Photos 2026", SyncType.TYPE_BACKUP, SyncStatus.PAUSED),
                progress = pausedNoWifi(),
            )
            RestyledCard(
                sync = sync("MegaSyncFiles", SyncType.TYPE_BACKUP, SyncStatus.SYNCING)
                    .copy(hasStalledIssues = true),
                progress = progress(SyncCardStatus.CantSync(3), percent = null, itemsLeft = 0),
            )
        }
    }

    @PreviewTest
    @CombinedThemePhoneLandscapePreviews
    @Composable
    fun SyncCardLandscape() {
        CardColumn {
            RestyledCard(
                sync = sync("Assets", SyncType.TYPE_TWOWAY, SyncStatus.SYNCING),
                progress = updating(),
                isExclusionsEnabled = true,
            )
        }
    }

    /** Translator reference for the info button label while the details are hidden. */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncCardShowDetailsDescription() {
        InfoButtonDescription(
            description = stringResource(sharedR.string.sync_card_details_show),
            expanded = false,
        )
    }

    /** Translator reference for the info button label while the details are shown. */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncCardHideDetailsDescription() {
        InfoButtonDescription(
            description = stringResource(sharedR.string.sync_card_details_hide),
            expanded = true,
        )
    }

    @Composable
    private fun InfoButtonDescription(description: String, expanded: Boolean) {
        AndroidThemeForPreviews {
            WeblateContentDescriptionScreenshot(
                description = description,
                tooltipAlignment = Alignment.TopEnd,
                tooltipOffset = DpOffset(x = (-28).dp, y = 84.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    RestyledCard(
                        sync = sync("Assets", SyncType.TYPE_TWOWAY, SyncStatus.SYNCING)
                            .copy(expanded = expanded),
                        progress = updating(),
                    )
                }
            }
        }
    }

    @Composable
    private fun CardColumn(
        modifier: Modifier = Modifier,
        content: @Composable () -> Unit,
    ) {
        AndroidThemeForPreviews {
            Column(
                modifier = modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                content()
            }
        }
    }

    @Composable
    private fun RestyledCard(
        sync: SyncUiItem,
        progress: SyncCardProgress,
        isExclusionsEnabled: Boolean = false,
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
            isLowBatteryLevel = false,
            isStorageOverQuota = false,
            errorRes = null,
            deviceName = "Device Name",
            isExclusionsEnabled = isExclusionsEnabled,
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
        deviceStoragePath = "/storage/emulated/0/Assets",
        megaStoragePath = "/Assets",
        megaStorageNodeId = NodeId(1234L),
        expanded = false,
        numberOfFiles = 300,
        numberOfFolders = 12,
        totalSizeInBytes = 1_288_490_189L,
        creationTime = 1_766_414_640L,
        uriPath = UriPath("/storage/emulated/0/Assets"),
    )

    private fun upToDate() = progress(SyncCardStatus.UpToDate, percent = null, itemsLeft = 0)

    private fun updating() = progress(
        status = SyncCardStatus.Updating,
        percent = 42,
        itemsLeft = 172,
        uploadSpeed = 4_404_019L,
    )

    private fun pausedNoWifi() = progress(
        status = SyncCardStatus.Paused(SyncPauseCause.Condition(SyncPauseReason.NoWifi)),
        percent = 8,
        itemsLeft = 1_204,
    )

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
}

private const val LONG_NAME =
    "Family photos and videos from the summer holidays in the mountains, the lake house " +
        "and the long road trip home"
