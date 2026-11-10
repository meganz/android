package mega.privacy.android.app.sslverification.banner

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.components.LocalMegaScaffoldTopBanner
import mega.android.core.ui.components.MegaScaffold
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.app.R
import mega.privacy.android.app.appstate.global.call.AppShellTopBanners
import mega.privacy.android.app.sslverification.banner.model.SecureConnectionBannerUiState
import mega.privacy.android.feature.chat.components.ReturnToCallBanner

/**
 * Screenshot tests for the secure connection banner, alone and stacked above the return-to-call
 * banner beneath a top app bar, as the app-shell scaffold shows them.
 */
class SecureConnectionBannerScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SecureConnectionBanner() {
        AndroidThemeForPreviews {
            SecureConnectionBannerContent(
                uiState = SecureConnectionBannerUiState.Visible,
                onRetry = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SecureConnectionBannerAboveReturnToCallBanner() {
        AndroidThemeForPreviews {
            CompositionLocalProvider(
                LocalMegaScaffoldTopBanner provides {
                    AppShellTopBanners(
                        secureConnectionBanner = {
                            SecureConnectionBannerContent(
                                uiState = SecureConnectionBannerUiState.Visible,
                                onRetry = {},
                            )
                        },
                        ongoingCallBanner = {
                            ReturnToCallBanner(
                                text = stringResource(id = R.string.call_in_progress_layout),
                                elapsed = null,
                                onClick = {},
                            )
                        },
                    )
                }
            ) {
                Box(modifier = Modifier.height(320.dp)) {
                    MegaScaffold(
                        topBar = {
                            MegaTopAppBar(
                                title = "Cloud drive",
                                navigationType = AppBarNavigationType.Back {},
                            )
                        },
                    ) {}
                }
            }
        }
    }
}
