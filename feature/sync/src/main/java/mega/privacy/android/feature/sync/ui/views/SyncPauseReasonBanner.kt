package mega.privacy.android.feature.sync.ui.views

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.banner.InlineWarningBanner
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Banner of the sync list that names the condition that pauses all syncs. [reason] comes from
 * the same use case that pauses the syncs, so the banner always agrees with the sync cards.
 */
@Composable
internal fun SyncPauseReasonBanner(
    reason: SyncPauseReason,
    modifier: Modifier = Modifier,
) {
    val bannerModifier = modifier.testTag(SYNC_PAUSE_REASON_BANNER_TAG)
    when (reason) {
        SyncPauseReason.LowBattery -> InlineWarningBanner(
            modifier = bannerModifier,
            body = stringResource(sharedR.string.general_message_sync_paused_low_battery_level),
            showCancelButton = false,
        )

        SyncPauseReason.BatterySaver -> InlineWarningBanner(
            modifier = bannerModifier,
            body = stringResource(sharedR.string.sync_list_sync_state_paused_battery_saver),
            showCancelButton = false,
        )

        SyncPauseReason.NoWifi -> InlineWarningBanner(
            modifier = bannerModifier,
            title = stringResource(sharedR.string.general_sync_warning_lost_wifi_title),
            body = stringResource(sharedR.string.general_sync_warning_lost_wifi_text),
            showCancelButton = false,
        )

        SyncPauseReason.NotCharging -> InlineWarningBanner(
            modifier = bannerModifier,
            body = stringResource(sharedR.string.sync_progress_banner_not_charging),
            showCancelButton = false,
        )
    }
}

@CombinedThemePreviews
@Composable
private fun SyncPauseReasonBannerPreview() {
    AndroidThemeForPreviews {
        SyncPauseReasonBanner(reason = SyncPauseReason.NotCharging)
    }
}

internal const val SYNC_PAUSE_REASON_BANNER_TAG = "sync_pause_reason_banner"
