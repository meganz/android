package mega.privacy.android.feature.chat.navigation

import android.Manifest
import android.annotation.SuppressLint
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.feature.chat.meeting.call.isJoined
import mega.privacy.android.feature.chat.room.info.ChatRoomInfoViewModel
import mega.privacy.android.feature.chat.room.info.model.CallToOpen
import mega.privacy.android.feature.chat.room.info.model.ChatRoomInfoUiState
import mega.privacy.android.feature.chat.room.info.model.ChatRoomMenuOption
import mega.privacy.android.feature.chat.room.view.ChatRoomAppBarTexts
import mega.privacy.android.feature.chat.room.view.ChatRoomCallAction
import mega.privacy.android.feature.chat.room.view.ChatRoomCallTexts
import mega.privacy.android.feature.chat.room.view.ChatRoomScreen
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.ContactInfoNavKey
import mega.privacy.android.navigation.destination.LegacyMeetingNavKey
import mega.privacy.android.navigation.destination.MeetingNavKeyInfo
import mega.privacy.android.navigation.destination.UpgradeAccountNavKey
import mega.privacy.mobile.analytics.event.ChatConversationAddParticipantsMenuToolbarEvent
import mega.privacy.mobile.analytics.event.ChatConversationArchiveMenuToolbarEvent
import mega.privacy.mobile.analytics.event.ChatConversationCallMenuToolbarEvent
import mega.privacy.mobile.analytics.event.ChatConversationClearMenuToolbarEvent
import mega.privacy.mobile.analytics.event.ChatConversationEndCallForAllMenuToolbarEvent
import mega.privacy.mobile.analytics.event.ChatConversationInfoMenuToolbarEvent
import mega.privacy.mobile.analytics.event.ChatConversationMuteMenuToolbarEvent
import mega.privacy.mobile.analytics.event.ChatConversationScreenEvent
import mega.privacy.mobile.analytics.event.ChatConversationUnarchiveMenuToolbarEvent
import mega.privacy.mobile.analytics.event.ChatConversationVideoMenuToolbarEvent
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Entry point for the single-activity chat room, hosted in MegaActivity behind the `nchat` remote
 * flag (`ApiFeatures.SingleActivityChatRoom`).
 *
 * Hosted by the app module's gated `ChatNavKey` and `ShowChatMessagesNavKey` destinations. It
 * hosts [ChatRoomInfoViewModel] and opens the call, the waiting room, the upgrade to the Pro plan,
 * the contact info and the chat room close from its events.
 *
 * @param navigationHandler Opens the destinations of the chat room.
 * @param chatId Id of the chat room to open.
 * @param action Legacy intent action the chat room was opened with, if any.
 * @param link Chat link the chat room was opened from, if any.
 * @param openFromList Whether the chat room was opened from the chat list.
 * @param appBarTexts Texts of the app bar that the app module supplies.
 * @param callTexts Texts of the call buttons, the banner and the join button that the app
 * module supplies.
 * @param onOpenWaitingRoom Opens the waiting room of the meeting of the chat room, because only a
 * host can start or join the meeting directly. It receives the id of the chat room.
 * @param onBack Leaves the chat room.
 */
