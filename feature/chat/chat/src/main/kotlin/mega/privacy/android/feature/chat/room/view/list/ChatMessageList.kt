package mega.privacy.android.feature.chat.room.view.list

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.PendingAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.VoiceClipMessage
import mega.privacy.android.domain.entity.chat.messages.management.CallStartedMessage
import mega.privacy.android.domain.entity.chat.messages.normal.TextLinkMessage
import mega.privacy.android.domain.entity.chat.messages.normal.TextMessage
import mega.privacy.android.feature.chat.components.ScrollToBottomFab
import mega.privacy.android.feature.chat.room.messages.model.ChatMessageListUiState
import mega.privacy.android.feature.chat.room.model.ChatLinkPreview
import mega.privacy.android.feature.chat.room.model.ChatListItem
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import mega.privacy.android.feature.chat.room.view.row.ChatMessageRowCallbacks
import mega.privacy.android.feature.chat.room.view.row.LoadingMessagesHeaderRow
import mega.privacy.android.feature.chat.room.voiceclip.model.VoiceClipUiState
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The message list of the chat room, newest message at the bottom.
 *
 * The list:
 * - Scrolls once to the unread messages header, so that the user reads the oldest unread message
 * first.
 * - Follows the newest message while the user is at the bottom of the list, and always after the
 * current user sends a message.
 * - Shows a button that scrolls to the bottom while the user reads older messages. The button
 * shows the number of messages received since the user last saw the newest message.
 * - Reports the newest message to [onLatestMessageShown] only while the lifecycle is resumed,
 * because a received message must be set as seen only while the user sees the chat.
 *
 * @param items The paged rows of the list, newest first.
 * @param uiState State of the list, apart from the paged rows.
 * @param chat The chat room data that the rows show.
 * @param texts The texts that the caller supplies.
 * @param isSelectMode True if the message list is in select mode.
 * @param selectedIds Ids of the messages that the user selected.
 * @param source Gives the data that loads for one message or one user.
 * @param callbacks The actions of every message row.
 * @param actions The actions that are specific to one type of message.
 * @param onLatestMessageShown Invoked with the newest message each time it changes while the
 * lifecycle is resumed, and again when the lifecycle resumes.
 * @param onScrolledToLatestMessage Invoked when the user sees the newest message while new
 * messages are counted.
 * @param onScrolledToUnreadHeader Invoked after the list scrolled to the unread messages header.
 * @param modifier [Modifier]
 * @param contentPadding Padding around the rows, for example for the app bar and the composer.
 * @param listState State of the list.
 * @param isOfflineMode True while the chat room is offline with Offline Mode enabled. If no
 * message has loaded after [OFFLINE_EMPTY_STATE_DELAY], the list shows a no connection empty state
 * instead of the loading rows, because the history of the chat is then not cached and cannot load
 * until the connection comes back.
 */
