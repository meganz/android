package mega.privacy.android.feature.chat.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.navigation3.runtime.NavKey
import de.palm.composestateevents.EventEffect
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.extensions.showAutoDurationSnackbar
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.sharedcomponents.handler.rememberAppSettingsHandler
import mega.privacy.android.domain.entity.chat.ChatPushNotificationMuteOption
import mega.privacy.android.feature.chat.meeting.call.isJoined
import mega.privacy.android.feature.chat.room.info.model.CallAfterPermission
import mega.privacy.android.feature.chat.room.info.model.CallToOpen
import mega.privacy.android.feature.chat.room.info.model.ChatRoomInfoUiState
import mega.privacy.android.feature.chat.room.info.model.ChatRoomMenuOption
import mega.privacy.android.feature.chat.room.view.ChatRoomAppBarTexts
import mega.privacy.android.feature.chat.room.view.ChatRoomCallAction
import mega.privacy.android.feature.chat.room.view.ChatRoomCallTexts
import mega.privacy.android.feature.chat.room.view.ChatRoomMessageTexts
import mega.privacy.android.feature.chat.room.view.ChatRoomScreen
import mega.privacy.android.feature.chat.room.view.toSnackbarText
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.AddChatParticipantsNavKey
import mega.privacy.android.navigation.destination.ChatInfoNavKey
import mega.privacy.android.navigation.destination.ContactInfoNavKey
import mega.privacy.android.navigation.destination.GroupChatInfoNavKey
import mega.privacy.android.navigation.destination.LegacyMeetingNavKey
import mega.privacy.android.navigation.destination.LegacyWaitingRoomNavKey
import mega.privacy.android.navigation.destination.MeetingNavKeyInfo
import mega.privacy.android.navigation.destination.OverDiskQuotaPaywallWarningNavKey
import mega.privacy.android.navigation.destination.WaitingRoomNavKeyInfo
import mega.privacy.mobile.analytics.event.ChatConversationAddParticipantsMenuToolbarEvent
import mega.privacy.mobile.analytics.event.ChatConversationArchiveMenuToolbarEvent
import mega.privacy.mobile.analytics.event.ChatConversationCallMenuToolbarEvent
import mega.privacy.mobile.analytics.event.ChatConversationClearMenuToolbarEvent
import mega.privacy.mobile.analytics.event.ChatConversationEndCallForAllMenuToolbarEvent
import mega.privacy.mobile.analytics.event.ChatConversationInfoMenuToolbarEvent
import mega.privacy.mobile.analytics.event.ChatConversationMuteMenuToolbarEvent
import mega.privacy.mobile.analytics.event.ChatConversationUnarchiveMenuToolbarEvent
import mega.privacy.mobile.analytics.event.ChatConversationVideoMenuToolbarEvent
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Shows [ChatRoomScreen] for the chat room information in [uiState]. It opens the call, the
 * waiting room, the paywall, the information of the chat room and the chat room close from the
 * events of [uiState], and shows the outcome of the chat room actions in the snackbar of the
 * activity. It opens the dialogs of [chatRoomDialogDestinations] and runs the actions that they
 * return. It requests the call permissions when [uiState] asks for them.
 *
 * The host receives functions instead of view models, so that tests can show it without a Hilt
 * activity.
 *
 * @param uiState Information of the chat room.
 * @param actions Calls that change the chat room.
 * @param navigationHandler Opens the destinations of the chat room.
 * @param chatId Id of the chat room. The host runs only the dialog results of this chat room.
 * @param appBarTexts Texts of the app bar that the app module supplies.
 * @param callTexts Texts of the call buttons and the banner that the app module supplies.
 * @param messageTexts Texts of the snackbars that the app module supplies.
 * @param onBack Leaves the chat room.
 * @param onDeleteMessages Deletes the messages with these ids, after the user confirms it in the
 * delete messages dialog.
 * @param onSelectClick Enables select mode, or null if no message can be selected.
 * @param selectionTopBar App bar of select mode, or null if select mode is off.
 * @param bottomBar Bottom bar of the chat room.
 * @param content Content of the chat room. It receives the padding of the bars.
 */
