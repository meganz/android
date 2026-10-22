package mega.privacy.android.feature.pdfviewer.presentation

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionHandler
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfViewerError

class PdfViewerScreenScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PdfViewerScreenError() {
        AndroidThemeForPreviews {
            ErrorScreen()
        }
    }

    @PreviewTest
    @LandscapeThemePreviews
    @Composable
    fun PdfViewerScreenErrorLandscape() {
        AndroidThemeForPreviews {
            ErrorScreen()
        }
    }

    @Composable
    private fun ErrorScreen() {
        PdfViewerScreen(
            uiState = PdfViewerState(
                isLoading = false,
                title = "Document.pdf",
                error = PdfViewerError.FileNotFound,
            ),
            onBack = {},
            onMoreClicked = {},
            onPageChanged = { _, _ -> },
            onLoadComplete = {},
            onError = {},
            onSubmitPassword = {},
            onDismissPasswordDialog = {},
            onPasswordInputChanged = {},
            onRetry = {},
            onUploadToCloudDrive = {},
            onActivateSearch = {},
            onDeactivateSearch = {},
            onSearchQueryChanged = {},
            onNavigateToNextMatch = {},
            onNavigateToPreviousMatch = {},
            bottomBarActions = emptyList(),
            singleNodeActionHandler = SingleNodeActionHandler { _, _ -> },
        )
    }
}

@Preview(name = "1-Dark theme", widthDp = 640, heightDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "2-Light theme", widthDp = 640, heightDp = 360, uiMode = Configuration.UI_MODE_NIGHT_NO)
internal annotation class LandscapeThemePreviews