@Composable
fun ChatMessageList(
    items: LazyPagingItems<ChatListItem>,
    uiState: ChatMessageListUiState,
    chat: ChatMessageListChat,
    texts: ChatMessageListTexts,
    isSelectMode: Boolean,
    selectedIds: Set<Long>,
    source: ChatMessageRowSource,
    callbacks: ChatMessageRowCallbacks,
    actions: ChatMessageRowActions,
    onLatestMessageShown: (ChatMessageItem) -> Unit,
    onScrolledToLatestMessage: () -> Unit,
    onScrolledToUnreadHeader: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    listState: LazyListState = rememberLazyListState(),
    isOfflineMode: Boolean = false,
) {
    // A cached history also has no rows for a short time before it loads, so the empty state waits
    // OFFLINE_EMPTY_STATE_DELAY (2 s). Otherwise the empty state flashes before the cached
    // messages show.
    var hasOfflineWaitEnded by remember { mutableStateOf(false) }
    LaunchedEffect(isOfflineMode) {
        hasOfflineWaitEnded = false
        if (isOfflineMode) {
            delay(OFFLINE_EMPTY_STATE_DELAY)
            hasOfflineWaitEnded = true
        }
    }
    Box(modifier = modifier.fillMaxSize()) {
        val data = uiState as? ChatMessageListUiState.Data
        if (data == null || (items.itemCount == 0 && items.loadState.refresh is LoadState.Loading)) {
            if (isOfflineMode && hasOfflineWaitEnded) {
                EmptyStateView(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding)
                        .testTag(CHAT_MESSAGE_LIST_OFFLINE_EMPTY_TAG),
                    imagePainter = painterResource(id = IconPackR.drawable.ic_no_cloud),
                    title = stringResource(sharedR.string.sync_no_network_state),
                )
            } else {
                LoadingMessagesHeaderRow(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(contentPadding),
                )
            }
            return@Box
        }

        ListEffects(
            items = items,
            uiState = data,
            listState = listState,
            onLatestMessageShown = onLatestMessageShown,
            onScrolledToLatestMessage = onScrolledToLatestMessage,
            onScrolledToUnreadHeader = onScrolledToUnreadHeader,
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag(CHAT_MESSAGE_LIST_TAG),
            state = listState,
            contentPadding = contentPadding,
            reverseLayout = true,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom),
        ) {
            items(
                count = items.itemCount,
                key = items.itemKey { it.key() },
                contentType = items.itemContentType { it.contentType() },
            ) { index ->
                val item = items[index] ?: return@items
                ChatListItemRow(
                    item = item,
                    drawsSenderAvatar = item is ChatMessageItem
                            && item.showsSenderAvatar
                            && isNewestOfSenderBlock(item, items.peekOrNull(index - 1)),
                    unreadCount = data.unreadCount,
                    chat = chat,
                    texts = texts,
                    isSelectMode = isSelectMode,
                    isSelected = item is ChatMessageItem && item.id in selectedIds,
                    source = source,
                    callbacks = callbacks,
                    actions = actions,
                )
            }
            if (items.loadState.append is LoadState.Loading) {
                item(key = LOADING_OLDER_MESSAGES_KEY) { LoadingMessagesHeaderRow() }
            }
        }

        ScrollToBottomButton(
            listState = listState,
            newMessageCount = data.newMessageIds.size,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(contentPadding)
                .padding(16.dp),
        )
    }
}

@Composable
private fun ListEffects(
    items: LazyPagingItems<ChatListItem>,
    uiState: ChatMessageListUiState.Data,
    listState: LazyListState,
    onLatestMessageShown: (ChatMessageItem) -> Unit,
    onScrolledToLatestMessage: () -> Unit,
    onScrolledToUnreadHeader: () -> Unit,
) {
    val latestMessage = items.peekOrNull(0) as? ChatMessageItem
    val currentLatestMessage by rememberUpdatedState(latestMessage)
    val currentOnLatestMessageShown by rememberUpdatedState(onLatestMessageShown)
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isResumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val isAtBottom by remember(listState) {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        }
    }
    // Set only when a scroll ends, because a new message at the bottom moves the list away from
    // the bottom before the list can follow it.
    var followsLatestMessage by remember { mutableStateOf(true) }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .filter { !it }
            .collect {
                followsLatestMessage = listState.firstVisibleItemIndex == 0
                        && listState.firstVisibleItemScrollOffset == 0
            }
    }

    LaunchedEffect(latestMessage?.id, latestMessage?.message?.status, isResumed) {
        if (isResumed) currentLatestMessage?.let(currentOnLatestMessageShown)
    }

    // The list opens at the bottom, so it follows only a newest message that comes after the
    // first one. Else it would undo the scroll to the unread messages header.
    var hasShownLatestMessage by remember { mutableStateOf(false) }
    LaunchedEffect(latestMessage?.id) {
        val message = currentLatestMessage ?: return@LaunchedEffect
        if (!hasShownLatestMessage) {
            hasShownLatestMessage = true
            return@LaunchedEffect
        }
        if (followsLatestMessage || message.isSentNow()) {
            listState.scrollToItem(0)
            followsLatestMessage = true
        }
    }

    LaunchedEffect(isAtBottom, uiState.newMessageIds) {
        if (isAtBottom && uiState.newMessageIds.isNotEmpty()) onScrolledToLatestMessage()
    }

    LaunchedEffect(items.itemCount, uiState.hasScrolledToUnreadHeader) {
        if (uiState.hasScrolledToUnreadHeader) return@LaunchedEffect
        val index = (0 until items.itemCount).firstOrNull { index ->
            (items.peek(index) as? ChatListItem.MessageHeaderItem)?.showsUnreadHeader == true
        } ?: return@LaunchedEffect
        // A negative offset puts the header in the upper part of the list, so that the user sees
        // the unread messages below it.
        listState.scrollToItem(index, -listState.layoutInfo.viewportSize.height * 2 / 3)
        followsLatestMessage = index == 0
        onScrolledToUnreadHeader()
    }
}

