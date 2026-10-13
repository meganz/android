package mega.privacy.android.feature.chat.components.composer

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.chat.components.composer.recorder.VOICE_CLIP_RECORDER_BUTTON_TAG
import mega.privacy.android.feature.chat.components.emoji.TEST_TAG_CHAT_EMOJI_PICKER
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatInputTextToolbarTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `test that onAttachmentClick is called when the user taps the attachment button`() {
        var isClicked = false
        initComposeRuleContent(onAttachmentClick = { isClicked = true })

        composeRule.onNodeWithTag(CHAT_INPUT_TEXT_TOOLBAR_ATTACHMENT_TAG).performClick()

        assertThat(isClicked).isTrue()
    }

    @Test
    fun `test that the placeholder shows when the text is empty`() {
        initComposeRuleContent(text = "")

        composeRule.onNodeWithText(PLACEHOLDER).assertExists()
    }

    @Test
    fun `test that the text shows and the placeholder hides when the text is not empty`() {
        initComposeRuleContent(text = "Hello world")

        composeRule.onNodeWithText("Hello world").assertExists()
        composeRule.onNodeWithText(PLACEHOLDER).assertDoesNotExist()
    }

    @Test
    fun `test that the record button shows instead of send when the text is empty`() {
        initComposeRuleContent(text = "")

        composeRule.onNodeWithTag(VOICE_CLIP_RECORDER_BUTTON_TAG).assertExists()
        composeRule.onNodeWithTag(CHAT_INPUT_TEXT_TOOLBAR_SEND_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that send shows instead of the record button when the text is not empty`() {
        initComposeRuleContent(text = "Hello world")

        composeRule.onNodeWithTag(CHAT_INPUT_TEXT_TOOLBAR_SEND_TAG).assertExists()
        composeRule.onNodeWithTag(VOICE_CLIP_RECORDER_BUTTON_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that onSendClick is called with the text when the user taps send`() {
        var sentText: String? = null
        initComposeRuleContent(text = "Hello world", onSendClick = { sentText = it })

        composeRule.onNodeWithTag(CHAT_INPUT_TEXT_TOOLBAR_SEND_TAG).performClick()

        assertThat(sentText).isEqualTo("Hello world")
    }

    @Test
    fun `test that the edit header shows when the user edits a message`() {
        initComposeRuleContent(editingMessageContent = "Original message")

        composeRule.onNodeWithText(EDIT_MESSAGE_TITLE).assertExists()
        composeRule.onNodeWithText("Original message").assertExists()
    }

    @Test
    fun `test that the edit header does not show when the user does not edit a message`() {
        initComposeRuleContent(editingMessageContent = null)

        composeRule.onNodeWithText(EDIT_MESSAGE_TITLE).assertDoesNotExist()
    }

    @Test
    fun `test that onCloseEditing is called when the user taps close on the edit header`() {
        var isClosed = false
        initComposeRuleContent(
            editingMessageContent = "Original message",
            onCloseEditing = { isClosed = true },
        )

        composeRule.onNodeWithTag(CHAT_EDIT_MESSAGE_CLOSE_TAG).performClick()

        assertThat(isClosed).isTrue()
    }

    @Test
    fun `test that the expand button does not show when the text is short`() {
        initComposeRuleContent(text = "Hello world")

        composeRule.onNodeWithTag(CHAT_INPUT_TEXT_TOOLBAR_EXPAND_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the expand button shows when the text has 4 lines or more`() {
        initComposeRuleContent(text = "Line\n".repeat(5))

        composeRule.onNodeWithTag(CHAT_INPUT_TEXT_TOOLBAR_EXPAND_TAG).assertExists()
    }

    @Test
    fun `test that the emoji picker shows when showEmojiPicker is true`() {
        initComposeRuleContent(showEmojiPicker = true)

        composeRule.onNodeWithTag(TEST_TAG_CHAT_EMOJI_PICKER).assertExists()
    }

    @Test
    fun `test that the emoji picker does not show when showEmojiPicker is false`() {
        initComposeRuleContent(showEmojiPicker = false)

        composeRule.onNodeWithTag(TEST_TAG_CHAT_EMOJI_PICKER).assertDoesNotExist()
    }

    @Test
    fun `test that onEmojiClick is called when the user taps the emoji button`() {
        var isClicked = false
        initComposeRuleContent(onEmojiClick = { isClicked = true })

        composeRule.onNodeWithTag(CHAT_TEXT_FIELD_EMOJI_TAG).performClick()

        assertThat(isClicked).isTrue()
    }

    private fun initComposeRuleContent(
        text: String = "",
        showEmojiPicker: Boolean = false,
        editingMessageContent: String? = null,
        onAttachmentClick: () -> Unit = {},
        onSendClick: (String) -> Unit = {},
        onEmojiClick: () -> Unit = {},
        onCloseEditing: () -> Unit = {},
    ) {
        val state = TextFieldState(text)
        composeRule.setContent {
            ChatInputTextToolbar(
                state = state,
                placeholder = PLACEHOLDER,
                showEmojiPicker = showEmojiPicker,
                onAttachmentClick = onAttachmentClick,
                onSendClick = onSendClick,
                onEmojiClick = onEmojiClick,
                onVoiceClipEvent = {},
                onRecordAudioPermissionDenied = {},
                slideToCancelText = "Slide to cancel",
                tapAndHoldHintText = "Tap and hold to record",
                editMessageTitle = EDIT_MESSAGE_TITLE,
                editingMessageContent = editingMessageContent,
                onCloseEditing = onCloseEditing,
            )
        }
    }

    companion object {
        private const val PLACEHOLDER = "Write a message"
        private const val EDIT_MESSAGE_TITLE = "Edit message"
    }
}
