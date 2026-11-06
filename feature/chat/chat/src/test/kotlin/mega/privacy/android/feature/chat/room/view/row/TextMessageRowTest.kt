package mega.privacy.android.feature.chat.room.view.row

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.normal.TextMessage
import mega.privacy.android.feature.chat.components.message.text.MESSAGE_TEXT_TAG
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TextMessageRowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onLongClick = mock<(ChatMessageItem) -> Unit>()
    private val onSelectionChanged = mock<(ChatMessageItem, Boolean) -> Unit>()
    private val onNotSentClick = mock<(ChatMessageItem) -> Unit>()
    private val uriHandler = mock<UriHandler>()

    private fun setRow(
        message: TextMessage,
        isSelectMode: Boolean = false,
    ): ChatMessageItem.UserMessageItem {
        val item = ChatMessageItem.UserMessageItem(
            message = message,
            reactions = persistentListOf(),
            showsForwardIcon = false,
        )
        composeRule.setContent {
            AndroidTheme(isDark = false) {
                CompositionLocalProvider(LocalUriHandler provides uriHandler) {
                    TextMessageRow(
                        item = item,
                        message = message,
                        links = persistentListOf(LINK),
                        isSelectMode = isSelectMode,
                        isSelected = false,
                        senderAvatar = null,
                        callbacks = ChatMessageRowCallbacks(
                            onLongClick = onLongClick,
                            onSelectionChanged = onSelectionChanged,
                            onForwardClick = {},
                            onNotSentClick = onNotSentClick,
                            onReactionClick = { _, _ -> },
                            onReactionLongClick = { _, _ -> },
                            onMoreReactionsClick = {},
                        ),
                    )
                }
            }
        }
        return item
    }

    @Test
    fun `test that a link tap opens the link as a URI when the message was sent`() {
        setRow(textMessage())

        composeRule.onNodeWithTag(MESSAGE_TEXT_TAG, useUnmergedTree = true).performClick()
        composeRule.waitForIdle()

        verify(uriHandler).openUri(LINK)
    }

    @Test
    fun `test that a link tap invokes onNotSentClick when the message was not sent`() {
        val item = setRow(textMessage(status = ChatMessageStatus.SERVER_REJECTED))

        composeRule.onNodeWithTag(MESSAGE_TEXT_TAG, useUnmergedTree = true).performClick()
        composeRule.waitForIdle()

        verify(onNotSentClick).invoke(item)
        verifyNoInteractions(uriHandler)
    }

    @Test
    fun `test that a link tap selects the row when the chat room is in select mode`() {
        val item = setRow(textMessage(), isSelectMode = true)

        composeRule.onNodeWithTag(MESSAGE_TEXT_TAG, useUnmergedTree = true).performClick()
        composeRule.waitForIdle()

        verify(onSelectionChanged).invoke(item, true)
        verifyNoInteractions(uriHandler)
    }

    @Test
    fun `test that a long press on the text invokes onLongClick with the item`() {
        val item = setRow(textMessage())

        composeRule.onNodeWithTag(MESSAGE_TEXT_TAG, useUnmergedTree = true)
            .performTouchInput { longClick() }
        composeRule.waitForIdle()

        verify(onLongClick).invoke(item)
        verifyNoInteractions(uriHandler)
    }

    private fun textMessage(status: ChatMessageStatus = ChatMessageStatus.SEEN) = TextMessage(
        chatId = 1L,
        msgId = 2L,
        time = 0L,
        isMine = true,
        isDeletable = true,
        isEditable = true,
        userHandle = 3L,
        reactions = emptyList(),
        status = status,
        content = LINK,
        rowId = 4L,
        isEdited = false,
        hasOtherLink = true,
    )

    private companion object {
        const val LINK = "https://mega.io"
    }
}
