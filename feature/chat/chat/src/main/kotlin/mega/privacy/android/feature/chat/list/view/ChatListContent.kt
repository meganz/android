package mega.privacy.android.feature.chat.list.view

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.button.PrimaryFilledButton
import mega.android.core.ui.components.button.SecondaryFilledButton
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.components.text.SpannableText
import mega.android.core.ui.model.MegaSpanStyle
import mega.android.core.ui.model.SpanIndicator
import mega.android.core.ui.model.SpanStyleWithAnnotation
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.LinkColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.feature.chat.list.model.ChatListTabState
import mega.privacy.android.feature.chat.list.model.ChatRoomUiItem
import mega.privacy.android.feature.chat.list.model.MeetingAction
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Content of one chat list tab: the chat room rows, an empty state view, or a
 * no-search-results view.
 *
 * @param state Content state of the tab.
 * @param isMeetingsTab Whether this tab shows meetings; drives the empty state content.
 * @param hasAnyContact Whether the user has any MEGA contact; picks the empty Chats tab action.
 * @param onItemClick Callback when a row is clicked, with the chat id.
 * @param onNewChatClick Callback when the empty Chats tab new-chat action is clicked.
 * @param onInviteFriendClick Callback when the empty Chats tab invite-a-friend action is clicked.
 * @param areActionsEnabled Whether the empty state actions can be used. They all need the server,
 * so while offline they stay visible and are shown disabled.
 * @param onMeetingActionClick Callback when an empty Meetings tab action is clicked.
 * @param modifier [Modifier]
 * @param contentPadding Padding for the list content.
 * @param onItemLongClick Optional callback when a row is long-pressed, with the chat id.
 * @param onItemMoreClick Optional callback when a row's actions affordance is pressed, with the
 * chat id.
 * @param selectionMode Whether the list is in multi-select mode.
 * @param selectedChatIds Ids of the currently selected chats.
 * @param onSelectionToggle Optional callback when a row's selection is toggled, with the chat id.
 * @param scrollToTopToken Token whose every change scrolls the list back to its first row, so
 * re-selecting the tab the list is already on returns to the top.
 * @param isOfflineMode Whether the app is offline with Offline Mode on. An empty tab then shows a
 * no connection empty state instead of the onboarding empty state, because offline an empty list
 * means that the chats could not load, not that the user has no chats.
 */
