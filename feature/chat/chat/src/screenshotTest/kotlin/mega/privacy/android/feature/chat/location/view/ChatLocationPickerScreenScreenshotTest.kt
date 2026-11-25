package mega.privacy.android.feature.chat.location.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemeScreenshotPreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshot tests for [ChatLocationPickerScreen]: the options to send the location of the
 * device and the place at the pin, and the title when the user changes the location of a location
 * message.
 *
 * A placeholder stands for the map, because the screenshot tests cannot draw the map. The
 * dialogs are not covered, because a dialog shows in its own window, which the screenshot tests
 * do not capture.
 */
class ChatLocationPickerScreenScreenshotTest {

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ChatLocationPickerSendOptions() {
        AndroidThemeForPreviews {
            ChatLocationPickerScreen(
                uiState = previewChatLocationPickerUiState(),
                texts = previewChatLocationPickerTexts(),
                isLocationServiceEnabled = true,
                isSending = false,
                isEditing = false,
                onBack = {},
                onEnableGeolocation = {},
                onOpenLocationSettings = {},
                onSendLocation = {},
                map = { ChatLocationMapPlaceholder() },
            )
        }
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ChatLocationPickerEditLocation() {
        AndroidThemeForPreviews {
            ChatLocationPickerScreen(
                uiState = previewChatLocationPickerUiState(),
                texts = previewChatLocationPickerTexts(),
                isLocationServiceEnabled = true,
                isSending = false,
                isEditing = true,
                onBack = {},
                onEnableGeolocation = {},
                onOpenLocationSettings = {},
                onSendLocation = {},
                map = { ChatLocationMapPlaceholder() },
            )
        }
    }
}
