package mega.privacy.android.shared.account.accountswitch

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.user.UserId
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PendingAccountSwitchTest {

    private lateinit var underTest: PendingAccountSwitch

    @BeforeEach
    fun setUp() {
        underTest = PendingAccountSwitch()
    }

    @Test
    fun `test that consume returns the target once`() {
        underTest.set(session = SESSION, userId = USER_ID)

        assertThat(underTest.consume())
            .isEqualTo(PendingAccountSwitch.Target(session = SESSION, userId = USER_ID))
        assertThat(underTest.consume()).isNull()
        assertThat(underTest.peek()).isNull()
    }

    @Test
    fun `test that peek does not consume the target`() {
        underTest.set(session = SESSION, userId = USER_ID)

        assertThat(underTest.peek()).isNotNull()
        assertThat(underTest.consume()).isNotNull()
    }

    @Test
    fun `test that discard clears the same target`() {
        underTest.set(session = SESSION, userId = USER_ID)
        val target = underTest.peek()!!

        underTest.discard(target)

        assertThat(underTest.peek()).isNull()
    }

    @Test
    fun `test that discard keeps a newer target with the same values`() {
        underTest.set(session = SESSION, userId = USER_ID)
        val oldTarget = underTest.peek()!!
        underTest.set(session = SESSION, userId = USER_ID)

        underTest.discard(oldTarget)

        assertThat(underTest.peek()).isNotNull()
    }

    @Test
    fun `test that toString of the target does not contain the session`() {
        val target = PendingAccountSwitch.Target(session = SESSION, userId = USER_ID)

        assertThat(target.toString()).doesNotContain(SESSION)
        assertThat(target.toString()).contains(USER_ID.id.toString())
    }

    private companion object {
        const val SESSION = "secret-session"
        val USER_ID = UserId(222L)
    }
}
