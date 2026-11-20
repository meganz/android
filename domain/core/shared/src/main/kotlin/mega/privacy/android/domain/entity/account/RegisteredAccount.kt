package mega.privacy.android.domain.entity.account

import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.user.UserId

/**
 * An account that was signed in on this device and can be switched to. [userId] identifies
 * the account; the email and the name can change.
 *
 * @property userId User handle of the account.
 * @property email Email of the account when it was last signed in.
 * @property session Session of the account.
 * @property fullName Full name of the account, or null when unknown.
 * @property accountType Account type seen when the account was last signed in, or null when unknown.
 * @property lastLoginTime Time of the last login of the account, in milliseconds since the epoch.
 */
data class RegisteredAccount(
    val userId: UserId,
    val email: String,
    val session: String,
    val fullName: String?,
    val accountType: AccountType?,
    val lastLoginTime: Long,
) {
    // Leaves out the session, email and name, so that logging an account does not leak them.
    override fun toString(): String = "RegisteredAccount(userId=${userId.id}, " +
        "accountType=$accountType, lastLoginTime=$lastLoginTime)"
}
