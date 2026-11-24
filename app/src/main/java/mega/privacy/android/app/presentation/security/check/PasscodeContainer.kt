package mega.privacy.android.app.presentation.security.check

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mega.privacy.android.app.presentation.logout.LogoutConfirmationDialog
import mega.privacy.android.feature.passcode.check.PasscodeCheckViewModel
import mega.privacy.android.feature.passcode.check.model.PasscodeCheckState
import mega.privacy.android.feature.passcode.presentation.view.PasscodeLoadingView
import mega.privacy.android.feature.passcode.presentation.view.PasscodeView
import timber.log.Timber

/**
 * Passcode container
 *
 * @param passcodeUI
 * @param viewModel
 * @param canLock
 * @param loading
 * @param content
 */
@Composable
internal fun PasscodeContainer(
    passcodeUI: @Composable () -> Unit = {
        PasscodeView(
            logoutConfirmationDialog = { onDismissed ->
                LogoutConfirmationDialog(onDismissed = onDismissed)
            },
        )
    },
    viewModel: PasscodeCheckViewModel = hiltViewModel(),
    canLock: () -> Boolean = { true },
    loading: @Composable (() -> Unit) = { PasscodeLoadingView() },
    content: @Composable () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The lock screen removes the content from composition. The holder keeps the saveable state
    // of the content, so that the content (for example its navigation back stack and the
    // ViewModels scoped to it) is restored after unlock and is not created again.
    val saveableStateHolder = rememberSaveableStateHolder()

    LaunchedEffect(state) {
        Timber.d("PasscodeContainer: state changed: $state")
    }

    val showLockScreen = state is PasscodeCheckState.Locked && canLock()

    Box {
        when {
            state is PasscodeCheckState.Loading -> {
                Timber.d("PasscodeContainer: unlocked")
                loading()
            }

            showLockScreen -> {
                Timber.d("PasscodeContainer: canLock() == true, showing lock screen.")
                passcodeUI()
            }

            else -> saveableStateHolder.SaveableStateProvider(CONTENT_STATE_KEY) {
                content()
            }
        }
    }
}

private const val CONTENT_STATE_KEY = "PasscodeContainerContent"
