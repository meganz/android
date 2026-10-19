package mega.privacy.android.feature.chat.components.message.richlink

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.feature.chat.components.CHAT_BUBBLE_SUB_CONTENT_TAG
import mega.privacy.android.feature.chat.components.message.text.MESSAGE_TEXT_TAG
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ChatRichLinkMessageTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeUriHandler : UriHandler {
        val openedUris = mutableListOf<String>()

        override fun openUri(uri: String) {
            openedUris.add(uri)
        }
    }

    @Test
    fun `test that ChatRichLinkMessage shows the title and the message text`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(TITLE).assertExists()
        composeRule.onNodeWithText(URL).assertExists()
    }

    @Test
    fun `test that ChatRichLinkMessage shows the preview card in the bubble sub content`() {
        initComposeRuleContent()

        composeRule.onNodeWithTag(CHAT_BUBBLE_SUB_CONTENT_TAG).assertExists()
        composeRule.onNodeWithText(CONTENT_TITLE).assertExists()
        composeRule.onNodeWithText(CONTENT_DESCRIPTION).assertExists()
        composeRule.onNodeWithText(HOST).assertExists()
    }

    @Test
    fun `test that ChatRichLinkMessage shows the edited indicator when the message is edited`() {
        initComposeRuleContent(isEdited = true)

        val edited = fromId(sharedR.string.edited_message_text)

        composeRule.onNodeWithText("$URL $edited").assertExists()
    }

    @Test
    fun `test that ChatRichLinkMessage opens the link that onLinkClicked returns when the link is tapped`() {
        val uriHandler = FakeUriHandler()
        val clickedLinks = mutableListOf<String>()
        initComposeRuleContent(
            uriHandler = uriHandler,
            onLinkClicked = {
                clickedLinks.add(it)
                it
            },
        )

        composeRule.onNodeWithTag(MESSAGE_TEXT_TAG).performClick()
        composeRule.waitForIdle()

        assertThat(clickedLinks).containsExactly(URL)
        assertThat(uriHandler.openedUris).containsExactly(URL)
    }

    @Test
    fun `test that ChatRichLinkMessage does not open the link when interaction is disabled`() {
        val uriHandler = FakeUriHandler()
        initComposeRuleContent(uriHandler = uriHandler, interactionEnabled = false)

        composeRule.onNodeWithTag(MESSAGE_TEXT_TAG).performClick()
        composeRule.waitForIdle()

        assertThat(uriHandler.openedUris).isEmpty()
    }

    @Test
    fun `test that ChatRichLinkMessage invokes onLongClick when the message text is long clicked`() {
        var longClicked = false
        initComposeRuleContent(onLongClick = { longClicked = true })

        composeRule.onNodeWithTag(MESSAGE_TEXT_TAG).performTouchInput { longClick() }
        composeRule.waitForIdle()

        assertThat(longClicked).isTrue()
    }

    private fun initComposeRuleContent(
        uriHandler: UriHandler = FakeUriHandler(),
        isEdited: Boolean = false,
        interactionEnabled: Boolean = true,
        onLinkClicked: (String) -> String? = { it },
        onLongClick: () -> Unit = {},
    ) {
        composeRule.setContent {
            AndroidTheme(isDark = false) {
                CompositionLocalProvider(LocalUriHandler provides uriHandler) {
                    ChatRichLinkMessage(
                        isMine = true,
                        title = TITLE,
                        contentTitle = CONTENT_TITLE,
                        contentDescription = CONTENT_DESCRIPTION,
                        content = URL,
                        links = listOf(URL),
                        isEdited = isEdited,
                        host = HOST,
                        image = null,
                        icon = null,
                        interactionEnabled = interactionEnabled,
                        onLinkClicked = onLinkClicked,
                        onLongClick = onLongClick,
                    )
                }
            }
        }
    }

    private companion object {
        const val TITLE = "Title"
        const val CONTENT_TITLE = "Content title"
        const val CONTENT_DESCRIPTION = "Content description"
        const val URL = "https://mega.io"
        const val HOST = "mega.io"
    }
}
