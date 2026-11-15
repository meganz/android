package mega.privacy.android.feature.chat.room.view.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.flow.MutableStateFlow
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.chat.room.messages.model.ChatMessageListUiState

/**
 * Screenshot tests for [ChatMessageList]: a short chat with the first message header, a date
 * separator, a block of messages of the current user, an unread message of another user with its
 * avatar and the unread messages header, and a call message.
 */
class ChatMessageListScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatMessageListShortChat() {
        AndroidThemeForPreviews {
            val items = remember { MutableStateFlow(PagingData.from(previewChatListItems())) }
                .collectAsLazyPagingItems()
            ChatMessageList(
                items = items,
                uiState = ChatMessageListUiState.Data(
                    unreadCount = 1,
                    newMessageIds = persistentSetOf(),
                    hasScrolledToUnreadHeader = true,
                ),
                chat = previewChatMessageListChat(),
                texts = previewChatMessageListTexts(),
                isSelectMode = false,
                selectedIds = emptySet(),
                source = PreviewChatMessageRowSource,
                callbacks = previewChatMessageRowCallbacks(),
                actions = previewChatMessageRowActions(),
                onLatestMessageShown = {},
                onScrolledToLatestMessage = {},
                onScrolledToUnreadHeader = {},
            )
        }
    }
}
