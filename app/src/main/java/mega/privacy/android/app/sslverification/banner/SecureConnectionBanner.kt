package mega.privacy.android.app.sslverification.banner

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mega.android.core.ui.components.banner.TopErrorBanner
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.app.R
import mega.privacy.android.app.sslverification.banner.model.SecureConnectionBannerUiState
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Global secure connection banner for the app shell, to be provided through
 * [mega.android.core.ui.components.LocalMegaScaffoldTopBanner] so each screen's scaffold renders
 * it beneath its own top bar.
 *
 * The state is collected once by the caller, so every scaffold shares it instead of each nav entry
 * creating its own [SecureConnectionBannerViewModel].
 */
@Composable
fun rememberSecureConnectionBanner(): @Composable () -> Unit {
    val viewModel = hiltViewModel<SecureConnectionBannerViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    return remember<@Composable () -> Unit>(viewModel) {
        {
            SecureConnectionBannerContent(
                uiState = uiState,
                onRetry = viewModel::onRetry,
            )
        }
    }
}

@Composable
internal fun SecureConnectionBannerContent(
    uiState: SecureConnectionBannerUiState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (uiState is SecureConnectionBannerUiState.Visible) {
        TopErrorBanner(
            body = null,
            showCancelButton = false,
            modifier = modifier.testTag(SECURE_CONNECTION_BANNER_TAG),
            title = stringResource(id = sharedR.string.ssl_error_dialog_secure_connection_failed_title),
            actionButtonText = stringResource(id = R.string.general_retry),
            forceRiceTopAppBar = true,
            onActionButtonClick = onRetry,
        )
    }
}

@CombinedThemePreviews
@Composable
private fun SecureConnectionBannerContentPreview() {
    AndroidThemeForPreviews {
        SecureConnectionBannerContent(
            uiState = SecureConnectionBannerUiState.Visible,
            onRetry = {},
        )
    }
}

internal const val SECURE_CONNECTION_BANNER_TAG = "secure_connection_banner"
