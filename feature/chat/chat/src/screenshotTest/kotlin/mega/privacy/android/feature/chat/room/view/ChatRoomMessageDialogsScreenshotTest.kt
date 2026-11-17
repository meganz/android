package mega.privacy.android.feature.chat.room.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshot tests for the dialogs of the message actions of the chat room.
 */
class ChatRoomMessageDialogsScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun DeleteMessagesDialogSeveralMessages() {
        AndroidThemeForPreviews {
            DeleteMessagesDialog(
                messagesCount = 2,
                texts = previewChatRoomDialogTexts(),
                onConfirm = {},
                onDismiss = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ForeignStorageOverQuota() {
        AndroidThemeForPreviews {
            ForeignStorageOverQuotaDialog(onDismiss = {})
        }
    }
}
