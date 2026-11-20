package mega.privacy.android.data.database.entity.multiaccount

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class RegisteredAccountEntityTest {

    @Test
    fun `test that toString does not contain the session, email or name`() {
        val entity = RegisteredAccountEntity(
            userHandle = 111L,
            email = "user@example.com",
            session = "secret-session",
            fullName = "First Last",
            accountType = "PRO_I",
            lastLoginTime = 100L,
        )

        assertThat(entity.toString())
            .isEqualTo("RegisteredAccountEntity(userHandle=111, accountType=PRO_I, lastLoginTime=100)")
    }
}
