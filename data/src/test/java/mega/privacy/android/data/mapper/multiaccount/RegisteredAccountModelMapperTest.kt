package mega.privacy.android.data.mapper.multiaccount

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.data.database.entity.multiaccount.RegisteredAccountEntity
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.account.RegisteredAccount
import mega.privacy.android.domain.entity.user.UserId
import org.junit.jupiter.api.Test

class RegisteredAccountModelMapperTest {

    private val underTest = RegisteredAccountModelMapper()

    private val entity = RegisteredAccountEntity(
        userHandle = 111L,
        email = "user@example.com",
        session = "session",
        fullName = "First Last",
        accountType = "PRO_I",
        lastLoginTime = 100L,
    )

    @Test
    fun `test that invoke maps the entity to an account`() {
        assertThat(underTest(entity)).isEqualTo(
            RegisteredAccount(
                userId = UserId(111L),
                email = "user@example.com",
                session = "session",
                fullName = "First Last",
                accountType = AccountType.PRO_I,
                lastLoginTime = 100L,
            )
        )
    }

    @Test
    fun `test that invoke reads an unknown account type as null`() {
        assertThat(underTest(entity.copy(accountType = "REMOVED_TYPE")).accountType).isNull()
    }

    @Test
    fun `test that invoke reads a missing account type as null`() {
        assertThat(underTest(entity.copy(accountType = null)).accountType).isNull()
    }
}
