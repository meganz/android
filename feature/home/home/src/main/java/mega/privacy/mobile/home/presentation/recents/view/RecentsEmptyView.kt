package mega.privacy.mobile.home.presentation.recents.view

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.RecentsEmptyStateUploadButtonPressedEvent
import mega.privacy.mobile.home.presentation.home.widget.common.HomeWidgetEmptyAction
import mega.privacy.mobile.home.presentation.home.widget.common.HomeWidgetEmptyView

/**
 * Empty state of Recents on Home and on the Recents page: the shared widget empty view with an
 * "Upload" action.
 */
@Composable
internal fun RecentsEmptyView(
    modifier: Modifier = Modifier,
    onUploadClicked: () -> Unit,
) {
    HomeWidgetEmptyView(
        text = stringResource(sharedR.string.home_recents_empty_text_description),
        illustration = IconPackR.drawable.ic_recents,
        modifier = modifier,
        action = HomeWidgetEmptyAction(
            text = stringResource(sharedR.string.general_upload_label),
            onClick = {
                Analytics.tracker.trackEvent(RecentsEmptyStateUploadButtonPressedEvent)
                onUploadClicked()
            },
        ),
    )
}

@CombinedThemePreviews
@Composable
private fun RecentsEmptyViewPreview() {
    AndroidThemeForPreviews {
        RecentsEmptyView(
            onUploadClicked = {}
        )
    }
}