@Composable
internal fun ChatRoomInfoHost(
    uiState: ChatRoomInfoUiState,
    actions: ChatRoomInfoActions,
    navigationHandler: NavigationHandler,
    chatId: Long,
    appBarTexts: ChatRoomAppBarTexts,
    callTexts: ChatRoomCallTexts,
    messageTexts: ChatRoomMessageTexts,
    onBack: () -> Unit,
    onDeleteMessages: (messageIds: List<Long>) -> Unit,
    onSelectClick: (() -> Unit)?,
    selectionTopBar: (@Composable () -> Unit)?,
    bottomBar: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val context = LocalContext.current
    val noteToSelfTitle = stringResource(sharedR.string.chat_note_to_self_chat_title)
    val snackbarHostState = LocalSnackBarHostState.current
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    val snackbarScope = rememberCoroutineScope()
    val currentOnDeleteMessages by rememberUpdatedState(onDeleteMessages)
    val callPermissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        actions.onCallPermissionsResult(results[Manifest.permission.RECORD_AUDIO] == true)
    }
    val appSettingsHandler = rememberAppSettingsHandler(
        message = stringResource(sharedR.string.contact_info_microphone_permission_message),
        actionLabel = stringResource(sharedR.string.general_allow_button),
        Manifest.permission.RECORD_AUDIO,
        onPermissionsGranted = {},
    )

    LaunchedEffect(navigationHandler, chatId) {
        navigationHandler.monitorResult<ChatRoomDialogResult>(ChatRoomDialogResult.KEY)
            .filter { it?.chatId == chatId }
            .collect {
                val result = navigationHandler
                    .takeResult<ChatRoomDialogResult>(ChatRoomDialogResult.KEY)
                    ?.takeIf { it.chatId == chatId }
                when (result) {
                    is ChatRoomDialogResult.ClearHistory -> actions.onClearHistory()
                    is ChatRoomDialogResult.Mute -> actions.onMute(result.option)
                    is ChatRoomDialogResult.EndCallForAll -> actions.onEndCallForAll()
                    is ChatRoomDialogResult.HoldAndAnswerCall ->
                        actions.onCallRequested(CallAfterPermission.HoldAndAnswerCall)

                    is ChatRoomDialogResult.EndAndAnswerCall ->
                        actions.onCallRequested(CallAfterPermission.EndAndAnswerCall)

                    is ChatRoomDialogResult.DeleteMessages ->
                        currentOnDeleteMessages(result.messageIds)

                    null -> Unit
                }
            }
    }

    LaunchedEffect(navigationHandler) {
        navigationHandler.monitorResult<List<String>>(AddChatParticipantsNavKey.KEY)
            .filterNotNull()
            .collect {
                navigationHandler.takeResult<List<String>>(AddChatParticipantsNavKey.KEY)
                    ?.takeIf { emails -> emails.isNotEmpty() }
                    ?.let(actions.onInviteContacts)
            }
    }

    when (uiState) {
        is ChatRoomInfoUiState.Unavailable -> LaunchedEffect(Unit) { onBack() }

        is ChatRoomInfoUiState.Data -> {
            EventEffect(
                event = uiState.openCallEvent,
                onConsumed = actions.onOpenCallEventConsumed,
            ) { call -> navigationHandler.navigate(call.toNavKey()) }
            EventEffect(
                event = uiState.closeEvent,
                onConsumed = actions.onCloseEventConsumed,
            ) { onBack() }
            EventEffect(
                event = uiState.openWaitingRoomEvent,
                onConsumed = actions.onOpenWaitingRoomEventConsumed,
            ) {
                navigationHandler.navigate(
                    LegacyWaitingRoomNavKey(
                        chatId = uiState.chatRoom.chatId,
                        waitingRoomInfo = WaitingRoomNavKeyInfo.OpenFromChat,
                    )
                )
            }
            EventEffect(
                event = uiState.paywallEvent,
                onConsumed = actions.onPaywallEventConsumed,
            ) { navigationHandler.navigate(OverDiskQuotaPaywallWarningNavKey) }
            EventEffect(
                event = uiState.microphonePermissionDeniedEvent,
                onConsumed = actions.onMicrophonePermissionDeniedEventConsumed,
            ) { appSettingsHandler.onPermissionDenied() }
            EventEffect(
                event = uiState.requestCallPermissionsEvent,
                onConsumed = actions.onRequestCallPermissionsEventConsumed,
            ) { callPermissionsLauncher.launch(callPermissions()) }
            // The snackbar runs in its own scope, so that the event is consumed at once and not
            // only after the snackbar closes.
            EventEffect(
                event = uiState.messageEvent,
                onConsumed = actions.onMessageEventConsumed,
            ) { message ->
                val text = message.toSnackbarText(
                    resources = resources,
                    texts = messageTexts,
                    chatTitle = uiState.chatTitle(noteToSelfTitle),
                    locale = locale,
                )
                snackbarScope.launch { snackbarHostState?.showAutoDurationSnackbar(text) }
            }
        }

        ChatRoomInfoUiState.Loading -> Unit
    }

    ChatRoomScreen(
        uiState = uiState,
        appBarTexts = appBarTexts,
        callTexts = callTexts,
        onBack = onBack,
        onMenuOptionClick = onMenuOptionClick@{ option ->
            val state = uiState as? ChatRoomInfoUiState.Data ?: return@onMenuOptionClick
            option.analyticsEvent()?.let { Analytics.tracker.trackEvent(it) }
            when (option) {
                is ChatRoomMenuOption.AudioCall, is ChatRoomMenuOption.VideoCall -> {
                    val callInOtherChat = state.callsInOtherChats
                        .find { it.status?.isJoined == true }
                    if (callInOtherChat != null) {
                        navigationHandler.navigate(
                            ChatRoomParticipatingInACallDialogNavKey(
                                callChatId = callInOtherChat.chatId
                            )
                        )
                    } else {
                        actions.onCallRequested(
                            if (option is ChatRoomMenuOption.VideoCall) {
                                CallAfterPermission.VideoCall
                            } else {
                                CallAfterPermission.AudioCall
                            }
                        )
                    }
                }

                ChatRoomMenuOption.Info -> navigationHandler.navigate(state.chatInfoNavKey())

                ChatRoomMenuOption.Archive -> actions.onArchive(state.chatTitle(noteToSelfTitle))

                ChatRoomMenuOption.Unarchive -> actions.onUnarchive()
                ChatRoomMenuOption.Unmute -> actions.onUnmute()

                ChatRoomMenuOption.AddParticipants -> navigationHandler.navigate(
                    when {
                        !state.hasAnyContact ->
                            ChatRoomInviteContactsDialogNavKey(allContactsAdded = false)

                        state.allContactsParticipateInChat ->
                            ChatRoomInviteContactsDialogNavKey(allContactsAdded = true)

                        else -> AddChatParticipantsNavKey(chatId = state.chatRoom.chatId)
                    }
                )

                ChatRoomMenuOption.ClearHistory -> navigationHandler.navigate(
                    ChatRoomClearHistoryDialogNavKey(
                        chatId = state.chatRoom.chatId,
                        isMeeting = state.chatRoom.isMeeting,
                    )
                )

                ChatRoomMenuOption.EndCallForAll -> navigationHandler.navigate(
                    ChatRoomEndCallForAllDialogNavKey(chatId = state.chatRoom.chatId)
                )

                ChatRoomMenuOption.Mute -> navigationHandler.navigate(
                    ChatRoomMuteDialogNavKey(
                        chatId = state.chatRoom.chatId,
                        options = actions.muteOptions(),
                    )
                )
            }
        },
        onCallAction = { action ->
            when (action) {
                ChatRoomCallAction.StartOrJoinMeeting ->
                    actions.onCallRequested(CallAfterPermission.StartOrJoinMeeting)

                ChatRoomCallAction.AnswerCall -> {
                    val isMicrophoneGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (isMicrophoneGranted) {
                        actions.onCallRequested(CallAfterPermission.AnswerCall)
                    } else {
                        // The incoming call screen lets the user answer with the microphone off,
                        // so that a denied microphone permission does not block the call.
                        navigationHandler.navigate(
                            LegacyMeetingNavKey(
                                chatId = chatId,
                                meetingInfo = MeetingNavKeyInfo.RingingCallWithMicrophoneOff,
                            )
                        )
                    }
                }

                ChatRoomCallAction.JoinCallFromOtherCall -> {
                    val state = uiState as? ChatRoomInfoUiState.Data
                    if (state != null) {
                        navigationHandler.navigate(
                            ChatRoomJoinAnswerCallDialogNavKey(
                                chatId = state.chatRoom.chatId,
                                isGroup = state.chatRoom.isGroup,
                                canHoldOtherCall = state.callsInOtherChats.size <= 1,
                            )
                        )
                    }
                }

                is ChatRoomCallAction.ReturnToCall -> navigationHandler.navigate(
                    LegacyMeetingNavKey(
                        chatId = action.chatId,
                        meetingInfo = MeetingNavKeyInfo.ReturnToInProgressCall(isGuest = false),
                    )
                )
            }
        },
        modifier = Modifier.testTag(CHAT_ROOM_ENTRY_TAG),
        onSelectClick = onSelectClick,
        selectionTopBar = selectionTopBar,
        bottomBar = bottomBar,
        content = content,
    )
}

