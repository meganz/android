package mega.privacy.android.feature.chat.room.view

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.button.MegaOutlinedButton
import mega.android.core.ui.components.button.PrimaryFilledButton
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.ChatRoomPermission
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.feature.chat.components.ReturnToCallBanner
import mega.privacy.android.feature.chat.meeting.call.isJoined
import mega.privacy.android.feature.chat.meeting.call.isStarted
import mega.privacy.android.feature.chat.room.info.model.ChatRoomInfoUiState
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The texts of the call buttons, the return-to-call banner and the join button of the
 * [ChatRoomScreen] that the caller supplies.
 *
 * @property returnToCall Banner text when the user is in a call.
 * @property joinMeeting Banner text when the meeting of the chat room has a call that the user
 * is not in.
 * @property joinGroupCall Banner text when the group has a call that the user is not in.
 * @property joinCall Banner text when the 1:1 chat room has a call that the user is not in.
 * @property callOnHold Label of the button that shows that the call of the chat room is on hold.
 * @property joinCallAction Label of the button that joins the call of a group while the user is
 * in another call.
 * @property answerCallAction Label of the button that answers the call of a 1:1 chat room while
 * the user is in another call.
 * @property joinChatAction Label of the button that joins a chat room previewed from a chat link.
 */
@Immutable
data class ChatRoomCallTexts(
    val returnToCall: String,
    val joinMeeting: String,
    val joinGroupCall: String,
    val joinCall: String,
    val callOnHold: String,
    val joinCallAction: String,
    val answerCallAction: String,
    val joinChatAction: String,
)

/**
 * A call or join action that the user selects in the [ChatRoomScreen].
 */
sealed interface ChatRoomCallAction {

    /**
     * Start the scheduled meeting of the chat room, or join it when it has started.
     */
    data object StartOrJoinMeeting : ChatRoomCallAction

    /**
     * Answer the call of the chat room. The user is not in another call.
     */
    data object AnswerCall : ChatRoomCallAction

    /**
     * Join or answer the call of the chat room while the user is in a call of another chat room.
     */
    data object JoinCallFromOtherCall : ChatRoomCallAction

    /**
     * Go back to a call that the user is in.
     *
     * @property chatId Id of the chat room of the call.
     */
    data class ReturnToCall(val chatId: Long) : ChatRoomCallAction

    /**
     * Join the chat room that is previewed from a chat link.
     */
    data object JoinChat : ChatRoomCallAction
}

/**
 * The return-to-call banner below the app bar. It shows when the chat room or another chat room
 * has a call that the user is in, or when the chat room has a call that the user can join.
 */
@Composable
internal fun ChatRoomReturnToCallBanner(
    uiState: ChatRoomInfoUiState.Data,
    texts: ChatRoomCallTexts,
    onCallAction: (ChatRoomCallAction) -> Unit,
) {
    val banner = uiState.returnToCallBanner(texts) ?: return
    ReturnToCallBanner(
        text = banner.text,
        callStartTimestampSeconds = banner.callStartTimestampSeconds,
        onClick = { onCallAction(banner.action) },
        modifier = Modifier.testTag(CHAT_ROOM_RETURN_TO_CALL_BANNER_TAG),
    )
}

private data class BannerModel(
    val text: String,
    val callStartTimestampSeconds: Long?,
    val action: ChatRoomCallAction,
)

private fun ChatRoomInfoUiState.Data.returnToCallBanner(texts: ChatRoomCallTexts): BannerModel? {
    val isOneToOne = !chatRoom.isGroup && !chatRoom.isMeeting
    val thisCall = callInThisChat
    if (!isConnected
        || (isOneToOne && (isParticipatingWithAnotherClient || isOneToOneCallBeingEnded))
        || (callsInOtherChats.isEmpty() && thisCall == null)
    ) return null

    // The user can be in one call only, plus the calls on hold. The banner prefers the call that
    // is not on hold, so that a tap returns to the call that has the audio.
    val otherAnsweredCall = callsInOtherChats.find { it.status?.isJoined == true && !it.isOnHold }
        ?: callsInOtherChats.find { it.status?.isJoined == true }
    val isThisCallAnswered = thisCall?.status?.isJoined == true

    return when {
        thisCall != null && callsInOtherChats.isNotEmpty()
                && (isThisCallAnswered || otherAnsweredCall != null) -> {
            val bannerCall = if (isThisCallAnswered && otherAnsweredCall?.isOnHold != false) {
                thisCall
            } else {
                otherAnsweredCall
            } ?: return null
            bannerCall.returnToCallBanner(texts)
        }

        thisCall != null -> {
            if (isScheduledMeetingPending && !isThisCallAnswered) return null
            val text = when {
                isThisCallAnswered
                        || (!chatRoom.isGroup && (thisCall.isRinging || !isNotificationMuted)) ->
                    texts.returnToCall

                chatRoom.isMeeting -> texts.joinMeeting
                chatRoom.isGroup -> texts.joinGroupCall
                else -> texts.joinCall
            }
            BannerModel(
                text = text,
                callStartTimestampSeconds = thisCall.initialTimestamp
                    .takeIf { isThisCallAnswered },
                action = if (isThisCallAnswered) {
                    ChatRoomCallAction.ReturnToCall(thisCall.chatId)
                } else {
                    ChatRoomCallAction.AnswerCall
                },
            )
        }

        else -> otherAnsweredCall?.returnToCallBanner(texts)
    }
}

private fun ChatCall.returnToCallBanner(texts: ChatRoomCallTexts) = BannerModel(
    text = texts.returnToCall,
    callStartTimestampSeconds = initialTimestamp,
    action = ChatRoomCallAction.ReturnToCall(chatId),
)

