package mega.privacy.android.core.nodecomponents.dialog.shortcut

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.extensions.LaunchedOnceEffect
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.nodecomponents.shortcut.HomeScreenShortcutPermission
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.HomeScreenShortcutPermissionDialogDisplayedEvent
import mega.privacy.mobile.analytics.event.HomeScreenShortcutPermissionDialogOpenSettingsButtonPressedEvent
import timber.log.Timber

/**
 * Explains that the device blocks Home screen shortcuts for the app and offers to open the
 * permission page.
 */
@Composable
fun HomeScreenShortcutPermissionDialog(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    LaunchedOnceEffect(Unit) {
        Analytics.tracker.trackEvent(HomeScreenShortcutPermissionDialogDisplayedEvent)
    }
    HomeScreenShortcutPermissionDialogBody(
        modifier = Modifier.testTag(HOME_SCREEN_SHORTCUT_PERMISSION_DIALOG_TAG),
        onOpenSettings = {
            Analytics.tracker.trackEvent(HomeScreenShortcutPermissionDialogOpenSettingsButtonPressedEvent)
            runCatching {
                context.startActivity(HomeScreenShortcutPermission(context).settingsIntent())
            }.onFailure { Timber.e(it, "Could not open the shortcut permission settings") }
            onDismiss()
        },
        onCancel = onDismiss,
    )
}

@Composable
private fun HomeScreenShortcutPermissionDialogBody(
    onOpenSettings: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BasicDialog(
        modifier = modifier,
        title = stringResource(sharedR.string.home_screen_shortcut_permission_dialog_title),
        description = stringResource(sharedR.string.home_screen_shortcut_permission_dialog_message),
        positiveButtonText = stringResource(sharedR.string.home_screen_shortcut_permission_dialog_open_settings),
        negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
        onPositiveButtonClicked = onOpenSettings,
        onNegativeButtonClicked = onCancel,
        onDismiss = onCancel,
    )
}

@CombinedThemePreviews
@Composable
private fun HomeScreenShortcutPermissionDialogBodyPreview() {
    AndroidThemeForPreviews {
        HomeScreenShortcutPermissionDialogBody(onOpenSettings = {}, onCancel = {})
    }
}

internal const val HOME_SCREEN_SHORTCUT_PERMISSION_DIALOG_TAG =
    "home_screen_shortcut_permission_dialog:dialog"
