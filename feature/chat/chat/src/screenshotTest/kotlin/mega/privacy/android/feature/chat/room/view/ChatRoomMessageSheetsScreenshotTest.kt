package mega.privacy.android.feature.chat.room.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.chat.room.actions.model.MessageAction

/**
 * Screenshot tests for the message sheets of the chat room: the options sheet with the quick
 * reactions, the dividers between the action groups, the available offline switch and the
 * destructive delete action, and the not sent sheet with each of its titles.
 */
class ChatRoomMessageSheetsScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatRoomMessageOptionsSheetFileMessage() {
        AndroidThemeForPreviews {
            ChatRoomMessageOptionsSheet(
                actions = persistentListOf(
                    MessageAction.OpenWith,
                    MessageAction.Forward,
                    MessageAction.Share,
                    MessageAction.Select,
                    MessageAction.Import,
                    MessageAction.SaveToDevice,
                    MessageAction.AvailableOffline,
                    MessageAction.Delete,
                ),
                isAvailableOffline = true,
                actionTexts = previewChatMessageActionTexts(),
                onReactionClick = {},
                onMoreReactionsClick = {},
                onActionClick = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatRoomMessageNotSentSheetRejected() {
        AndroidThemeForPreviews {
            ChatRoomMessageNotSentSheet(
                actions = persistentListOf(MessageAction.Retry, MessageAction.Delete),
                texts = previewChatRoomMessageSheetTexts(),
                actionTexts = previewChatMessageActionTexts(),
                onActionClick = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatRoomMessageNotSentSheetTransfersPaused() {
        AndroidThemeForPreviews {
            ChatRoomMessageNotSentSheet(
                actions = persistentListOf(MessageAction.ResumeTransfers, MessageAction.Delete),
                texts = previewChatRoomMessageSheetTexts(),
                actionTexts = previewChatMessageActionTexts(),
                onActionClick = {},
            )
        }
    }
}