@Composable
private fun ScrollToBottomButton(
    listState: LazyListState,
    newMessageCount: Int,
    modifier: Modifier,
) {
    val coroutineScope = rememberCoroutineScope()
    val isVisible by remember(listState) {
        derivedStateOf {
            listState.layoutInfo.totalItemsCount > 0 && listState.firstVisibleItemIndex != 0
        }
    }
    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn() + scaleIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        ScrollToBottomFab(
            unreadCount = newMessageCount,
            onClick = { coroutineScope.launch { listState.animateScrollToItem(0) } },
        )
    }
}

/**
 * True if the current user sent the message just now, so that the list must show it.
 */
private fun ChatMessageItem.isSentNow(): Boolean = isShownAsMine
        && (message.status == ChatMessageStatus.SENDING || message is PendingAttachmentMessage)

/**
 * True if [item] is the newest message of a block of messages from the same sender. A header
 * between two messages starts a new block.
 *
 * @param newerItem The row below [item], or null if [item] is the newest row.
 */
private fun isNewestOfSenderBlock(item: ChatMessageItem, newerItem: ChatListItem?): Boolean =
    newerItem !is ChatMessageItem
            || !newerItem.showsSenderAvatar
            || newerItem.senderHandle != item.senderHandle

private fun ChatListItem.key(): String = when (this) {
    is ChatListItem.MessageHeaderItem -> "header_$messageId"
    ChatListItem.FirstMessageHeaderItem -> "first_message_header"
    // The id of a pending message is a local id, which can be the same as the id of a message.
    is ChatMessageItem -> if (message is PendingAttachmentMessage) "pending_$id" else "message_$id"
}

private fun ChatListItem.contentType(): String = when (this) {
    is ChatListItem.MessageHeaderItem -> "header"
    ChatListItem.FirstMessageHeaderItem -> "first_message_header"
    is ChatMessageItem -> message::class.java.simpleName
}

private fun LazyPagingItems<ChatListItem>.peekOrNull(index: Int): ChatListItem? =
    if (index in 0 until itemCount) peek(index) else null