@Composable
internal fun ChatListContent(
    state: ChatListTabState,
    isMeetingsTab: Boolean,
    hasAnyContact: Boolean,
    onItemClick: (Long) -> Unit,
    onNewChatClick: () -> Unit,
    onInviteFriendClick: () -> Unit,
    areActionsEnabled: Boolean,
    onMeetingActionClick: (MeetingAction) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    onItemLongClick: ((Long) -> Unit)? = null,
    onItemMoreClick: ((Long) -> Unit)? = null,
    selectionMode: Boolean = false,
    selectedChatIds: Set<Long> = emptySet(),
    onSelectionToggle: ((Long) -> Unit)? = null,
    scrollToTopToken: Int = 0,
    isOfflineMode: Boolean = false,
) {
    when (state) {
        ChatListTabState.Empty -> if (isOfflineMode) {
            ChatListOfflineEmptyView(
                isMeetingsTab = isMeetingsTab,
                modifier = modifier,
            )
        } else {
            ChatListEmptyView(
                isMeetingsTab = isMeetingsTab,
                hasAnyContact = hasAnyContact,
                onNewChatClick = onNewChatClick,
                onInviteFriendClick = onInviteFriendClick,
                areActionsEnabled = areActionsEnabled,
                onMeetingActionClick = onMeetingActionClick,
                modifier = modifier,
            )
        }

        ChatListTabState.NoSearchResults -> ChatListNoResultsView(
            isMeetingsTab = isMeetingsTab,
            modifier = modifier,
        )

        is ChatListTabState.Results -> {
            val listState = rememberLazyListState()
            LaunchedEffect(scrollToTopToken) {
                if (scrollToTopToken > 0) listState.animateScrollToItem(0)
            }
            LazyColumn(
                state = listState,
                modifier = modifier
                    .fillMaxSize()
                    .testTag(if (isMeetingsTab) MEETING_LIST_TAG else CHAT_LIST_TAG),
                contentPadding = contentPadding,
            ) {
                items(items = state.items, key = ChatRoomUiItem::chatId) { item ->
                    Column {
                        item.header?.let { header ->
                            ChatListSectionHeader(text = header)
                        }
                        ChatRoomItemView(
                            item = item,
                            onItemClick = onItemClick,
                            onItemLongClick = onItemLongClick,
                            selectionMode = selectionMode,
                            isSelected = item.chatId in selectedChatIds,
                            onSelectionToggle = onSelectionToggle,
                            onItemMoreClick = onItemMoreClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatListSectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    MegaText(
        text = text,
        textColor = TextColor.Primary,
        style = AppTheme.typography.bodyMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag(CHAT_LIST_SECTION_HEADER_TAG),
    )
}

@Composable
private fun ChatListEmptyView(
    isMeetingsTab: Boolean,
    hasAnyContact: Boolean,
    onNewChatClick: () -> Unit,
    onInviteFriendClick: () -> Unit,
    areActionsEnabled: Boolean,
    onMeetingActionClick: (MeetingAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag(if (isMeetingsTab) MEETING_LIST_EMPTY_TAG else CHAT_LIST_EMPTY_TAG),
        contentAlignment = Alignment.Center,
    ) {
        EmptyStateView(
            imagePainter = painterResource(
                if (isMeetingsTab) {
                    iconPackR.drawable.ic_video_glass
                } else {
                    iconPackR.drawable.ic_message_call_glass
                }
            ),
            title = stringResource(
                if (isMeetingsTab) {
                    sharedR.string.meeting_recent_list_empty_title
                } else {
                    sharedR.string.chat_recent_list_empty_title
                }
            ),
            description = SpannableText(
                text = stringResource(
                    if (isMeetingsTab) {
                        sharedR.string.meeting_recent_list_empty_subtitle
                    } else {
                        sharedR.string.chat_recent_list_empty_subtitle
                    }
                ),
                annotations = mapOf(
                    SpanIndicator('A') to SpanStyleWithAnnotation(
                        MegaSpanStyle.LinkColorStyle(
                            SpanStyle(),
                            LinkColor.Primary,
                        ),
                        LEARN_MORE_URL,
                    ),
                ),
                onAnnotationClick = { uriHandler.openUri(LEARN_MORE_URL) },
            ),
            primaryAction = {
                when {
                    isMeetingsTab -> PrimaryFilledButton(
                        modifier = Modifier.testTag(MEETING_LIST_EMPTY_START_TAG),
                        text = stringResource(sharedR.string.chat_meeting_actions_start_now),
                        onClick = { onMeetingActionClick(MeetingAction.Start) },
                        enabled = areActionsEnabled,
                    )

                    hasAnyContact -> PrimaryFilledButton(
                        modifier = Modifier.testTag(CHAT_LIST_EMPTY_NEW_CHAT_TAG),
                        text = stringResource(sharedR.string.new_chat_title),
                        onClick = onNewChatClick,
                        enabled = areActionsEnabled,
                    )

                    else -> PrimaryFilledButton(
                        modifier = Modifier.testTag(CHAT_LIST_EMPTY_INVITE_TAG),
                        text = stringResource(sharedR.string.chat_recent_invite_friend),
                        onClick = onInviteFriendClick,
                        enabled = areActionsEnabled,
                    )
                }
            },
            secondaryAction = if (isMeetingsTab) {
                {
                    SecondaryFilledButton(
                        modifier = Modifier.testTag(MEETING_LIST_EMPTY_SCHEDULE_TAG),
                        text = stringResource(sharedR.string.chat_meeting_actions_schedule),
                        onClick = { onMeetingActionClick(MeetingAction.Schedule) },
                        enabled = areActionsEnabled,
                    )
                }
            } else {
                null
            },
        )
    }
}

@Composable
private fun ChatListOfflineEmptyView(
    isMeetingsTab: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag(
                if (isMeetingsTab) MEETING_LIST_OFFLINE_EMPTY_TAG else CHAT_LIST_OFFLINE_EMPTY_TAG
            ),
        contentAlignment = Alignment.Center,
    ) {
        EmptyStateView(
            illustration = iconPackR.drawable.ic_no_cloud,
            title = stringResource(sharedR.string.sync_no_network_state),
        )
    }
}

@Composable
private fun ChatListNoResultsView(
    isMeetingsTab: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag(if (isMeetingsTab) MEETING_LIST_NO_RESULTS_TAG else CHAT_LIST_NO_RESULTS_TAG),
        contentAlignment = Alignment.Center,
    ) {
        EmptyStateView(
            illustration = iconPackR.drawable.ic_search_02,
            title = stringResource(sharedR.string.chat_list_search_no_results_title),
            description = stringResource(sharedR.string.chat_list_search_no_results_description),
        )
    }
}

private const val LEARN_MORE_URL = "https://mega.io/chatandmeetings"

internal const val CHAT_LIST_SECTION_HEADER_TAG = "chat_list_content:section_header"
internal const val CHAT_LIST_TAG = "chat_list_content:chat_list"
internal const val MEETING_LIST_TAG = "chat_list_content:meeting_list"
internal const val CHAT_LIST_EMPTY_TAG = "chat_list_content:chat_empty"
internal const val MEETING_LIST_EMPTY_TAG = "chat_list_content:meeting_empty"
internal const val CHAT_LIST_OFFLINE_EMPTY_TAG = "chat_list_content:chat_offline_empty"
internal const val MEETING_LIST_OFFLINE_EMPTY_TAG = "chat_list_content:meeting_offline_empty"
internal const val CHAT_LIST_EMPTY_NEW_CHAT_TAG = "chat_list_content:chat_empty_new_chat"
internal const val CHAT_LIST_EMPTY_INVITE_TAG = "chat_list_content:chat_empty_invite_friend"
internal const val MEETING_LIST_EMPTY_START_TAG = "chat_list_content:meeting_empty_start"
internal const val MEETING_LIST_EMPTY_SCHEDULE_TAG = "chat_list_content:meeting_empty_schedule"
internal const val CHAT_LIST_NO_RESULTS_TAG = "chat_list_content:chat_no_results"
internal const val MEETING_LIST_NO_RESULTS_TAG = "chat_list_content:meeting_no_results"

@CombinedThemePreviews
@Composable
private fun ChatListContentEmptyPreview() {
    AndroidThemeForPreviews {
        ChatListContent(
            state = ChatListTabState.Empty,
            isMeetingsTab = false,
            hasAnyContact = true,
            onItemClick = {},
            onNewChatClick = {},
            onInviteFriendClick = {},
            areActionsEnabled = true,
            onMeetingActionClick = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun ChatListContentEmptyWithoutContactsPreview() {
    AndroidThemeForPreviews {
        ChatListContent(
            state = ChatListTabState.Empty,
            isMeetingsTab = false,
            hasAnyContact = false,
            onItemClick = {},
            onNewChatClick = {},
            onInviteFriendClick = {},
            areActionsEnabled = true,
            onMeetingActionClick = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun MeetingListContentEmptyPreview() {
    AndroidThemeForPreviews {
        ChatListContent(
            state = ChatListTabState.Empty,
            isMeetingsTab = true,
            hasAnyContact = true,
            onItemClick = {},
            onNewChatClick = {},
            onInviteFriendClick = {},
            areActionsEnabled = true,
            onMeetingActionClick = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun ChatListContentNoResultsPreview() {
    AndroidThemeForPreviews {
        ChatListContent(
            state = ChatListTabState.NoSearchResults,
            isMeetingsTab = false,
            hasAnyContact = true,
            onItemClick = {},
            onNewChatClick = {},
            onInviteFriendClick = {},
            areActionsEnabled = true,
            onMeetingActionClick = {},
        )
    }
}
