package mega.privacy.android.feature.auth.presentation.accountswitch.model

import mega.privacy.android.shared.account.presentation.model.AvatarContent

/**
 * A registered account shown in the switch account sheet.
 *
 * It does not contain the session of the account, so that the session does not go into the UI
 * layer.
 *
 * @property handle Handle of the account.
 * @property displayName Full name of the account, or the email if the account has no name.
 * @property email Email of the account.
 * @property avatar Avatar shown next to the account.
 */
data class RegisteredAccountItem(
    val handle: String,
    val displayName: String,
    val email: String?,
    val avatar: AvatarContent,
)
