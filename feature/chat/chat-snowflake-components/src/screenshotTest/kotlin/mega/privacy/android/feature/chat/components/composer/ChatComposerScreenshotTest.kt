package mega.privacy.android.feature.chat.components.composer

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshot tests for the chat composer: the text field, the edit message header and the
 * toolbar with an empty, a short, a long and an edited message.
 */
class ChatComposerScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatTextFieldPlaceholder() {
        AndroidThemeForPreviews {
            ChatTextField(
                state = rememberTextFieldState(),
                isExpanded = false,
                isEmojiPickerShown = false,
                onEmojiClick = {},
                placeholder = "Message",
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatTextFieldEmojiPickerShown() {
        AndroidThemeForPreviews {
            ChatTextField(
                state = rememberTextFieldState("Hello world"),
                isExpanded = false,
                isEmojiPickerShown = true,
                onEmojiClick = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatEditMessageViewLongContent() {
        AndroidThemeForPreviews {
            ChatEditMessageView(
                title = "Edit message",
                content = "This message is too long to show on one line in the header ".repeat(2),
                onCloseEditing = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatInputTextToolbarEmpty() {
        Toolbar(text = "")
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatInputTextToolbarWithText() {
        Toolbar(text = "Hello world")
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatInputTextToolbarLongText() {
        Toolbar(text = "abc ".repeat(40))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatInputTextToolbarEditing() {
        Toolbar(text = "Hello world", editingMessageContent = "This is a message")
    }

    @Composable
    private fun Toolbar(text: String, editingMessageContent: String? = null) {
        AndroidThemeForPreviews {
            ChatInputTextToolbar(
                state = rememberTextFieldState(text),
                placeholder = "Write message to “Team”…",
                showEmojiPicker = false,
                onAttachmentClick = {},
                onSendClick = {},
                onEmojiClick = {},
                onVoiceClipEvent = {},
                onRecordAudioPermissionDenied = {},
                slideToCancelText = "Slide to cancel",
                tapAndHoldHintText = "Tap and hold to record",
                editMessageTitle = "Edit message",
                editingMessageContent = editingMessageContent,
            )
        }
    }
}
