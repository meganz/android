package mega.privacy.android.data.mapper.multiaccount

import mega.privacy.android.data.database.entity.multiaccount.RegisteredAccountEntity
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.account.RegisteredAccount
import mega.privacy.android.domain.entity.user.UserId
import javax.inject.Inject

/**
 * Maps a stored [RegisteredAccountEntity] to a [RegisteredAccount].
 */
internal class RegisteredAccountModelMapper @Inject constructor() {

    operator fun invoke(entity: RegisteredAccountEntity): RegisteredAccount = with(entity) {
        RegisteredAccount(
            userId = UserId(userHandle),
            email = email,
            session = session,
            fullName = fullName,
            // A type that was renamed or removed is read as unknown.
            accountType = accountType?.let { name -> AccountType.entries.firstOrNull { it.name == name } },
            lastLoginTime = lastLoginTime,
        )
    }
}
