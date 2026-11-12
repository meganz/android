package mega.privacy.android.feature.cloudexplorer.presentation.selectsyncfolder

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Dialog asking the user to disable battery optimization so syncs can run in the background.
 */
@Composable
internal fun DisableBatteryOptimizationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    BasicDialog(
        title = stringResource(sharedR.string.sync_dialog_battery_optimization_title),
        description = stringResource(sharedR.string.sync_battery_optimisation_banner),
        positiveButtonText = stringResource(sharedR.string.general_allow_button),
        onPositiveButtonClicked = onConfirm,
        negativeButtonText = stringResource(sharedR.string.general_do_not_allow_button),
        onNegativeButtonClicked = onDismiss,
        onDismiss = onDismiss,
    )
}

@Preview
@Composable
private fun DisableBatteryOptimizationDialogPreview() {
    AndroidThemeForPreviews {
        DisableBatteryOptimizationDialog(
            onConfirm = {},
            onDismiss = {},
        )
    }
}