@SuppressLint("ComposeViewModelInjection")
@Composable
fun ChatRoomEntry(
    navigationHandler: NavigationHandler,
    chatId: Long,
    action: String?,
    link: String?,
    openFromList: Boolean,
    appBarTexts: ChatRoomAppBarTexts,
    callTexts: ChatRoomCallTexts,
    onOpenWaitingRoom: (chatId: Long) -> Unit,
    onBack: () -> Unit,
) {
    val viewModel = hiltViewModel<ChatRoomInfoViewModel, ChatRoomInfoViewModel.Factory> { factory ->
        factory.create(
            ChatRoomInfoViewModel.Args(chatId = chatId, chatLink = link)
        )
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val noteToSelfTitle = stringResource(sharedR.string.chat_note_to_self_chat_title)
    var callAfterPermission by rememberSaveable { mutableStateOf(CallAfterPermission.AudioCall) }
    val callPermissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.RECORD_AUDIO] == true) {
            when (callAfterPermission) {
                CallAfterPermission.AudioCall -> viewModel.onStartCall(isVideo = false)
                CallAfterPermission.VideoCall -> viewModel.onStartCall(isVideo = true)
                CallAfterPermission.StartOrJoinMeeting -> viewModel.onStartOrJoinMeeting()
                CallAfterPermission.AnswerCall -> viewModel.onAnswerCall()
                CallAfterPermission.HoldAndAnswerCall -> viewModel.onHoldAndAnswerCall()
            }
        }
    }
    val requestCallPermissions = { call: CallAfterPermission ->
        callAfterPermission = call
        callPermissionsLauncher.launch(callPermissions())
    }

    LifecycleResumeEffect(chatId) {
        viewModel.onChatShown()
        Analytics.tracker.trackEvent(ChatConversationScreenEvent)
        onPauseOrDispose { viewModel.onChatHidden() }
    }

    when (val state = uiState) {
        is ChatRoomInfoUiState.Unavailable -> LaunchedEffect(Unit) { onBack() }

        is ChatRoomInfoUiState.Data -> {
            EventEffect(
                event = state.openCallEvent,
                onConsumed = viewModel::onOpenCallEventConsumed,
            ) { call -> navigationHandler.navigate(call.toNavKey()) }
            EventEffect(
                event = state.closeEvent,
                onConsumed = viewModel::onCloseEventConsumed,
            ) { onBack() }
            EventEffect(
                event = state.openWaitingRoomEvent,
                onConsumed = viewModel::onOpenWaitingRoomEventConsumed,
            ) { onOpenWaitingRoom(state.chatRoom.chatId) }
            EventEffect(
                event = state.upgradeToProPlanEvent,
                onConsumed = viewModel::onUpgradeToProPlanEventConsumed,
            ) { navigationHandler.navigate(UpgradeAccountNavKey()) }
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
                    val isInAnotherCall = state.callsInOtherChats.any { it.status?.isJoined == true }
                    if (!isInAnotherCall) {
                        requestCallPermissions(
                            if (option is ChatRoomMenuOption.VideoCall) {
                                CallAfterPermission.VideoCall
                            } else {
                                CallAfterPermission.AudioCall
                            }
                        )
                    }
                }

                ChatRoomMenuOption.Info -> if (!state.chatRoom.isGroup && !state.chatRoom.isNoteToSelf) {
                    navigationHandler.navigate(ContactInfoNavKey(chatId = state.chatRoom.chatId))
                }

                ChatRoomMenuOption.Archive -> viewModel.onArchive(
                    title = if (state.chatRoom.isNoteToSelf) noteToSelfTitle else state.chatRoom.title
                )

                ChatRoomMenuOption.Unarchive -> viewModel.onUnarchive()
                ChatRoomMenuOption.Unmute -> viewModel.onUnmute()

                // These options need a confirmation dialog, a mute sheet or a contact picker,
                // and the chat room does not have these destinations yet.
                ChatRoomMenuOption.AddParticipants,
                ChatRoomMenuOption.ClearHistory,
                ChatRoomMenuOption.EndCallForAll,
                ChatRoomMenuOption.Mute -> Unit
            }
        },
        onCallAction = { action ->
            when (action) {
                ChatRoomCallAction.StartOrJoinMeeting ->
                    requestCallPermissions(CallAfterPermission.StartOrJoinMeeting)

                ChatRoomCallAction.AnswerCall -> requestCallPermissions(CallAfterPermission.AnswerCall)
                ChatRoomCallAction.JoinCallFromOtherCall ->
                    requestCallPermissions(CallAfterPermission.HoldAndAnswerCall)

                is ChatRoomCallAction.ReturnToCall -> navigationHandler.navigate(
                    LegacyMeetingNavKey(
                        chatId = action.chatId,
                        meetingInfo = MeetingNavKeyInfo.ReturnToInProgressCall(isGuest = false),
                    )
                )

                ChatRoomCallAction.JoinChat -> viewModel.onJoinChat()
            }
        },
        modifier = Modifier.testTag(CHAT_ROOM_ENTRY_TAG),
    )
}

/**
 * The call action that runs after the user grants the call permissions.
 */
private enum class CallAfterPermission {
    AudioCall,
    VideoCall,
    StartOrJoinMeeting,
    AnswerCall,
    HoldAndAnswerCall,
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

/**
 * Test tag of the [ChatRoomEntry] screen.
 */
const val CHAT_ROOM_ENTRY_TAG = "chat_room_entry"
