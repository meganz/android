package mega.privacy.android.feature.chat.room.view.row

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.RichPreview
import mega.privacy.android.domain.entity.chat.messages.meta.RichPreviewMessage
import mega.privacy.android.feature.chat.components.CHAT_BUBBLE_SUB_CONTENT_TAG
import mega.privacy.android.feature.chat.components.message.text.MESSAGE_TEXT_TAG
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.robolectric.annotation.GraphicsMode
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RichPreviewMessageRowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val uriHandler = mock<UriHandler>()
    private val snackbarHostState = SnackbarHostState()
    private val onLongClick = mock<(ChatMessageItem) -> Unit>()
    private val onSelectionChanged = mock<(ChatMessageItem, Boolean) -> Unit>()
    private val onNotSentClick = mock<(ChatMessageItem) -> Unit>()

    @Test
    fun `test that a tap on the card opens the preview link when the link uses https`() {
        setRow(richPreviewMessage(url = PREVIEW_URL))

        clickCard()

        verify(uriHandler).openUri(PREVIEW_URL)
    }

    @Test
    fun `test that a tap on the card opens the link with a lower case scheme when the scheme is upper case`() {
        setRow(richPreviewMessage(url = "HTTPS://mega.io/Page"))

        clickCard()

        verify(uriHandler).openUri("https://mega.io/Page")
    }

    @Test
    fun `test that a tap on the card does not open the link when the link does not use http or https`() {
        setRow(richPreviewMessage(url = "tel:+1900123456"))

        clickCard()

        verifyNoInteractions(uriHandler)
    }

    @Test
    fun `test that a tap on the card shows a snackbar when no app can open the link`() {
        whenever(uriHandler.openUri(any())).doThrow(IllegalArgumentException())
        setRow(richPreviewMessage(url = PREVIEW_URL))

        clickCard()
        composeRule.waitForIdle()

        assertThat(snackbarHostState.currentSnackbarData?.visuals?.message)
            .isEqualTo(fromId(sharedR.string.chat_click_link_in_message_intent_not_available))
    }

    @Test
    fun `test that a tap on a link in the text opens that link`() {
        setRow(richPreviewMessage(url = PREVIEW_URL))

        composeRule.onNodeWithTag(MESSAGE_TEXT_TAG, useUnmergedTree = true).performClick()
        composeRule.waitForIdle()

        verify(uriHandler).openUri(TEXT_LINK)
    }

    @Test
    fun `test that a tap on the card invokes onNotSentClick when the message was not sent`() {
        val item = setRow(
            richPreviewMessage(url = PREVIEW_URL, status = ChatMessageStatus.SERVER_REJECTED),
        )

        clickCard()

        verify(onNotSentClick).invoke(item)
        verifyNoInteractions(uriHandler)
    }

    @Test
    fun `test that a tap on the card selects the row when the chat room is in select mode`() {
        val item = setRow(richPreviewMessage(url = PREVIEW_URL), isSelectMode = true)

        clickCard()

        verify(onSelectionChanged).invoke(item, true)
        verifyNoInteractions(uriHandler)
    }

    @Test
    fun `test that a long press on the card invokes onLongClick with the item`() {
        val item = setRow(richPreviewMessage(url = PREVIEW_URL))

        composeRule.onNodeWithTag(CHAT_BUBBLE_SUB_CONTENT_TAG, useUnmergedTree = true)
            .performTouchInput { longClick() }

        verify(onLongClick).invoke(item)
        verify(uriHandler, never()).openUri(any())
    }

    @Test
    fun `test that the row shows the text without a card when the preview is not loaded`() {
        setRow(richPreviewMessage(url = PREVIEW_URL).copy(chatRichPreviewInfo = null))

        composeRule.onNodeWithText(CONTENT, useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag(CHAT_BUBBLE_SUB_CONTENT_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    private fun clickCard() {
        composeRule.onNodeWithTag(CHAT_BUBBLE_SUB_CONTENT_TAG, useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()
    }

    private fun setRow(
        message: RichPreviewMessage,
        isSelectMode: Boolean = false,
    ): ChatMessageItem.UserMessageItem {
        val item = ChatMessageItem.UserMessageItem(
            message = message,
            reactions = persistentListOf(),
            showsForwardIcon = true,
        )
        composeRule.setContent {
            AndroidTheme(isDark = false) {
                CompositionLocalProvider(
                    LocalUriHandler provides uriHandler,
                    LocalSnackBarHostState provides snackbarHostState,
                ) {
                    RichPreviewMessageRow(
                        item = item,
                        message = message,
                        links = persistentListOf(TEXT_LINK),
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

    private fun richPreviewMessage(
        url: String,
        status: ChatMessageStatus = ChatMessageStatus.SEEN,
    ) = RichPreviewMessage(
        chatId = 1L,
        msgId = 2L,
        time = 0L,
        isDeletable = true,
        isEditable = true,
        isMine = true,
        userHandle = 3L,
        reactions = emptyList(),
        status = status,
        content = CONTENT,
        rowId = 4L,
        chatRichPreviewInfo = RichPreview(
            title = "MEGA",
            description = "Cloud storage",
            image = null,
            imageFormat = null,
            icon = null,
            iconFormat = null,
            url = url,
            domainName = "mega.io",
        ),
        isEdited = false,
    )

    private companion object {
        const val TEXT_LINK = "https://mega.io"
        const val CONTENT = TEXT_LINK
        const val PREVIEW_URL = "https://mega.io/page"
    }
}
