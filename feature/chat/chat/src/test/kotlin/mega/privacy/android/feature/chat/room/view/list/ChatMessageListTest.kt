package mega.privacy.android.feature.chat.room.view.list

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.flowOf
import mega.privacy.android.feature.chat.components.SCROLL_TO_BOTTOM_FAB_BADGE_TAG
import mega.privacy.android.feature.chat.components.SCROLL_TO_BOTTOM_FAB_TAG
import mega.privacy.android.feature.chat.room.messages.model.ChatMessageListUiState
import mega.privacy.android.feature.chat.room.model.ChatListItem
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.view.row.CHAT_MESSAGE_ROW_AVATAR_TAG
import mega.privacy.android.feature.chat.room.view.row.LOADING_MESSAGES_HEADER_ROW_TAG
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class ChatMessageListTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onLatestMessageShown = mock<(ChatMessageItem) -> Unit>()
    private val onScrolledToLatestMessage = mock<() -> Unit>()
    private val onScrolledToUnreadHeader = mock<() -> Unit>()

    private fun setList(
        items: List<ChatListItem> = previewChatListItems(),
        uiState: ChatMessageListUiState = data(),
        lifecycleOwner: LifecycleOwner? = null,
        isOfflineMode: Boolean = false,
    ) {
        composeRule.setContent {
            val list = @Composable {
                ChatMessageList(
                    items = flowOf(PagingData.from(items)).collectAsLazyPagingItems(),
                    uiState = uiState,
                    chat = previewChatMessageListChat(),
                    texts = previewChatMessageListTexts(),
                    isSelectMode = false,
                    selectedIds = emptySet(),
                    source = PreviewChatMessageRowSource,
                    callbacks = previewChatMessageRowCallbacks(),
                    actions = previewChatMessageRowActions(),
                    onLatestMessageShown = onLatestMessageShown,
                    onScrolledToLatestMessage = onScrolledToLatestMessage,
                    onScrolledToUnreadHeader = onScrolledToUnreadHeader,
                    isOfflineMode = isOfflineMode,
                )
            }
            if (lifecycleOwner == null) {
                list()
            } else {
                CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) { list() }
            }
        }
    }

    @Test
    fun `test that the list shows the loading row while the state is loading`() {
        setList(uiState = ChatMessageListUiState.Loading)

        composeRule.onNodeWithTag(LOADING_MESSAGES_HEADER_ROW_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(CHAT_MESSAGE_LIST_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the list shows the offline empty state when no message loads in offline mode`() {
        composeRule.mainClock.autoAdvance = false
        setList(uiState = ChatMessageListUiState.Loading, isOfflineMode = true)

        composeRule.mainClock.advanceTimeBy(OFFLINE_EMPTY_STATE_DELAY.inWholeMilliseconds + 100)

        composeRule.onNodeWithTag(CHAT_MESSAGE_LIST_OFFLINE_EMPTY_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(LOADING_MESSAGES_HEADER_ROW_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the list keeps the loading row before the offline wait ends`() {
        composeRule.mainClock.autoAdvance = false
        setList(uiState = ChatMessageListUiState.Loading, isOfflineMode = true)

        composeRule.mainClock.advanceTimeBy(OFFLINE_EMPTY_STATE_DELAY.inWholeMilliseconds / 2)

        composeRule.onNodeWithTag(LOADING_MESSAGES_HEADER_ROW_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(CHAT_MESSAGE_LIST_OFFLINE_EMPTY_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the list shows the cached rows in offline mode`() {
        setList(isOfflineMode = true)

        composeRule.onNodeWithTag(CHAT_MESSAGE_LIST_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(CHAT_MESSAGE_LIST_OFFLINE_EMPTY_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the list shows the rows of the items`() {
        setList()

        composeRule.onNodeWithTag(CHAT_MESSAGE_LIST_TAG).assertIsDisplayed()
        composeRule.onNodeWithText("See you at the meeting").assertIsDisplayed()
    }

    @Test
    fun `test that the list draws the avatar only on the newest message of another user's block`() {
        val older = previewTextMessage(msgId = 1L, isMine = false, content = "First")
        val newer = previewTextMessage(msgId = 2L, isMine = false, content = "Second")
        setList(items = listOf(previewTextItem(newer), previewTextItem(older)))

        composeRule.onAllNodesWithTag(CHAT_MESSAGE_ROW_AVATAR_TAG, useUnmergedTree = true)
            .assertCountEquals(1)
    }

    @Test
    fun `test that the list invokes onLatestMessageShown with the newest message when resumed`() {
        val items = previewChatListItems()
        setList(items = items)
        composeRule.waitForIdle()

        verify(onLatestMessageShown).invoke(items.first() as ChatMessageItem)
    }

    @Test
    fun `test that the list does not invoke onLatestMessageShown when the lifecycle is not resumed`() {
        setList(lifecycleOwner = TestLifecycleOwner(Lifecycle.State.STARTED))
        composeRule.waitForIdle()

        verify(onLatestMessageShown, never()).invoke(any())
    }

    @Test
    fun `test that the list invokes onLatestMessageShown when the lifecycle resumes`() {
        val items = previewChatListItems()
        val owner = TestLifecycleOwner(Lifecycle.State.STARTED)
        setList(items = items, lifecycleOwner = owner)
        composeRule.waitForIdle()

        composeRule.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        composeRule.waitForIdle()

        verify(onLatestMessageShown).invoke(items.first() as ChatMessageItem)
    }

    @Test
    fun `test that the list invokes onScrolledToUnreadHeader when it has an unread header`() {
        setList(uiState = data(hasScrolledToUnreadHeader = false))
        composeRule.waitForIdle()

        verify(onScrolledToUnreadHeader).invoke()
    }

    @Test
    fun `test that the list does not invoke onScrolledToUnreadHeader when it already scrolled`() {
        setList(uiState = data(hasScrolledToUnreadHeader = true))
        composeRule.waitForIdle()

        verify(onScrolledToUnreadHeader, never()).invoke()
    }

    @Test
    fun `test that the list invokes onScrolledToLatestMessage at the bottom with new messages`() {
        setList(uiState = data(newMessageIds = setOf(5L)))
        composeRule.waitForIdle()

        verify(onScrolledToLatestMessage).invoke()
    }

    @Test
    fun `test that the scroll to bottom button is hidden at the bottom of the list`() {
        setList(items = manyMessages())

        composeRule.onNodeWithTag(SCROLL_TO_BOTTOM_FAB_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the scroll to bottom button shows the number of new messages`() {
        setList(items = manyMessages(), uiState = data(newMessageIds = setOf(1L, 2L)))

        composeRule.onNodeWithTag(CHAT_MESSAGE_LIST_TAG).performScrollToIndex(MESSAGE_COUNT - 1)

        composeRule.onNodeWithTag(SCROLL_TO_BOTTOM_FAB_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(SCROLL_TO_BOTTOM_FAB_BADGE_TAG).assertTextEquals("2")
    }

    @Test
    fun `test that a tap on the scroll to bottom button shows the newest message`() {
        setList(items = manyMessages())
        composeRule.onNodeWithTag(CHAT_MESSAGE_LIST_TAG).performScrollToIndex(MESSAGE_COUNT - 1)

        composeRule.onNodeWithTag(SCROLL_TO_BOTTOM_FAB_TAG).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Message ${MESSAGE_COUNT - 1}").assertIsDisplayed()
        composeRule.onNodeWithTag(SCROLL_TO_BOTTOM_FAB_TAG).assertDoesNotExist()
    }

    private fun data(
        newMessageIds: Set<Long> = emptySet(),
        hasScrolledToUnreadHeader: Boolean = true,
    ) = ChatMessageListUiState.Data(
        unreadCount = 1,
        newMessageIds = newMessageIds.toImmutableSet(),
        hasScrolledToUnreadHeader = hasScrolledToUnreadHeader,
    )

    private fun manyMessages(): List<ChatListItem> = (MESSAGE_COUNT - 1 downTo 0).map { id ->
        previewTextItem(previewTextMessage(msgId = id.toLong(), content = "Message $id"))
    }

    private class TestLifecycleOwner(state: Lifecycle.State) : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = state }
        override val lifecycle: Lifecycle
            get() = registry
    }

    private companion object {
        const val MESSAGE_COUNT = 40
    }
}
