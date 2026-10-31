package mega.privacy.android.feature.auth.presentation.login.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.auth.presentation.login.model.MultiFactorAuthState

/**
 * Screenshot tests for [NewTwoFactorAuthentication], covering the step before the first check and
 * after a wrong code.
 */
class TwoFactorAuthenticationScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun TwoFactorAuthenticationDefault() {
        Content(multiFactorAuthState = null)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun TwoFactorAuthenticationWrongCode() {
        Content(multiFactorAuthState = MultiFactorAuthState.Failed)
    }

    @Composable
    private fun Content(multiFactorAuthState: MultiFactorAuthState?) {
        AndroidThemeForPreviews {
            NewTwoFactorAuthentication(
                multiFactorAuthState = multiFactorAuthState,
                on2FAChanged = {},
                onLostAuthenticatorDevice = {},
            )
        }
    }
}
