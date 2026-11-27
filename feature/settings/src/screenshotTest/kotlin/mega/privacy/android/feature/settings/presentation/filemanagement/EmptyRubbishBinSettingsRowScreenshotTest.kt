package mega.privacy.android.feature.settings.presentation.filemanagement

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemeScreenshotPreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.settings.presentation.filemanagement.model.EmptyRubbishBinSettingsUiState

class EmptyRubbishBinSettingsRowScreenshotTest {

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun EmptyRubbishBinSettingsRowWithSize() {
        AndroidThemeForPreviews {
            EmptyRubbishBinSettingsRow(
                uiState = EmptyRubbishBinSettingsUiState(
                    usedRubbishInBytes = 1_288_490_189L,
                    isConnected = true,
                ),
                onEmptyRubbishBinConfirmed = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun EmptyRubbishBinSettingsRowCalculating() {
        AndroidThemeForPreviews {
            EmptyRubbishBinSettingsRow(
                uiState = EmptyRubbishBinSettingsUiState(
                    usedRubbishInBytes = null,
                    isConnected = true,
                ),
                onEmptyRubbishBinConfirmed = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun EmptyRubbishBinConfirmationDialogDefault() {
        AndroidThemeForPreviews {
            EmptyRubbishBinConfirmationDialog(onConfirm = {}, onDismiss = {})
        }
    }
}