/**
 * The button at the top of the message list that starts or joins the scheduled meeting of the
 * chat room.
 */
@Composable
internal fun ChatRoomTopCallButton(
    uiState: ChatRoomInfoUiState.Data,
    onCallAction: (ChatRoomCallAction) -> Unit,
    modifier: Modifier = Modifier,
) = with(uiState) {
    if (!isScheduledMeetingPending || !chatRoom.isActive || chatRoom.isArchived) return@with
    val call = callInThisChat
    val textId = when {
        call?.status?.isStarted != true && chatRoom.ownPrivilege != ChatRoomPermission.ReadOnly ->
            sharedR.string.btn_start_meeting

        call != null && call.status?.isJoined != true -> sharedR.string.chat_meeting_actions_join
        else -> return@with
    }
    PrimaryFilledButton(
        modifier = modifier
            .padding(top = 16.dp)
            .testTag(CHAT_ROOM_TOP_CALL_BUTTON_TAG),
        text = stringResource(textId),
        onClick = { onCallAction(ChatRoomCallAction.StartOrJoinMeeting) },
    )
}

/**
 * The button at the bottom of the message list while the user is in a call of another chat
 * room. It shows that the call of the chat room is on hold, or lets the user join or answer it.
 */
@Composable
internal fun ChatRoomBottomCallButton(
    uiState: ChatRoomInfoUiState.Data,
    texts: ChatRoomCallTexts,
    onCallAction: (ChatRoomCallAction) -> Unit,
    modifier: Modifier = Modifier,
) = with(uiState) {
    if (callsInOtherChats.isEmpty()) return@with
    val call = callInThisChat ?: return@with
    when {
        call.isOnHold -> BottomCallButton(
            text = texts.callOnHold,
            icon = IconPack.Medium.Thin.Outline.Pause,
            modifier = modifier.testTag(CHAT_ROOM_BOTTOM_CALL_ON_HOLD_BUTTON_TAG),
            onClick = { onCallAction(ChatRoomCallAction.ReturnToCall(call.chatId)) },
        )

        call.status == ChatCallStatus.UserNoPresent && !isScheduledMeetingPending ->
            BottomCallButton(
                text = if (chatRoom.isGroup) texts.joinCallAction else texts.answerCallAction,
                icon = IconPack.Medium.Thin.Outline.Phone01,
                modifier = modifier.testTag(
                    if (chatRoom.isGroup) {
                        CHAT_ROOM_BOTTOM_JOIN_CALL_BUTTON_TAG
                    } else {
                        CHAT_ROOM_BOTTOM_ANSWER_CALL_BUTTON_TAG
                    }
                ),
                onClick = { onCallAction(ChatRoomCallAction.JoinCallFromOtherCall) },
            )
    }
}

@Composable
private fun BottomCallButton(
    text: String,
    icon: ImageVector,
    modifier: Modifier,
    onClick: () -> Unit,
) = MegaOutlinedButton(
    modifier = modifier.padding(start = 24.dp, top = 2.dp, end = 24.dp, bottom = 16.dp),
    text = text,
    leadingIcon = rememberVectorPainter(icon),
    onClick = onClick,
)

/**
 * The button that joins a chat room previewed from a chat link. It shows a progress indicator
 * while the user joins.
 */
@Composable
internal fun ChatRoomJoinChatButton(
    uiState: ChatRoomInfoUiState.Data,
    texts: ChatRoomCallTexts,
    onCallAction: (ChatRoomCallAction) -> Unit,
) {
    if (!uiState.chatRoom.isPreview) return
    PrimaryFilledButton(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .testTag(CHAT_ROOM_JOIN_CHAT_BUTTON_TAG),
        text = texts.joinChatAction,
        isLoading = uiState.isJoining,
        onClick = { onCallAction(ChatRoomCallAction.JoinChat) },
    )
}

@CombinedThemePreviews
@Composable
private fun ChatRoomCallViewsPreview() {
    val state = previewChatRoomInfoUiState()
    AndroidThemeForPreviews {
        Column {
            ChatRoomTopCallButton(
                uiState = state.copy(isScheduledMeetingPending = true),
                onCallAction = {},
            )
            ChatRoomJoinChatButton(
                uiState = state.copy(chatRoom = state.chatRoom.copy(isPreview = true)),
                texts = previewChatRoomCallTexts(),
                onCallAction = {},
            )
        }
    }
}

internal fun previewChatRoomCallTexts() = ChatRoomCallTexts(
    returnToCall = "Tap to return to call",
    joinMeeting = "Tap to join current meeting.",
    joinGroupCall = "Tap to join current group call.",
    joinCall = "Tap to join the call",
    callOnHold = "Call on hold",
    joinCallAction = "Join call",
    answerCallAction = "Answer call",
    joinChatAction = "Join",
)

internal const val CHAT_ROOM_RETURN_TO_CALL_BANNER_TAG = "chat_room_screen:return_to_call_banner"
internal const val CHAT_ROOM_TOP_CALL_BUTTON_TAG = "chat_room_screen:top_call_button"
internal const val CHAT_ROOM_BOTTOM_CALL_ON_HOLD_BUTTON_TAG = "chat_room_screen:bottom_call_on_hold_button"
internal const val CHAT_ROOM_BOTTOM_JOIN_CALL_BUTTON_TAG = "chat_room_screen:bottom_join_call_button"
internal const val CHAT_ROOM_BOTTOM_ANSWER_CALL_BUTTON_TAG = "chat_room_screen:bottom_answer_call_button"
internal const val CHAT_ROOM_JOIN_CHAT_BUTTON_TAG = "chat_room_screen:join_chat_button"
