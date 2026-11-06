package mega.privacy.android.feature.sync.ui.progress.item

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBanner
import mega.privacy.android.feature.sync.ui.preview.CombinedThemeLargeFontPreviews
import mega.privacy.android.shared.resources.R as sharedR

class SyncItemProgressBannerScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemBannerOffline() {
        Banner(SyncProgressBanner.Offline)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemBannerStorageFull() {
        Banner(SyncProgressBanner.StorageOverQuota)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemBannerTransferQuota() {
        Banner(SyncProgressBanner.TransferOverQuota)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemBannerPausedByUser() {
        Banner(SyncProgressBanner.PausedByUser, SyncPauseAction.Resume)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemBannerSyncError() {
        Banner(SyncProgressBanner.SyncError(sharedR.string.general_sync_message_node_in_rubbish_bin))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemBannerPausedNoWifi() {
        Banner(SyncProgressBanner.Paused(SyncPauseReason.NoWifi))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemBannerPausedLowBattery() {
        Banner(SyncProgressBanner.Paused(SyncPauseReason.LowBattery))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemBannerPausedBatterySaver() {
        Banner(SyncProgressBanner.Paused(SyncPauseReason.BatterySaver))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemBannerPausedNotCharging() {
        Banner(SyncProgressBanner.Paused(SyncPauseReason.NotCharging))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemBannerTransfersPaused() {
        Banner(SyncProgressBanner.TransfersPaused)
    }

    @PreviewTest
    @CombinedThemeLargeFontPreviews
    @Composable
    fun SyncItemBannerNoWifiLargeFont() {
        Banner(SyncProgressBanner.Paused(SyncPauseReason.NoWifi))
    }

    @Composable
    private fun Banner(
        banner: SyncProgressBanner,
        pauseAction: SyncPauseAction = SyncPauseAction.Pause,
    ) {
        AndroidThemeForPreviews {
            SyncItemProgressBanner(banner = banner, pauseAction = pauseAction, onAction = {})
        }
    }
}
