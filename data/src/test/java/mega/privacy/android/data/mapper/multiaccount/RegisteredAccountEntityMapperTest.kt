package mega.privacy.android.data.mapper.multiaccount

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.data.database.entity.multiaccount.RegisteredAccountEntity
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.account.RegisteredAccount
import mega.privacy.android.domain.entity.user.UserId
import org.junit.jupiter.api.Test

class RegisteredAccountEntityMapperTest {

    private val underTest = RegisteredAccountEntityMapper()

    @Test
    fun `test that invoke maps the account to an entity`() {
        val account = RegisteredAccount(
            userId = UserId(111L),
            email = "user@example.com",
            session = "session",
            fullName = "First Last",
            accountType = AccountType.PRO_I,
            lastLoginTime = 100L,
        )

        assertThat(underTest(account)).isEqualTo(
            RegisteredAccountEntity(
                userHandle = 111L,
                email = "user@example.com",
                session = "session",
                fullName = "First Last",
                accountType = "PRO_I",
                lastLoginTime = 100L,
            )
        )
    }
}
