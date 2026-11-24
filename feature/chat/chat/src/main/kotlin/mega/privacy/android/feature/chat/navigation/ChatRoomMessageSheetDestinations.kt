package mega.privacy.android.feature.chat.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import de.palm.composestateevents.EventEffect
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.Serializable
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.feature.chat.components.reaction.ReactionsInfoView
import mega.privacy.android.feature.chat.room.actions.model.MessageAction
import mega.privacy.android.feature.chat.room.participants.ChatRoomParticipantsViewModel
import mega.privacy.android.feature.chat.room.reactions.ChatReactionsInfoViewModel
import mega.privacy.android.feature.chat.room.reactions.model.ChatReactionsInfoUiState
import mega.privacy.android.feature.chat.room.reactions.model.ReactionUserClick
import mega.privacy.android.feature.chat.room.view.ChatMessageActionTexts
import mega.privacy.android.feature.chat.room.view.ChatRoomEmojiPickerSheet
import mega.privacy.android.feature.chat.room.view.ChatRoomMessageNotSentSheet
import mega.privacy.android.feature.chat.room.view.ChatRoomMessageOptionsSheet
import mega.privacy.android.feature.chat.room.view.ChatRoomMessageSheetTexts
import mega.privacy.android.feature.chat.room.view.reactionsWithUserDetails
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.bottomsheet.bottomSheetMetadata
import mega.privacy.android.navigation.destination.ContactInfoNavKey
import mega.privacy.mobile.analytics.event.ChatConversationAddToCloudDriveActionMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationAvailableOfflineActionMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationCopyActionMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationEditActionMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationForwardActionMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationInviteActionMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationOpenWithActionMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationRemoveActionMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationResumeTransfersMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationRetryMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationSelectActionMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationSendMessageActionMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationShareActionMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationViewContactsActionMenuItemEvent

/**
 * Sheet with the reactions and the actions of a message, which a long press on the message opens.
 *
 * @property chatId Id of the chat room.
 * @property messageId Id of the message.
 * @property actions The actions that apply to the message, in the order of [MessageAction].
 * @property isAvailableOffline True if the file of the message is available offline.
 */
@Serializable
data class ChatRoomMessageOptionsSheetNavKey(
    val chatId: Long,
    val messageId: Long,
    val actions: List<MessageAction>,
    val isAvailableOffline: Boolean,
) : NavKey

/**
 * Sheet with all the emojis, so that the user adds any emoji as a reaction to a message.
 *
 * @property chatId Id of the chat room.
 * @property messageId Id of the message that gets the reaction.
 */
@Serializable
data class ChatRoomEmojiPickerSheetNavKey(
    val chatId: Long,
    val messageId: Long,
) : NavKey

/**
 * Sheet with the actions of a message that was not sent: send it again or delete it.
 *
 * @property chatId Id of the chat room.
 * @property messageId Id of the message.
 * @property actions The actions that apply to the message, in the order of [MessageAction].
 */
@Serializable
data class ChatRoomMessageNotSentSheetNavKey(
    val chatId: Long,
    val messageId: Long,
    val actions: List<MessageAction>,
) : NavKey

/**
 * Sheet with the reactions of a message and the users who gave them.
 *
 * @property chatId Id of the chat room.
 * @property messageId Id of the message.
 * @property initialReaction The reaction that the sheet shows first.
 */
@Serializable
data class ChatRoomReactionsInfoSheetNavKey(
    val chatId: Long,
    val messageId: Long,
    val initialReaction: String,
) : NavKey{
    override fun toString() = "ChatRoomReactionsInfoSheetNavKey"
}

/**
 * What the user selected in a message sheet. The sheet returns it under [KEY], and the chat room
 * with the same [chatId] runs it.
 */
sealed interface ChatRoomMessageSheetResult {

    /**
     * Id of the chat room that runs the result.
     */
    val chatId: Long

    /**
     * Id of the message of the sheet.
     */
    val messageId: Long

    /**
     * Run the action on the message.
     *
     * @property action The action that the user selected.
     */
    data class ActionSelected(
        override val chatId: Long,
        override val messageId: Long,
        val action: MessageAction,
    ) : ChatRoomMessageSheetResult

    /**
     * Add the reaction of the current user to the message.
     *
     * @property reaction The emoji of the reaction.
     */
    data class ReactionSelected(
        override val chatId: Long,
        override val messageId: Long,
        val reaction: String,
    ) : ChatRoomMessageSheetResult

    /**
     * Tell the user that the current user was selected in the reactions information sheet,
     * because the current user has no contact information.
     */
    data class ReactionUserIsMe(
        override val chatId: Long,
        override val messageId: Long,
    ) : ChatRoomMessageSheetResult

    companion object {
        /**
         * The key that the message sheets return their result under.
         */
        const val KEY = "ChatRoomMessageSheetResult"
    }
}

/**
 * Registers the message sheets of the chat room.
 *
 * @param navigationHandler Closes the sheets, returns their results and opens the sheets that
 * they lead to.
 * @param texts Texts of the sheets that the caller supplies.
 * @param actionTexts Texts of the message actions that the caller supplies.
 */
