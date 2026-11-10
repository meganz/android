package mega.privacy.android.feature.pdfviewer.presentation.components

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

class PdfViewerTopBarScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PdfViewerTopBarExternalFile() {
        AndroidThemeForPreviews {
            PdfViewerTopBar(
                title = "Topic 2.pdf",
                onBack = {},
                onSearch = {},
                onOpenNodeOptions = {},
                showMoreAction = false,
                onSaveToMega = {},
                onShare = {},
            )
        }
    }
}
