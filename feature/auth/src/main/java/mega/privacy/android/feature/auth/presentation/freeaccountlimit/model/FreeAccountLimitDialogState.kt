package mega.privacy.android.feature.auth.presentation.freeaccountlimit.model

/**
 * The dialog that the free account limit overlay shows, one at a time.
 * The caller changes the state in the overlay callbacks, starting from [Limit].
 */
sealed interface FreeAccountLimitDialogState {

    /**
     * The free account limit dialog.
     *
     * @property reason Why more than one free account is in the account switcher. It selects the
     * title and the description, while the buttons are the same for every reason.
     */
    data class Limit(val reason: FreeAccountLimitReason) : FreeAccountLimitDialogState

    /**
     * The confirmation of the removal of the other free account.
     *
     * @property otherFreeAccountEmail Email of the other free account.
     */
    data class RemoveConfirmation(val otherFreeAccountEmail: String) : FreeAccountLimitDialogState

    /**
     * The confirmation of the logout of the current account and the switch back to the previous
     * account.
     *
     * @property currentAccountEmail Email of the account that the user uses now.
     * @property previousAccountEmail Email of the account that the app switches back to.
     */
    data class LogOutConfirmation(
        val currentAccountEmail: String,
        val previousAccountEmail: String,
    ) : FreeAccountLimitDialogState

    /**
     * A progress dialog while the caller removes the other free account or switches back to the
     * previous account. It cannot be closed, so that the app stays blocked and the confirmation
     * cannot be sent twice.
     */
    data object Processing : FreeAccountLimitDialogState
}