@CombinedThemePreviews
@Composable
private fun ChatMessageListPreview() {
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

/**
 * The rows of a short chat, newest first: a call, an unread message of another user, a block of
 * two messages of the current user, and the first message header.
 */
internal fun previewChatListItems(): List<ChatListItem> {
    val call = CallStartedMessage(
        chatId = 1L,
        msgId = 5L,
        time = PREVIEW_TIME + 120L,
        isDeletable = false,
        isEditable = false,
        isMine = false,
        userHandle = PREVIEW_OTHER_USER,
        reactions = emptyList(),
        status = ChatMessageStatus.SEEN,
        content = null,
    )
    val unread = previewTextMessage(
        msgId = 4L,
        time = PREVIEW_TIME + 60L,
        isMine = false,
        content = "See you at the meeting",
        status = ChatMessageStatus.NOT_SEEN,
    )
    val mineNewer = previewTextMessage(msgId = 3L, time = PREVIEW_TIME + 1L, content = "Sure")
    val mineOlder = previewTextMessage(msgId = 2L, time = PREVIEW_TIME, content = "Hello Ann")
    return listOf(
        ChatMessageItem.ManagementMessageItem(message = call, reactions = persistentListOf()),
        ChatListItem.MessageHeaderItem(
            messageId = call.msgId,
            timeSent = call.time,
            senderHandle = null,
            isShownAsMine = false,
            showsDate = false,
            showsUnreadHeader = false,
        ),
        previewTextItem(unread),
        ChatListItem.MessageHeaderItem(
            messageId = unread.msgId,
            timeSent = unread.time,
            senderHandle = PREVIEW_OTHER_USER,
            isShownAsMine = false,
            showsDate = false,
            showsUnreadHeader = true,
        ),
        previewTextItem(mineNewer),
        previewTextItem(mineOlder),
        ChatListItem.MessageHeaderItem(
            messageId = mineOlder.msgId,
            timeSent = mineOlder.time,
            senderHandle = PREVIEW_MY_USER,
            isShownAsMine = true,
            showsDate = true,
            showsUnreadHeader = false,
        ),
        ChatListItem.FirstMessageHeaderItem,
    )
}

internal fun previewTextMessage(
    msgId: Long,
    time: Long = PREVIEW_TIME,
    isMine: Boolean = true,
    content: String = "Hello",
    status: ChatMessageStatus = ChatMessageStatus.SEEN,
) = TextMessage(
    chatId = 1L,
    msgId = msgId,
    time = time,
    isDeletable = true,
    isEditable = isMine,
    isMine = isMine,
    userHandle = if (isMine) PREVIEW_MY_USER else PREVIEW_OTHER_USER,
    reactions = emptyList(),
    status = status,
    content = content,
    rowId = msgId,
    isEdited = false,
    hasOtherLink = false,
)

internal fun previewTextItem(message: TextMessage) = ChatMessageItem.UserMessageItem(
    message = message,
    reactions = persistentListOf(),
    showsForwardIcon = false,
)

internal fun previewChatMessageListChat() = ChatMessageListChat(
    title = "Ann Smith",
    firstMessageSubtitle = null,
    isNoteToSelf = false,
    isOneToOneChat = true,
    areTransfersPaused = false,
)

internal fun previewChatMessageListTexts() = ChatMessageListTexts(
    voiceClipUnavailable = "The voice clip is not available",
)

internal fun previewChatMessageRowCallbacks() = ChatMessageRowCallbacks(
    onLongClick = {},
    onSelectionChanged = { _, _ -> },
    onForwardClick = {},
    onNotSentClick = {},
    onReactionClick = { _, _ -> },
    onReactionLongClick = { _, _ -> },
    onMoreReactionsClick = {},
)

internal fun previewChatMessageRowActions() = ChatMessageRowActions(
    onFileClick = {},
    onGiphyClick = { _, _ -> },
    onNavigate = {},
    onContactLinkClick = {},
    onVoiceClipShown = {},
    onVoiceClipPlayOrPauseClick = {},
    onVoiceClipSeek = { _, _ -> },
)

/**
 * A [ChatMessageRowSource] with no loaded data, apart from the names and the avatars of the
 * preview users.
 */
internal object PreviewChatMessageRowSource : ChatMessageRowSource {
    @Composable
    override fun links(content: String): ImmutableList<String> = persistentListOf()

    @Composable
    override fun linkPreviews(message: TextLinkMessage): ImmutableList<ChatLinkPreview> =
        persistentListOf()

    @Composable
    override fun previewPath(message: NodeAttachmentMessage): String? = null

    @Composable
    override fun uploadProgress(message: PendingAttachmentMessage): Float? = null

    @Composable
    override fun voiceClip(message: VoiceClipMessage): VoiceClipUiState? = null

    @Composable
    override fun userName(userHandle: Long): String? =
        if (userHandle == PREVIEW_OTHER_USER) "Ann Smith" else null

    @Composable
    override fun senderAvatar(userHandle: Long): ChatSenderAvatar? = ChatSenderAvatar(
        name = userName(userHandle),
        imageFilePath = null,
        color = 0xFF00ACC1.toInt(),
    )
}

// 2024-01-15 10:00 UTC, so that the date separator does not say "Today".
private const val PREVIEW_TIME = 1_705_312_800L
private const val PREVIEW_MY_USER = 1L
private const val PREVIEW_OTHER_USER = 2L
private const val LOADING_OLDER_MESSAGES_KEY = "loading_older_messages"
internal val OFFLINE_EMPTY_STATE_DELAY = 2.seconds

/**
 * Test tag of the [ChatMessageList].
 */
const val CHAT_MESSAGE_LIST_TAG = "chat_message_list"
internal const val CHAT_MESSAGE_LIST_OFFLINE_EMPTY_TAG = "chat_message_list:offline_empty"