fun EntryProviderScope<NavKey>.chatRoomMessageSheetDestinations(
    navigationHandler: NavigationHandler,
    texts: @Composable () -> ChatRoomMessageSheetTexts,
    actionTexts: @Composable () -> ChatMessageActionTexts,
) {
    entry<ChatRoomMessageOptionsSheetNavKey>(metadata = bottomSheetMetadata()) { key ->
        ChatRoomMessageOptionsSheet(
            actions = key.actions.toImmutableList(),
            isAvailableOffline = key.isAvailableOffline,
            actionTexts = actionTexts(),
            onReactionClick = { reaction ->
                navigationHandler.returnResult(
                    ChatRoomMessageSheetResult.KEY,
                    ChatRoomMessageSheetResult.ReactionSelected(
                        chatId = key.chatId,
                        messageId = key.messageId,
                        reaction = reaction,
                    ),
                )
            },
            onMoreReactionsClick = {
                navigationHandler.back()
                navigationHandler.navigate(
                    ChatRoomEmojiPickerSheetNavKey(chatId = key.chatId, messageId = key.messageId)
                )
            },
            onActionClick = { action ->
                navigationHandler.returnActionResult(key.chatId, key.messageId, action)
            },
        )
    }

    entry<ChatRoomEmojiPickerSheetNavKey>(metadata = bottomSheetMetadata()) { key ->
        ChatRoomEmojiPickerSheet(
            onEmojiPicked = { reaction ->
                navigationHandler.returnResult(
                    ChatRoomMessageSheetResult.KEY,
                    ChatRoomMessageSheetResult.ReactionSelected(
                        chatId = key.chatId,
                        messageId = key.messageId,
                        reaction = reaction,
                    ),
                )
            },
        )
    }

    entry<ChatRoomReactionsInfoSheetNavKey>(metadata = bottomSheetMetadata()) { key ->
        val viewModel = hiltViewModel<
                ChatReactionsInfoViewModel,
                ChatReactionsInfoViewModel.Factory,
                > { factory ->
            factory.create(
                ChatReactionsInfoViewModel.Args(chatId = key.chatId, messageId = key.messageId)
            )
        }
        val participantsViewModel = hiltViewModel<
                ChatRoomParticipantsViewModel,
                ChatRoomParticipantsViewModel.Factory,
                > { factory -> factory.create(key.chatId) }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val participantsUiState by participantsViewModel.uiState.collectAsStateWithLifecycle()
        val sheetTexts = texts()
        val state = uiState as? ChatReactionsInfoUiState.Data ?: return@entry
        if (state.reactions.isEmpty()) {
            LaunchedEffect(Unit) { navigationHandler.back() }
            return@entry
        }
        EventEffect(
            event = state.userClickEvent,
            onConsumed = viewModel::onUserClickEventConsumed,
        ) { click ->
            when (click) {
                ReactionUserClick.Me -> navigationHandler.returnResult(
                    ChatRoomMessageSheetResult.KEY,
                    ChatRoomMessageSheetResult.ReactionUserIsMe(
                        chatId = key.chatId,
                        messageId = key.messageId,
                    ),
                )

                is ReactionUserClick.Contact -> {
                    navigationHandler.back()
                    navigationHandler.navigate(ContactInfoNavKey(email = click.email))
                }

                ReactionUserClick.NotContact -> navigationHandler.back()
            }
        }
        val reactions = remember(state, participantsUiState, sheetTexts, participantsViewModel) {
            reactionsWithUserDetails(
                reactions = state.reactions,
                myUserHandle = state.myUserHandle,
                participants = participantsUiState.participants,
                texts = sheetTexts,
                onUserShown = participantsViewModel::onUserShown,
            )
        }
        ReactionsInfoView(
            currentReaction = key.initialReaction,
            reactionList = reactions,
            onUserClick = viewModel::onUserClick,
        )
    }

    entry<ChatRoomMessageNotSentSheetNavKey>(metadata = bottomSheetMetadata()) { key ->
        ChatRoomMessageNotSentSheet(
            actions = key.actions.toImmutableList(),
            texts = texts(),
            actionTexts = actionTexts(),
            onActionClick = { action ->
                navigationHandler.returnActionResult(key.chatId, key.messageId, action)
            },
        )
    }
}

private fun NavigationHandler.returnActionResult(
    chatId: Long,
    messageId: Long,
    action: MessageAction,
) {
    action.sheetAnalyticsEvent()?.let { Analytics.tracker.trackEvent(it) }
    returnResult(
        ChatRoomMessageSheetResult.KEY,
        ChatRoomMessageSheetResult.ActionSelected(
            chatId = chatId,
            messageId = messageId,
            action = action,
        ),
    )
}

/**
 * The analytics event of a message action that the user selected in a message sheet.
 */
private fun MessageAction.sheetAnalyticsEvent() = when (this) {
    MessageAction.OpenWith -> ChatConversationOpenWithActionMenuItemEvent
    MessageAction.ContactInfo -> ChatConversationViewContactsActionMenuItemEvent
    MessageAction.SendMessage -> ChatConversationSendMessageActionMenuItemEvent
    MessageAction.Invite -> ChatConversationInviteActionMenuItemEvent
    MessageAction.Edit, MessageAction.EditLocation -> ChatConversationEditActionMenuItemEvent
    MessageAction.Copy -> ChatConversationCopyActionMenuItemEvent
    MessageAction.Forward -> ChatConversationForwardActionMenuItemEvent
    MessageAction.Share -> ChatConversationShareActionMenuItemEvent
    MessageAction.Select -> ChatConversationSelectActionMenuItemEvent
    MessageAction.Import -> ChatConversationAddToCloudDriveActionMenuItemEvent
    MessageAction.AvailableOffline -> ChatConversationAvailableOfflineActionMenuItemEvent
    MessageAction.Retry -> ChatConversationRetryMenuItemEvent
    MessageAction.ResumeTransfers -> ChatConversationResumeTransfersMenuItemEvent
    MessageAction.Delete -> ChatConversationRemoveActionMenuItemEvent
    MessageAction.SaveToDevice -> null
}
