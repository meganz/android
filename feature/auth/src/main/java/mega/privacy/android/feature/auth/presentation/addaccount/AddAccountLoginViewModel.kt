package mega.privacy.android.feature.auth.presentation.addaccount

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.account.AccountSession
import mega.privacy.android.feature.auth.presentation.login.model.LoginViewState
import javax.inject.Inject

/**
 * ViewModel of the login screen that adds another account to the account switcher.
 */
@HiltViewModel
internal class AddAccountLoginViewModel @Inject constructor() : ViewModel() {

    private val email = MutableStateFlow("")
    private val password = MutableStateFlow("")

    /**
     * State of the login view.
     */
    val uiState: StateFlow<LoginViewState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(email, password) { email, password ->
            LoginViewState(
                accountSession = AccountSession(email = email),
                password = password,
                isLoginRequired = true,
            )
        }.asUiStateFlow(viewModelScope, LoginViewState(isLoginRequired = true))
    }

    /**
     * Updates the typed email.
     */
    fun onEmailChanged(typedEmail: String) {
        email.value = typedEmail
    }

    /**
     * Updates the typed password.
     */
    fun onPasswordChanged(typedPassword: String) {
        password.value = typedPassword
    }
}
