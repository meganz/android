package mega.privacy.android.data.mapper.multiaccount

import mega.privacy.android.data.database.entity.multiaccount.RegisteredAccountEntity
import mega.privacy.android.domain.entity.account.RegisteredAccount
import javax.inject.Inject

/**
 * Maps a [RegisteredAccount] to the [RegisteredAccountEntity] that is stored.
 */
internal class RegisteredAccountEntityMapper @Inject constructor() {

    operator fun invoke(account: RegisteredAccount): RegisteredAccountEntity = with(account) {
        RegisteredAccountEntity(
            userHandle = userId.id,
            email = email,
            session = session,
            fullName = fullName,
            accountType = accountType?.name,
            lastLoginTime = lastLoginTime,
        )
    }
}
