package mega.privacy.android.domain.entity.account

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.user.UserId
import org.junit.jupiter.api.Test

class RegisteredAccountTest {

    @Test
    fun `test that toString does not contain the session, email or name`() {
        val account = RegisteredAccount(
            userId = UserId(111L),
            email = "user@example.com",
            session = "secret-session",
            fullName = "First Last",
            accountType = AccountType.PRO_I,
            lastLoginTime = 100L,
        )

        assertThat(account.toString())
            .isEqualTo("RegisteredAccount(userId=111, accountType=PRO_I, lastLoginTime=100)")
    }
}
