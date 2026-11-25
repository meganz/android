package mega.privacy.android.app.presentation.chat.list.dialog

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Intent
import android.os.Bundle
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.R
import mega.privacy.android.app.appstate.MegaActivity
import mega.privacy.android.domain.entity.RegexPatternType
import mega.privacy.android.navigation.destination.FileLinkNavKey
import mega.privacy.android.navigation.destination.FolderLinkNavKey
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class OpenLinkDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun `test that generic open link title is shown when neither chat nor join meeting`() {
        composeTestRule.setContent {
            OpenLinkDialogContent(
                isChatScreen = false,
                isJoinMeeting = false,
                inputLink = "",
            )
        }

        composeTestRule
            .onNodeWithText(context.getString(R.string.action_open_link))
            .assertIsDisplayed()
    }

    @Test
    fun `test that open chat link title is shown for chat screen`() {
        composeTestRule.setContent {
            OpenLinkDialogContent(
                isChatScreen = true,
                isJoinMeeting = false,
                inputLink = "",
            )
        }

        composeTestRule
            .onNodeWithText(context.getString(R.string.action_open_chat_link))
            .assertIsDisplayed()
    }

    @Test
    fun `test that paste meeting link title is shown when joining a meeting`() {
        composeTestRule.setContent {
            OpenLinkDialogContent(
                isChatScreen = true,
                isJoinMeeting = true,
                inputLink = "",
            )
        }

        composeTestRule
            .onNodeWithText(context.getString(R.string.paste_meeting_link_guest_dialog_title))
            .assertIsDisplayed()
    }

    @Test
    fun `test that confirm button label switches to open chat link for chat link type`() {
        composeTestRule.setContent {
            OpenLinkDialogContent(
                isChatScreen = true,
                isJoinMeeting = false,
                inputLink = "https://mega.nz/chat/example",
                linkType = RegexPatternType.CHAT_LINK,
            )
        }

        composeTestRule
            .onNodeWithTag(INPUT_DIALOG_CONFIRM_TAG)
            .assertIsDisplayed()
    }

    @Test
    fun `test that onConfirm is invoked when confirm button is clicked`() {
        val onConfirm = mock<(String) -> Unit>()
        composeTestRule.setContent {
            OpenLinkDialogContent(
                isChatScreen = false,
                isJoinMeeting = false,
                inputLink = "abc",
                onConfirm = onConfirm,
            )
        }

        composeTestRule.onNodeWithTag(INPUT_DIALOG_CONFIRM_TAG).performClick()
        verify(onConfirm).invoke("abc")
    }

    @Test
    fun `test that onDismissRequest is invoked when cancel button is clicked`() {
        val onDismissRequest = mock<() -> Unit>()
        composeTestRule.setContent {
            OpenLinkDialogContent(
                isChatScreen = false,
                isJoinMeeting = false,
                inputLink = "",
                onDismissRequest = onDismissRequest,
            )
        }

        composeTestRule.onNodeWithTag(INPUT_DIALOG_CANCEL_TAG).performClick()
        verify(onDismissRequest).invoke()
    }

    @Test
    fun `test that onLinkChanged is invoked when the input field changes`() {
        val onLinkChanged = mock<(String) -> Unit>()
        composeTestRule.setContent {
            OpenLinkDialogContent(
                isChatScreen = false,
                isJoinMeeting = false,
                inputLink = "",
                onLinkChanged = onLinkChanged,
            )
        }

        composeTestRule.onNode(hasSetTextAction()).performTextInput("x")
        composeTestRule.waitForIdle()
        verify(onLinkChanged).invoke("x")
    }

    @Test
    fun `test that linkScreenIntent opens MegaActivity with FolderLinkNavKey when link is a folder link`() {
        val link = "https://mega.nz/folder/abc#key"

        val actual = linkScreenIntent(context, RegexPatternType.FOLDER_LINK, link)

        assertIntentOpensDestination(actual, MegaActivity.getIntentWithExtraDestinations(
            context,
            listOf(FolderLinkNavKey(link)),
        ))
    }

    @Test
    fun `test that linkScreenIntent opens MegaActivity with FileLinkNavKey when link is a file link`() {
        val link = "https://mega.nz/file/abc#key"

        val actual = linkScreenIntent(context, RegexPatternType.FILE_LINK, link)

        assertIntentOpensDestination(actual, MegaActivity.getIntentWithExtraDestinations(
            context,
            listOf(FileLinkNavKey(link)),
        ))
    }

    @Test
    fun `test that linkScreenIntent returns null when link is not a file or folder link`() {
        assertThat(
            linkScreenIntent(context, RegexPatternType.CHAT_LINK, "https://mega.nz/chat/abc")
        ).isNull()
    }

    private fun assertIntentOpensDestination(actual: Intent?, expected: Intent) {
        assertThat(actual).isNotNull()
        assertThat(actual?.component).isEqualTo(expected.component)
        assertThat(actual?.flags).isEqualTo(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        assertThat(actual?.extras?.toMap()).isEqualTo(expected.extras?.toMap())
    }

    @Suppress("DEPRECATION")
    private fun Bundle.toMap() = keySet().associateWith { get(it) }

    companion object {
        private const val INPUT_DIALOG_TITLE_TAG = "input_dialog:text_title"
        private const val INPUT_DIALOG_TEXT_TAG = "input_dialog:generic_text_field_input"
        private const val INPUT_DIALOG_CANCEL_TAG = "input_dialog:button_cancel"
        private const val INPUT_DIALOG_CONFIRM_TAG = "input_dialog:button_confirm"
    }
}
