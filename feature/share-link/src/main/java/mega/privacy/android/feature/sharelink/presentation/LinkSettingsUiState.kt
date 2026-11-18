package mega.privacy.android.feature.sharelink.presentation

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.changepassword.PasswordStrength

/**
 * UI state for the Link settings editor screen.
 *
 * @property isExpiryAlreadySet Whether the link already had an expiry date when the screen opened,
 * so the expiry toggle starts on and Save only enables on an actual change or removal.
 * @property initialExpiryDate The existing expiry date, in UTC milliseconds, used as the baseline
 * for detecting an actual change; null when no expiry was set.
 * @property isPasswordAlreadySet Whether the link already had a password when the screen opened,
 * so the password toggle starts on and Save only enables on an actual change or removal.
 * @property initialPassword The existing plaintext password pre-filled for change/remove, used as
 * the baseline for detecting an actual change; null when no password was set.
 * @property isGradingPassword Whether the password being edited is still waiting for its first
 * grade. [passwordStrength] may hold the grade of the password this one replaces until then.
 * @property initialSeparateKeyEnabled The "separate link and key" preference when the screen
 * opened, used as the baseline for detecting an actual change.
 * @property isFolder Whether the node being edited is a folder, selecting the file/folder variant
 * of the link analytics events.
 * @property isAlbum Whether an album's link is being edited. The SDK supports neither expiry nor
 * password for album links, so those rows are not rendered at all — there is nothing to unlock and
 * no upgrade to offer, which is why this is not a Pro gate.
 * @property savedLink The link as it stands after a successful save, for the Share link screen to
 * put back on the clipboard alongside the confirmation. Null only when no link could be resolved at
 * all, in which case the save is silent rather than claiming a clipboard write that did not happen.
 */
@Stable
data class LinkSettingsUiState(
    val isLoading: Boolean = true,
    val isFolder: Boolean = false,
    val isAlbum: Boolean = false,
    val isSeparateKeyEnabled: Boolean = false,
    val initialSeparateKeyEnabled: Boolean = false,
    val isExpiryEnabled: Boolean = false,
    val expiryDate: Long? = null,
    val isExpiryAlreadySet: Boolean = false,
    val initialExpiryDate: Long? = null,
    val isPasswordEnabled: Boolean = false,
    val isPasswordAlreadySet: Boolean = false,
    val initialPassword: String? = null,
    val password: String? = null,
    val passwordStrength: PasswordStrength? = null,
    val isGradingPassword: Boolean = false,
    val accountType: AccountType? = null,
    val hasUnsavedChanges: Boolean = false,
    val isSaveEnabled: Boolean = false,
    val isSaving: Boolean = false,
    val savedLink: String? = null,
    val savedEvent: StateEvent = consumed,
    val errorEvent: StateEventWithContent<ShareLinkFailure> = consumed(),
) {
    /**
     * Whether the Pro-only rows (expiry, password) are locked for the current account — true for
     * free/unknown accounts, driving the "Pro" badge and (later) the disabled state.
     */
    val isProFeatureLocked: Boolean get() = accountType?.isPaid != true
}
