package mega.privacy.android.feature.auth.presentation.addaccount

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.account.AccountSession
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(CoroutineMainDispatcherExtension::class)
class AddAccountLoginViewModelTest {

    private lateinit var underTest: AddAccountLoginViewModel

    @BeforeEach
    fun setUp() {
        underTest = AddAccountLoginViewModel()
    }

    @Test
    fun `test that initial state shows the empty login form`() = runTest {
        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.isLoginRequired).isTrue()
            assertThat(state.accountSession?.email.orEmpty()).isEmpty()
            assertThat(state.password.orEmpty()).isEmpty()
        }
    }

    @Test
    fun `test that onEmailChanged updates the email in the state`() = runTest {
        underTest.uiState.test {
            awaitItem()
            underTest.onEmailChanged("john.doe@example.com")

            assertThat(expectMostRecentItem().accountSession)
                .isEqualTo(AccountSession(email = "john.doe@example.com"))
        }
    }

    @Test
    fun `test that onPasswordChanged updates the password in the state`() = runTest {
        underTest.uiState.test {
            awaitItem()
            underTest.onPasswordChanged("Password")

            assertThat(expectMostRecentItem().password).isEqualTo("Password")
        }
    }
}
