package mega.privacy.android.feature.settings.presentation.filemanagement

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemeScreenshotPreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.settings.presentation.filemanagement.model.FileVersioningSettingsUiState

class FileVersioningSettingsRowScreenshotTest {

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun FileVersioningSettingsRowOn() {
        AndroidThemeForPreviews {
            FileVersioningSettingsRow(
                uiState = FileVersioningSettingsUiState.Data(
                    isFileVersioningEnabled = true,
                    isConnected = true,
                ),
                onFileVersioningChanged = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun FileVersioningSettingsRowOff() {
        AndroidThemeForPreviews {
            FileVersioningSettingsRow(
                uiState = FileVersioningSettingsUiState.Data(
                    isFileVersioningEnabled = false,
                    isConnected = true,
                ),
                onFileVersioningChanged = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun FileVersioningSettingsRowOffline() {
        AndroidThemeForPreviews {
            FileVersioningSettingsRow(
                uiState = FileVersioningSettingsUiState.Data(
                    isFileVersioningEnabled = true,
                    isConnected = false,
                ),
                onFileVersioningChanged = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun DisableFileVersioningConfirmationDialogDefault() {
        AndroidThemeForPreviews {
            DisableFileVersioningConfirmationDialog(onConfirm = {}, onDismiss = {})
        }
    }
}
