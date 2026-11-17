package mega.privacy.android.app.presentation.settings.camerauploads

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.settings.SettingsNavigationItem
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.RootSettingsOrdinal
import mega.privacy.android.navigation.contract.settings.RootSettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.destination.SettingsCameraUploadsNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.CameraUploadsSettingsItemSelectedEvent

/**
 * Row of the settings landing screen that opens the Camera uploads settings screen.
 */
internal object CameraUploadsSettingsItem : SettingsItem {
    override val key = CAMERA_UPLOADS_SETTINGS_ITEM_KEY
    override val preferredOrdinal = RootSettingsOrdinal.CAMERA_UPLOADS
    override val section = RootSettingsSection.Features

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        CameraUploadsSettingsRow(
            modifier = modifier,
            onClick = {
                Analytics.tracker.trackEvent(CameraUploadsSettingsItemSelectedEvent)
                navigationHandler.navigate(SettingsCameraUploadsNavKey())
            },
        )
    }
}

@Composable
internal fun CameraUploadsSettingsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsNavigationItem(
        key = CAMERA_UPLOADS_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.general_camera_uploads),
        modifier = modifier,
        onClicked = { onClick() },
    )
}

internal const val CAMERA_UPLOADS_SETTINGS_ITEM_KEY = "camera_uploads"

@CombinedThemePreviews
@Composable
private fun CameraUploadsSettingsRowPreview() {
    AndroidThemeForPreviews {
        CameraUploadsSettingsRow(onClick = {})
    }
}
