package mega.privacy.android.feature.auth.presentation.freeaccountlimit.view

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.components.dialogs.BasicDialogButton
import mega.android.core.ui.components.dialogs.BasicSpinnerDialog
import mega.android.core.ui.components.dialogs.VERTICAL
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.auth.presentation.freeaccountlimit.model.FreeAccountLimitDialogState
import mega.privacy.android.feature.auth.presentation.freeaccountlimit.model.FreeAccountLimitReason
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Blocks the app while more than one free account is in the account switcher.
 *
 * It shows the dialog of [state], and a tap outside closes none of them.
 * The overlay does not change [state]; the caller sets it in the callbacks.
 *
 * @param state The dialog to show.
 * @param onRemoveOtherFreeAccountClicked Called when the remove other free account button of the
 * free account limit dialog is clicked.
 * @param onLogOutClicked Called when the log out button of the free account limit dialog is
 * clicked.
 * @param onUpgradeClicked Called when the upgrade button of the free account limit dialog is
 * clicked.
 * @param onRemoveConfirmed Called when the remove button of the remove confirmation is clicked.
 * @param onLogOutConfirmed Called when the log out button of the logout confirmation is clicked.
 * @param onConfirmationCancelled Called when the cancel button of a confirmation is clicked, or
 * when the back key is pressed while a confirmation shows.
 */
@Composable
fun FreeAccountLimitOverlay(
    state: FreeAccountLimitDialogState,
    onRemoveOtherFreeAccountClicked: () -> Unit,
    onLogOutClicked: () -> Unit,
    onUpgradeClicked: () -> Unit,
    onRemoveConfirmed: () -> Unit,
    onLogOutConfirmed: () -> Unit,
    onConfirmationCancelled: () -> Unit,
) {
    when (state) {
        is FreeAccountLimitDialogState.Limit -> FreeAccountLimitDialog(
            reason = state.reason,
            onRemoveOtherFreeAccountClicked = onRemoveOtherFreeAccountClicked,
            onLogOutClicked = onLogOutClicked,
            onUpgradeClicked = onUpgradeClicked,
        )

        is FreeAccountLimitDialogState.RemoveConfirmation -> FreeAccountLimitRemoveDialog(
            otherFreeAccountEmail = state.otherFreeAccountEmail,
            onRemoveClicked = onRemoveConfirmed,
            onCancelClicked = onConfirmationCancelled,
        )

        is FreeAccountLimitDialogState.LogOutConfirmation -> FreeAccountLimitLogOutDialog(
            currentAccountEmail = state.currentAccountEmail,
            previousAccountEmail = state.previousAccountEmail,
            onLogOutClicked = onLogOutConfirmed,
            onCancelClicked = onConfirmationCancelled,
        )

        FreeAccountLimitDialogState.Processing -> BasicSpinnerDialog(
            modifier = Modifier.testTag(FreeAccountLimitOverlayTestTags.PROCESSING),
        )
    }
}

/**
 * Dialog that tells the user that only one free account can be in the account switcher. [reason]
 * selects the title and the description. The back key and a tap outside do not close it, because
 * the user must select one of the buttons.
 */
@Composable
internal fun FreeAccountLimitDialog(
    reason: FreeAccountLimitReason,
    onRemoveOtherFreeAccountClicked: () -> Unit,
    onLogOutClicked: () -> Unit,
    onUpgradeClicked: () -> Unit,
) {
    val buttons = persistentListOf(
        BasicDialogButton(
            text = stringResource(
                sharedR.string.switch_account_free_limit_dialog_remove_other_free_account_button
            ),
            onClick = onRemoveOtherFreeAccountClicked,
        ),
        BasicDialogButton(
            text = stringResource(sharedR.string.switch_account_free_limit_dialog_log_out_button),
            onClick = onLogOutClicked,
        ),
        BasicDialogButton(
            text = stringResource(sharedR.string.switch_account_free_limit_dialog_upgrade_button),
            onClick = onUpgradeClicked,
        ),
    )

    BasicDialog(
        modifier = Modifier.testTag(FreeAccountLimitOverlayTestTags.DIALOG),
        title = stringResource(titleOf(reason)),
        description = stringResource(descriptionOf(reason)),
        buttons = buttons,
        onDismissRequest = {},
        dismissOnClickOutside = false,
        dismissOnBackPress = false,
        buttonDirection = VERTICAL,
    )
}

