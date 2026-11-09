package mega.privacy.android.feature.texteditor.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.texteditor.components.csv.CsvDiagnostic

class CsvBannersScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CsvBanners() {
        AndroidThemeForPreviews {
            Column {
                CsvDiagnosticsBanner(
                    diagnostic = CsvDiagnostic.InconsistentColumns(line = 3),
                    onDismiss = {},
                )
                CsvDiagnosticsBanner(
                    diagnostic = CsvDiagnostic.UnclosedQuote(line = 41),
                    onDismiss = {},
                )
                CsvTooManyColumnsBanner(onDismiss = {})
                CsvTooLargeToEditBanner(onDismiss = {})
            }
        }
    }
}