/**
 * Calls that [ChatRoomInfoHost] makes to change the chat room.
 *
 * @property onCallRequested Requests a call action. The view model asks for the call
 * permissions, or opens the paywall.
 * @property onCallPermissionsResult Runs the requested call action. It receives true when the user
 * granted the microphone permission.
 * @property onClearHistory Clears the history of the chat room.
 * @property onMute Mutes the notifications of the chat room.
 * @property onEndCallForAll Ends the call of the chat room for all participants.
 * @property onInviteContacts Invites the contacts with these emails to the chat room.
 * @property onArchive Archives the chat room. It receives the title of the chat room.
 * @property onUnarchive Unarchives the chat room.
 * @property onUnmute Unmutes the notifications of the chat room.
 * @property muteOptions Gets the mute options of the chat room.
 * @property onOpenCallEventConsumed Consumes the event that opens a call.
 * @property onCloseEventConsumed Consumes the event that closes the chat room.
 * @property onOpenWaitingRoomEventConsumed Consumes the event that opens the waiting room.
 * @property onPaywallEventConsumed Consumes the event that opens the paywall.
 * @property onMicrophonePermissionDeniedEventConsumed Consumes the event that shows that the
 * microphone permission is denied.
 * @property onRequestCallPermissionsEventConsumed Consumes the event that requests the call
 * permissions.
 * @property onMessageEventConsumed Consumes the event that shows a snackbar.
 */
