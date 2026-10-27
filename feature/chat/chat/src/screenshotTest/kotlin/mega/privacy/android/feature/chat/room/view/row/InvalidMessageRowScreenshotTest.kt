package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.invalid.UnrecognizableInvalidMessage
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import mega.privacy.android.feature.chat.room.model.InvalidMessageReason

/**
 * Screenshot tests for the row of a chat room message that the app cannot show.
 */
class InvalidMessageRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun InvalidMessageRowSignatureInvalid() {
        Row(reason = InvalidMessageReason.SignatureInvalid, isMine = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun InvalidMessageRowFormatInvalid() {
        Row(reason = InvalidMessageReason.FormatInvalid, isMine = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun InvalidMessageRowMetaInvalid() {
        Row(reason = InvalidMessageReason.MetaInvalid, isMine = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun InvalidMessageRowUnrecognised() {
        Row(reason = InvalidMessageReason.Unrecognised, isMine = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun InvalidMessageRowUnrecognisedMine() {
        Row(reason = InvalidMessageReason.Unrecognised, isMine = true)
    }

    @Composable
    private fun Row(reason: InvalidMessageReason, isMine: Boolean) {
        AndroidThemeForPreviews {
            InvalidMessageRow(
                item = ChatMessageItem.InvalidMessageItem(
                    message = UnrecognizableInvalidMessage(
                        chatId = 1L,
                        msgId = 2L,
                        time = 0L,
                        isDeletable = false,
                        isEditable = false,
                        isMine = isMine,
                        userHandle = 3L,
                        reactions = emptyList(),
                        status = ChatMessageStatus.SEEN,
                        content = null,
                    ),
                    reactions = persistentListOf(),
                    reason = reason,
                ),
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
                signatureInvalidText = "Invalid message signature",
                formatInvalidText = "Invalid message format",
                metaInvalidText = "Message contains invalid metadata",
            )
        }
    }
}
