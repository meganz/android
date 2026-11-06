package mega.privacy.android.feature.sync.ui.progress.item

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import mega.android.core.ui.components.banner.TopErrorBanner
import mega.android.core.ui.components.banner.TopInfoBanner
import mega.android.core.ui.components.banner.TopWarningBanner
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.feature.sync.R
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBanner
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressAction
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.SyncProgressAllowMobileDataButtonPressedEvent
import mega.privacy.mobile.analytics.event.SyncProgressResumeBannerButtonPressedEvent
import mega.privacy.mobile.analytics.event.SyncProgressUpgradeButtonPressedEvent

/**
 * The banner of the per-sync screen. Its root is a live region, so a change from one banner to
 * another is announced once. The shell calls it only for a non-null banner.
 */
@Composable
internal fun SyncItemProgressBanner(
    banner: SyncProgressBanner,
    pauseAction: SyncPauseAction,
    onAction: (SyncItemProgressAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val onResume = remember(onAction) {
        {
            Analytics.tracker.trackEvent(SyncProgressResumeBannerButtonPressedEvent)
            onAction(SyncItemProgressAction.TogglePause)
        }
    }
    val onAllowMobileData = remember(onAction) {
        {
            Analytics.tracker.trackEvent(SyncProgressAllowMobileDataButtonPressedEvent)
            onAction(SyncItemProgressAction.AllowMobileData)
        }
    }
    val onUpgrade = remember(onAction) {
        {
            Analytics.tracker.trackEvent(SyncProgressUpgradeButtonPressedEvent)
            onAction(SyncItemProgressAction.OpenUpgrade)
        }
    }
    // TalkBack reports a change only inside a live region that already exists, so the root stays
    // in the tree while the banner inside it changes.
    Box(modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        Box(modifier = Modifier.testTag(SYNC_ITEM_PROGRESS_BANNER_TAG)) {
            BannerContent(
                banner = banner,
                pauseAction = pauseAction,
                onResume = onResume,
                onAllowMobileData = onAllowMobileData,
                onUpgrade = onUpgrade,
            )
        }
    }
}

@Composable
private fun BannerContent(
    banner: SyncProgressBanner,
    pauseAction: SyncPauseAction,
    onResume: () -> Unit,
    onAllowMobileData: () -> Unit,
    onUpgrade: () -> Unit,
) {
    when (banner) {
        SyncProgressBanner.Offline -> TopWarningBanner(
            body = stringResource(sharedR.string.sync_no_network_state),
            showCancelButton = false,
            forceRiceTopAppBar = true,
        )

        SyncProgressBanner.StorageOverQuota -> TopErrorBanner(
            body = stringResource(sharedR.string.sync_progress_banner_storage_full),
            showCancelButton = false,
            actionButtonText = stringResource(sharedR.string.general_upgrade_button),
            forceRiceTopAppBar = true,
            onActionButtonClick = onUpgrade,
        )

        SyncProgressBanner.TransferOverQuota -> TopWarningBanner(
            body = stringResource(sharedR.string.camera_uploads_progress_screen_label_transfer_over_quota),
            showCancelButton = false,
            forceRiceTopAppBar = true,
        )

        // A suspended sync without a user mark also shows this banner with Pause as its action;
        // a "Resume" link there would run a pause, so the link follows pauseAction.
        SyncProgressBanner.PausedByUser -> TopInfoBanner(
            body = stringResource(sharedR.string.sync_progress_banner_paused_by_user),
            showCancelButton = false,
            actionButtonText = if (pauseAction == SyncPauseAction.Resume) {
                stringResource(R.string.sync_card_run_sync)
            } else {
                null
            },
            forceRiceTopAppBar = true,
            onActionButtonClick = onResume,
        )

        is SyncProgressBanner.SyncError -> TopErrorBanner(
            body = stringResource(banner.messageRes),
            showCancelButton = false,
            forceRiceTopAppBar = true,
        )

        is SyncProgressBanner.Paused -> when (banner.reason) {
            SyncPauseReason.NoWifi -> TopWarningBanner(
                body = stringResource(sharedR.string.sync_progress_banner_paused_no_wifi),
                showCancelButton = false,
                actionButtonText = stringResource(
                    sharedR.string.camera_update_network_requirement_not_met_banner_button_text
                ),
                forceRiceTopAppBar = true,
                onActionButtonClick = onAllowMobileData,
            )

            SyncPauseReason.LowBattery -> TopWarningBanner(
                body = stringResource(sharedR.string.general_message_sync_paused_low_battery_level),
                showCancelButton = false,
                forceRiceTopAppBar = true,
            )

            SyncPauseReason.BatterySaver -> TopWarningBanner(
                body = stringResource(sharedR.string.sync_list_sync_state_paused_battery_saver),
                showCancelButton = false,
                forceRiceTopAppBar = true,
            )

            SyncPauseReason.NotCharging -> TopWarningBanner(
                body = stringResource(sharedR.string.sync_progress_banner_not_charging),
                showCancelButton = false,
                forceRiceTopAppBar = true,
            )
        }

        SyncProgressBanner.TransfersPaused -> TopInfoBanner(
            body = stringResource(sharedR.string.transfers_all_transfers_paused_warning),
            showCancelButton = false,
            forceRiceTopAppBar = true,
        )
    }
}

internal const val SYNC_ITEM_PROGRESS_BANNER_TAG = "sync_item_progress:banner"

@CombinedThemePreviews
@Composable
private fun SyncItemProgressBannerPreview() {
    AndroidThemeForPreviews {
        SyncItemProgressBanner(
            banner = SyncProgressBanner.Paused(SyncPauseReason.NoWifi),
            pauseAction = SyncPauseAction.Pause,
            onAction = {},
        )
    }
}
