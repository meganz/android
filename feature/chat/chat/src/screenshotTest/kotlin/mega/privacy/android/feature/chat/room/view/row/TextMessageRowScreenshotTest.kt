package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.normal.TextMessage
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar

/**
 * Screenshot tests for the row of a chat room text message.
 */
class TextMessageRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun TextMessageRowOtherFormattedWithLink() {
        Row(
            isMine = false,
            text = "*Bold* _italic_ ~strike~ `code` and a link www.mega.io",
            links = listOf("www.mega.io"),
            isEdited = false,
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun TextMessageRowMineEditedWithLink() {
        Row(
            isMine = true,
            text = "See https://mega.io/chatandmeetings for the details",
            links = listOf("https://mega.io/chatandmeetings"),
            isEdited = true,
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun TextMessageRowMineMultiLineQuote() {
        Row(
            isMine = true,
            text = "```Multi-line\nquote```",
            links = emptyList(),
            isEdited = false,
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun TextMessageRowMineWithRichLinkPrompt() {
        Row(
            isMine = true,
            text = "https://mega.io",
            links = listOf("https://mega.io"),
            isEdited = false,
            richLinkPrompt = { RichLinkPrompt(showsNeverButton = false) },
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun TextMessageRowMineWithRichLinkPromptAndNever() {
        Row(
            isMine = true,
            text = "https://mega.io",
            links = listOf("https://mega.io"),
            isEdited = false,
            richLinkPrompt = { RichLinkPrompt(showsNeverButton = true) },
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun TextMessageRowMineWithRichLinkPromptNeverConfirmation() {
        Row(
            isMine = true,
            text = "https://mega.io",
            links = listOf("https://mega.io"),
            isEdited = false,
            richLinkPrompt = {
                RichLinkPrompt(showsNeverButton = true, showsNeverConfirmation = true)
            },
        )
    }

    @Composable
    private fun RichLinkPrompt(showsNeverButton: Boolean, showsNeverConfirmation: Boolean = false) {
        EnableRichLinkPrompt(
            showsNeverButton = showsNeverButton,
            onAlwaysAllowClick = {},
            onNotNowClick = {},
            onNeverClick = {},
            initialShowsNeverConfirmation = showsNeverConfirmation,
        )
    }

    @Composable
    private fun Row(
        isMine: Boolean,
        text: String,
        links: List<String>,
        isEdited: Boolean,
        richLinkPrompt: (@Composable () -> Unit)? = null,
    ) {
        AndroidThemeForPreviews {
            val message = TextMessage(
                chatId = 1L,
                msgId = 2L,
                time = 0L,
                isMine = isMine,
                isDeletable = true,
                isEditable = true,
                userHandle = 3L,
                reactions = emptyList(),
                status = ChatMessageStatus.SEEN,
                content = text,
                rowId = 4L,
                isEdited = isEdited,
                hasOtherLink = links.isNotEmpty(),
            )
            TextMessageRow(
                item = ChatMessageItem.UserMessageItem(
                    message = message,
                    reactions = persistentListOf(),
                    showsForwardIcon = false,
                ),
                message = message,
                links = links.toImmutableList(),
                isSelectMode = false,
                isSelected = false,
                senderAvatar = ChatSenderAvatar(
                    name = "Ann",
                    imageFilePath = null,
                    color = 0xFF00ACC1.toInt(),
                ),
                callbacks = ChatMessageRowCallbacks(
                    onLongClick = {},
                    onSelectionChanged = { _, _ -> },
                    onForwardClick = {},
                    onNotSentClick = {},
                    onReactionClick = { _, _ -> },
                    onReactionLongClick = { _, _ -> },
                    onMoreReactionsClick = {},
                ),
                richLinkPrompt = richLinkPrompt,
            )
        }
    }
}