internal data class ChatRoomInfoActions(
    val onCallRequested: (CallAfterPermission) -> Unit,
    val onCallPermissionsResult: (isMicrophoneGranted: Boolean) -> Unit,
    val onClearHistory: () -> Unit,
    val onMute: (ChatPushNotificationMuteOption) -> Unit,
    val onEndCallForAll: () -> Unit,
    val onInviteContacts: (contactEmails: List<String>) -> Unit,
    val onArchive: (title: String) -> Unit,
    val onUnarchive: () -> Unit,
    val onUnmute: () -> Unit,
    val muteOptions: () -> List<ChatPushNotificationMuteOption>,
    val onOpenCallEventConsumed: () -> Unit,
    val onCloseEventConsumed: () -> Unit,
    val onOpenWaitingRoomEventConsumed: () -> Unit,
    val onPaywallEventConsumed: () -> Unit,
    val onMicrophonePermissionDeniedEventConsumed: () -> Unit,
    val onRequestCallPermissionsEventConsumed: () -> Unit,
    val onMessageEventConsumed: () -> Unit,
)

private fun ChatRoomInfoUiState.Data.chatTitle(noteToSelfTitle: String) =
    if (chatRoom.isNoteToSelf) noteToSelfTitle else chatRoom.title

/**
 * The destination that opens the information of the chat room: the chat information for a note
 * to self chat or a pending scheduled meeting, the group information for another group and the
 * contact information for a 1:1 chat.
 */
internal fun ChatRoomInfoUiState.Data.chatInfoNavKey(): NavKey {
    val chatId = chatRoom.chatId
    val scheduledMeetingId = scheduledMeetingId
    return when {
        chatRoom.isNoteToSelf -> ChatInfoNavKey(chatId = chatId)
        isScheduledMeetingPending && chatRoom.isActive && scheduledMeetingId != null ->
            ChatInfoNavKey(chatId = chatId, scheduledMeetingId = scheduledMeetingId)

        chatRoom.isGroup -> GroupChatInfoNavKey(chatId = chatId)
        else -> ContactInfoNavKey(chatId = chatId)
    }
}

private fun CallToOpen.toNavKey() = LegacyMeetingNavKey(
    chatId = chatId,
    meetingInfo = MeetingNavKeyInfo.OpenCall(
        callId = callId,
        isGuest = isGuest,
        hasLocalVideo = hasLocalVideo,
        isOutgoing = isOutgoing,
        answer = isAnswer,
    ),
)

private fun callPermissions(): Array<String> = buildList {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        add(Manifest.permission.BLUETOOTH_CONNECT)
    }
    add(Manifest.permission.CAMERA)
    add(Manifest.permission.RECORD_AUDIO)
}.toTypedArray()

private fun ChatRoomMenuOption.analyticsEvent() = when (this) {
    is ChatRoomMenuOption.AudioCall -> ChatConversationCallMenuToolbarEvent
    is ChatRoomMenuOption.VideoCall -> ChatConversationVideoMenuToolbarEvent
    ChatRoomMenuOption.AddParticipants -> ChatConversationAddParticipantsMenuToolbarEvent
    ChatRoomMenuOption.Info -> ChatConversationInfoMenuToolbarEvent
    ChatRoomMenuOption.ClearHistory -> ChatConversationClearMenuToolbarEvent
    ChatRoomMenuOption.Archive -> ChatConversationArchiveMenuToolbarEvent
    ChatRoomMenuOption.Unarchive -> ChatConversationUnarchiveMenuToolbarEvent
    ChatRoomMenuOption.EndCallForAll -> ChatConversationEndCallForAllMenuToolbarEvent
    ChatRoomMenuOption.Mute -> ChatConversationMuteMenuToolbarEvent
    ChatRoomMenuOption.Unmute -> null
}
