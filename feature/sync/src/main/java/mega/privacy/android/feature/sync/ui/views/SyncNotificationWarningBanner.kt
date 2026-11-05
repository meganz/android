package mega.privacy.android.feature.sync.ui.views

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.banner.InlineErrorBanner
import mega.privacy.android.feature.sync.domain.entity.SyncNotificationType
import mega.privacy.android.feature.sync.ui.SyncMonitorState
import mega.privacy.android.shared.resources.R as sharedResR


/**
 * Banner to show sync notification warning. [SyncPauseReasonBanner] shows the conditions that
 * pause the syncs.
 */
@Composable
internal fun SyncNotificationWarningBanner(
    state: SyncMonitorState,
    modifier: Modifier = Modifier,
) {
    state.displayNotification?.let {
        if (it.syncNotificationType == SyncNotificationType.CHANGE_SYNC_ROOT) {
            InlineErrorBanner(
                modifier = modifier,
                title = stringResource(sharedResR.string.sync_change_root_uri_warning_title),
                body = null,
                showCancelButton = false,
            )
        }
    }
}
