package mega.privacy.android.feature.chat.components.message.text

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MessageTextTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private class FakeUriHandler(private val failure: Throwable? = null) : UriHandler {
        val openedUris = mutableListOf<String>()

        override fun openUri(uri: String) {
            openedUris.add(uri)
            failure?.let { throw it }
        }
    }

    private var isEdited by mutableStateOf(false)

    private fun setMessageText(
        uriHandler: UriHandler,
        snackbarHostState: SnackbarHostState = SnackbarHostState(),
        onLinkClicked: (String) -> String? = { it },
    ) {
        composeRule.setContent {
            AndroidTheme(isDark = false) {
                CompositionLocalProvider(
                    LocalUriHandler provides uriHandler,
                    LocalSnackBarHostState provides snackbarHostState,
                ) {
                    MessageText(
                        message = LINK,
                        isEdited = isEdited,
                        links = listOf(LINK),
                        interactionEnabled = true,
                        onLinkClicked = onLinkClicked,
                        onLongClick = {},
                    )
                }
            }
        }
    }

    @Test
    fun `test that MessageText appends the edited label when the message is edited`() {
        isEdited = true
        setMessageText(uriHandler = FakeUriHandler())
        val edited = fromId(sharedR.string.edited_message_text)

        composeRule.onNodeWithTag(MESSAGE_TEXT_TAG).assertTextEquals("$LINK $edited")
    }

    @Test
    fun `test that MessageText opens the link once when the link is tapped`() {
        val uriHandler = FakeUriHandler()
        setMessageText(uriHandler = uriHandler)

        composeRule.onNodeWithTag(MESSAGE_TEXT_TAG).performClick()
        composeRule.waitForIdle()
        isEdited = true
        composeRule.waitForIdle()

        assertThat(uriHandler.openedUris).containsExactly(LINK)
    }

    @Test
    fun `test that MessageText opens the link that onLinkClicked returns when the link is tapped`() {
        val uriHandler = FakeUriHandler()
        setMessageText(uriHandler = uriHandler, onLinkClicked = { OTHER_LINK })

        composeRule.onNodeWithTag(MESSAGE_TEXT_TAG).performClick()
        composeRule.waitForIdle()

        assertThat(uriHandler.openedUris).containsExactly(OTHER_LINK)
    }

    @Test
    fun `test that MessageText does not open a link when onLinkClicked returns null`() {
        val uriHandler = FakeUriHandler()
        setMessageText(uriHandler = uriHandler, onLinkClicked = { null })

        composeRule.onNodeWithTag(MESSAGE_TEXT_TAG).performClick()
        composeRule.waitForIdle()

        assertThat(uriHandler.openedUris).isEmpty()
    }

    @Test
    fun `test that MessageText shows a snackbar when no app can open the link`() {
        val snackbarHostState = SnackbarHostState()
        setMessageText(
            uriHandler = FakeUriHandler(failure = IllegalArgumentException("No app")),
            snackbarHostState = snackbarHostState,
        )

        composeRule.onNodeWithTag(MESSAGE_TEXT_TAG).performClick()
        composeRule.waitForIdle()

        assertThat(snackbarHostState.currentSnackbarData?.visuals?.message).isEqualTo(
            context.getString(sharedR.string.chat_click_link_in_message_intent_not_available)
        )
    }

    @Test
    fun `test that MessageText does not show a snackbar when the link opens`() {
        val snackbarHostState = SnackbarHostState()
        setMessageText(uriHandler = FakeUriHandler(), snackbarHostState = snackbarHostState)

        composeRule.onNodeWithTag(MESSAGE_TEXT_TAG).performClick()
        composeRule.waitForIdle()

        assertThat(snackbarHostState.currentSnackbarData).isNull()
    }

    companion object {
        private const val LINK = "https://mega.io"
        private const val OTHER_LINK = "https://mega.nz"
    }
}