@StringRes
private fun titleOf(reason: FreeAccountLimitReason) = when (reason) {
    FreeAccountLimitReason.AccountAdded -> sharedR.string.switch_account_free_limit_dialog_title
    FreeAccountLimitReason.ProPlanExpired ->
        sharedR.string.switch_account_free_limit_expired_dialog_title
}

@StringRes
private fun descriptionOf(reason: FreeAccountLimitReason) = when (reason) {
    FreeAccountLimitReason.AccountAdded ->
        sharedR.string.switch_account_free_limit_dialog_description

    FreeAccountLimitReason.ProPlanExpired ->
        sharedR.string.switch_account_free_limit_expired_dialog_description
}

/**
 * Dialog that asks the user to confirm the logout of the current account and the switch back to
 * the previous account. The back key does the same as the cancel button, and a tap outside does
 * not close it.
 */
@Composable
internal fun FreeAccountLimitLogOutDialog(
    currentAccountEmail: String,
    previousAccountEmail: String,
    onLogOutClicked: () -> Unit,
    onCancelClicked: () -> Unit,
) {
    BasicDialog(
        modifier = Modifier.testTag(FreeAccountLimitOverlayTestTags.LOG_OUT_DIALOG),
        title = stringResource(
            sharedR.string.switch_account_free_limit_log_out_dialog_title,
            currentAccountEmail,
        ),
        description = stringResource(
            sharedR.string.switch_account_free_limit_log_out_dialog_description,
            previousAccountEmail,
        ),
        buttons = persistentListOf(
            BasicDialogButton(
                text = stringResource(sharedR.string.action_logout),
                onClick = onLogOutClicked,
            ),
            BasicDialogButton(
                text = stringResource(sharedR.string.general_dialog_cancel_button),
                onClick = onCancelClicked,
            ),
        ),
        onDismissRequest = onCancelClicked,
        dismissOnClickOutside = false,
        buttonDirection = VERTICAL,
    )
}

/**
 * Dialog that asks the user to confirm the removal of the other free account. The back key does
 * the same as the cancel button, and a tap outside does not close it.
 */
@Composable
internal fun FreeAccountLimitRemoveDialog(
    otherFreeAccountEmail: String,
    onRemoveClicked: () -> Unit,
    onCancelClicked: () -> Unit,
) {
    BasicDialog(
        modifier = Modifier.testTag(FreeAccountLimitOverlayTestTags.REMOVE_DIALOG),
        title = stringResource(
            sharedR.string.switch_account_free_limit_remove_dialog_title,
            otherFreeAccountEmail,
        ),
        description = stringResource(
            sharedR.string.switch_account_free_limit_remove_dialog_description
        ),
        buttons = persistentListOf(
            BasicDialogButton(
                text = stringResource(sharedR.string.general_remove),
                onClick = onRemoveClicked,
            ),
            BasicDialogButton(
                text = stringResource(sharedR.string.general_dialog_cancel_button),
                onClick = onCancelClicked,
            ),
        ),
        onDismissRequest = onCancelClicked,
        dismissOnClickOutside = false,
        buttonDirection = VERTICAL,
    )
}

/**
 * Test tags of [FreeAccountLimitOverlay].
 */
object FreeAccountLimitOverlayTestTags {
    private const val FREE_ACCOUNT_LIMIT = "free_account_limit"
    const val DIALOG = "$FREE_ACCOUNT_LIMIT:dialog"
    const val LOG_OUT_DIALOG = "$FREE_ACCOUNT_LIMIT:log_out_dialog"
    const val REMOVE_DIALOG = "$FREE_ACCOUNT_LIMIT:remove_dialog"
    const val PROCESSING = "$FREE_ACCOUNT_LIMIT:processing"
}

@CombinedThemePreviews
@Composable
private fun FreeAccountLimitDialogPreview() {
    AndroidThemeForPreviews {
        FreeAccountLimitDialog(
            reason = FreeAccountLimitReason.AccountAdded,
            onRemoveOtherFreeAccountClicked = {},
            onLogOutClicked = {},
            onUpgradeClicked = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun FreeAccountLimitLogOutDialogPreview() {
    AndroidThemeForPreviews {
        FreeAccountLimitLogOutDialog(
            currentAccountEmail = "new.account@mega.io",
            previousAccountEmail = "previous.account@mega.io",
            onLogOutClicked = {},
            onCancelClicked = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun FreeAccountLimitRemoveDialogPreview() {
    AndroidThemeForPreviews {
        FreeAccountLimitRemoveDialog(
            otherFreeAccountEmail = "other.account@mega.io",
            onRemoveClicked = {},
            onCancelClicked = {},
        )
    }
}
