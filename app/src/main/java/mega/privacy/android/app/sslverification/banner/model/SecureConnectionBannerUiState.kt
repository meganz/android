package mega.privacy.android.app.sslverification.banner.model

import androidx.compose.runtime.Stable

/**
 * UI state for the secure connection banner in the app shell.
 */
@Stable
sealed interface SecureConnectionBannerUiState {

    /**
     * The API connection is verified, so the banner is not shown.
     */
    data object Hidden : SecureConnectionBannerUiState

    /**
     * The API connection cannot be verified, so the banner is shown with a Retry action.
     */
    data object Visible : SecureConnectionBannerUiState
}
