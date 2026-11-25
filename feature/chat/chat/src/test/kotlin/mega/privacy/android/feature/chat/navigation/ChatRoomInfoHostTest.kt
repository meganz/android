package mega.privacy.android.feature.chat.navigation

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.triggered
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.menu.TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.analytics.tracker.AnalyticsTracker
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.entity.chat.ChatPushNotificationMuteOption
import mega.privacy.android.feature.chat.room.info.ChatRoomInfoViewModel
import mega.privacy.android.feature.chat.room.info.model.CallAfterPermission
import mega.privacy.android.feature.chat.room.info.model.ChatRoomInfoMessage
import mega.privacy.android.feature.chat.room.info.model.ChatRoomInfoUiState
import mega.privacy.android.feature.chat.room.info.model.ChatRoomMenuOption
import mega.privacy.android.feature.chat.room.info.model.InviteContactToChatResult
import mega.privacy.android.feature.chat.room.view.CHAT_ROOM_ADD_PARTICIPANTS_ACTION_TAG
import mega.privacy.android.feature.chat.room.view.CHAT_ROOM_AUDIO_CALL_ACTION_TAG
import mega.privacy.android.feature.chat.room.view.CHAT_ROOM_CLEAR_HISTORY_ACTION_TAG
import mega.privacy.android.feature.chat.room.view.CHAT_ROOM_END_CALL_FOR_ALL_ACTION_TAG
import mega.privacy.android.feature.chat.room.view.CHAT_ROOM_MUTE_ACTION_TAG
import mega.privacy.android.feature.chat.room.view.CHAT_ROOM_VIDEO_CALL_ACTION_TAG
import mega.privacy.android.feature.chat.room.view.ChatRoomMessageTexts
import mega.privacy.android.feature.chat.room.view.previewChatRoomAppBarTexts
import mega.privacy.android.feature.chat.room.view.previewChatRoomCallTexts
import mega.privacy.android.feature.chat.room.view.previewChatRoomInfoUiState
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.AddChatParticipantsNavKey
import mega.privacy.android.navigation.destination.LegacyMeetingNavKey
import mega.privacy.android.navigation.destination.LegacyWaitingRoomNavKey
import mega.privacy.android.navigation.destination.MeetingNavKeyInfo
import mega.privacy.android.navigation.destination.OverDiskQuotaPaywallWarningNavKey
import mega.privacy.android.navigation.destination.WaitingRoomNavKeyInfo
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.robolectric.Shadows.shadowOf
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
class ChatRoomInfoHostTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val callTexts = previewChatRoomCallTexts()
    private val messageTexts = ChatRoomMessageTexts(
        notificationsUnmuted = "Unmuted",
        mutedFor = { period -> "Muted for $period" },
        mutedUntil = { hour, time -> "Muted until $time ($hour)" },
        mutedUntilTomorrow = { hour, time -> "Muted until tomorrow at $time ($hour)" },
        contactAdded = "Participant added",
        contactAlreadyParticipates = "Already a participant",
        contactNotAdded = "Participant not added",
        contactsAdded = { count -> "$count participants added" },
        someContactsNotAdded = { added, notAdded -> "$added added, $notAdded not added" },
    )
    private val snackbarHostState = SnackbarHostState()
    private val muteOptions = listOf(
        ChatPushNotificationMuteOption.Mute30Minutes,
        ChatPushNotificationMuteOption.MuteUntilTurnBackOn,
    )
    private val uiState = MutableStateFlow<ChatRoomInfoUiState>(previewChatRoomInfoUiState())
    private val dialogResult = MutableStateFlow<ChatRoomDialogResult?>(null)
    private val pickedEmails = MutableStateFlow<List<String>?>(null)
    private val viewModel = mock<ChatRoomInfoViewModel> {
        on { uiState } doReturn uiState
        on { muteOptions() } doReturn muteOptions
    }
    private val navigationHandler = mock<NavigationHandler> {
        on { monitorResult<ChatRoomDialogResult>(ChatRoomDialogResult.KEY) } doReturn dialogResult
        on { takeResult<ChatRoomDialogResult>(ChatRoomDialogResult.KEY) } doAnswer {
            dialogResult.getAndUpdate { null }
        }
        on { monitorResult<List<String>>(AddChatParticipantsNavKey.KEY) } doReturn pickedEmails
        on { takeResult<List<String>>(AddChatParticipantsNavKey.KEY) } doAnswer {
            pickedEmails.getAndUpdate { null }
        }
    }

    private var isRecordAudioGranted = true
    private val deletedMessageIds = mutableListOf<List<Long>>()
    private val requestedPermissions = mutableListOf<List<String>>()
    private val registryOwner = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                val permissions = (input as Array<*>).map { it.toString() }
                requestedPermissions.add(permissions)
                dispatchResult(
                    requestCode,
                    permissions.associateWith { isRecordAudioGranted },
                )
            }
        }
    }

    @Before
    fun setUp() {
        Analytics.initialise(mock<AnalyticsTracker>())
    }

    @After
    fun tearDown() {
        Analytics.initialise(null)
    }

    @Test
    fun `test that the clear history option opens the clear history dialog`() {
        setEntry(stateWithMenuOptions(ChatRoomMenuOption.ClearHistory))

        clickMenuOption(CHAT_ROOM_CLEAR_HISTORY_ACTION_TAG)

        verify(navigationHandler).navigate(
            ChatRoomClearHistoryDialogNavKey(chatId = CHAT_ID, isMeeting = false)
        )
    }

    @Test
    fun `test that the mute option opens the mute dialog with the mute options`() {
        setEntry(stateWithMenuOptions(ChatRoomMenuOption.Mute))

        clickMenuOption(CHAT_ROOM_MUTE_ACTION_TAG)

        verify(navigationHandler).navigate(
            ChatRoomMuteDialogNavKey(chatId = CHAT_ID, options = muteOptions)
        )
    }

    @Test
    fun `test that the end call for all option opens the end call for all dialog`() {
        setEntry(stateWithMenuOptions(ChatRoomMenuOption.EndCallForAll))

        clickMenuOption(CHAT_ROOM_END_CALL_FOR_ALL_ACTION_TAG)

        verify(navigationHandler).navigate(ChatRoomEndCallForAllDialogNavKey(chatId = CHAT_ID))
    }

    @Test
    fun `test that the add participants option opens the no contacts dialog when the user has no contacts`() {
        setEntry(stateWithMenuOptions(ChatRoomMenuOption.AddParticipants).copy(hasAnyContact = false))

        clickMenuOption(CHAT_ROOM_ADD_PARTICIPANTS_ACTION_TAG)

        verify(navigationHandler).navigate(
            ChatRoomInviteContactsDialogNavKey(allContactsAdded = false)
        )
    }

    @Test
    fun `test that the add participants option opens the all contacts added dialog when all contacts participate`() {
        setEntry(
            stateWithMenuOptions(ChatRoomMenuOption.AddParticipants)
                .copy(allContactsParticipateInChat = true)
        )

        clickMenuOption(CHAT_ROOM_ADD_PARTICIPANTS_ACTION_TAG)

        verify(navigationHandler).navigate(
            ChatRoomInviteContactsDialogNavKey(allContactsAdded = true)
        )
    }

    @Test
    fun `test that the add participants option opens the contact picker when contacts can be added`() {
        setEntry(stateWithMenuOptions(ChatRoomMenuOption.AddParticipants))

        clickMenuOption(CHAT_ROOM_ADD_PARTICIPANTS_ACTION_TAG)

        verify(navigationHandler).navigate(AddChatParticipantsNavKey(chatId = CHAT_ID))
    }

    @Test
    fun `test that onInviteContacts is called with the picked emails when the contact picker returns them`() {
        setEntry(previewChatRoomInfoUiState())

        pickedEmails.value = listOf("alice@example.com", "bob@example.com")
        composeRule.waitForIdle()

        verify(viewModel).onInviteContacts(listOf("alice@example.com", "bob@example.com"))
    }

    @Test
    fun `test that onInviteContacts is not called when the contact picker returns no emails`() {
        setEntry(previewChatRoomInfoUiState())

        pickedEmails.value = emptyList()
        composeRule.waitForIdle()

        verify(viewModel, never()).onInviteContacts(any())
    }

    @Test
    fun `test that onClearHistory is called when the clear history dialog returns its result`() {
        setEntry(previewChatRoomInfoUiState())

        returnDialogResult(ChatRoomDialogResult.ClearHistory(CHAT_ID))

        verify(viewModel).onClearHistory()
    }

    @Test
    fun `test that onMute is called with the option when the mute dialog returns its result`() {
        setEntry(previewChatRoomInfoUiState())

        returnDialogResult(
            ChatRoomDialogResult.Mute(
                chatId = CHAT_ID,
                option = ChatPushNotificationMuteOption.Mute30Minutes,
            )
        )

        verify(viewModel).onMute(ChatPushNotificationMuteOption.Mute30Minutes)
    }

    @Test
    fun `test that onEndCallForAll is called when the end call for all dialog returns its result`() {
        setEntry(previewChatRoomInfoUiState())

        returnDialogResult(ChatRoomDialogResult.EndCallForAll(CHAT_ID))

        verify(viewModel).onEndCallForAll()
    }

    @Test
    fun `test that onDeleteMessages is called with the message ids when the delete messages dialog returns its result`() {
        setEntry(previewChatRoomInfoUiState())

        returnDialogResult(
            ChatRoomDialogResult.DeleteMessages(chatId = CHAT_ID, messageIds = listOf(10L, 11L))
        )

        assertThat(deletedMessageIds).containsExactly(listOf(10L, 11L))
    }

    @Test
    fun `test that a dialog result is ignored when it is for another chat room`() {
        setEntry(previewChatRoomInfoUiState())

        returnDialogResult(ChatRoomDialogResult.ClearHistory(OTHER_CHAT_ID))

        verify(viewModel, never()).onClearHistory()
        verify(navigationHandler, never())
            .takeResult<ChatRoomDialogResult>(ChatRoomDialogResult.KEY)
    }

    @Test
    fun `test that onCallRequested is called with HoldAndAnswerCall when the join answer dialog returns hold and answer`() {
        setEntry(previewChatRoomInfoUiState())

        returnDialogResult(ChatRoomDialogResult.HoldAndAnswerCall(CHAT_ID))

        verify(viewModel).onCallRequested(CallAfterPermission.HoldAndAnswerCall)
    }

    @Test
    fun `test that onCallRequested is called with EndAndAnswerCall when the join answer dialog returns end and answer`() {
        setEntry(previewChatRoomInfoUiState())

        returnDialogResult(ChatRoomDialogResult.EndAndAnswerCall(CHAT_ID))

        verify(viewModel).onCallRequested(CallAfterPermission.EndAndAnswerCall)
    }

    @Test
    fun `test that the audio call option opens the participating in a call dialog when the user is in another call`() {
        setEntry(
            previewChatRoomInfoUiState().copy(
                callsInOtherChats = persistentListOf(
                    call(chatId = OTHER_CHAT_ID, status = ChatCallStatus.InProgress)
                ),
            )
        )

        composeRule.onNodeWithTag(CHAT_ROOM_AUDIO_CALL_ACTION_TAG).performClick()

        verify(navigationHandler).navigate(
            ChatRoomParticipatingInACallDialogNavKey(callChatId = OTHER_CHAT_ID)
        )
        assertThat(requestedPermissions).isEmpty()
        verify(viewModel, never()).onCallRequested(any())
    }

    @Test
    fun `test that the video call option opens the participating in a call dialog when the user is in another call`() {
        setEntry(
            previewChatRoomInfoUiState().copy(
                callsInOtherChats = persistentListOf(
                    call(chatId = OTHER_CHAT_ID, status = ChatCallStatus.InProgress)
                ),
            )
        )

        composeRule.onNodeWithTag(CHAT_ROOM_VIDEO_CALL_ACTION_TAG).performClick()

        verify(navigationHandler).navigate(
            ChatRoomParticipatingInACallDialogNavKey(callChatId = OTHER_CHAT_ID)
        )
        verify(viewModel, never()).onCallRequested(any())
    }

    @Test
    fun `test that the audio call option calls onCallRequested with AudioCall when the user is in no other call`() {
        setEntry(previewChatRoomInfoUiState())

        composeRule.onNodeWithTag(CHAT_ROOM_AUDIO_CALL_ACTION_TAG).performClick()

        verify(viewModel).onCallRequested(CallAfterPermission.AudioCall)
    }

    @Test
    fun `test that the video call option calls onCallRequested with VideoCall when the user is in no other call`() {
        setEntry(previewChatRoomInfoUiState())

        composeRule.onNodeWithTag(CHAT_ROOM_VIDEO_CALL_ACTION_TAG).performClick()

        verify(viewModel).onCallRequested(CallAfterPermission.VideoCall)
    }

    @Test
    fun `test that a call action does not request the call permissions before the state asks for them`() {
        setEntry(previewChatRoomInfoUiState())

        composeRule.onNodeWithTag(CHAT_ROOM_AUDIO_CALL_ACTION_TAG).performClick()

        assertThat(requestedPermissions).isEmpty()
        verify(viewModel, never()).onCallPermissionsResult(any())
    }

    @Test
    fun `test that the call permissions are requested and onCallPermissionsResult is called with true when the state asks for them`() {
        setEntry(previewChatRoomInfoUiState().copy(requestCallPermissionsEvent = triggered))

        assertThat(requestedPermissions.single()).contains(Manifest.permission.RECORD_AUDIO)
        verify(viewModel).onCallPermissionsResult(true)
        verify(viewModel).onRequestCallPermissionsEventConsumed()
    }

    @Test
    fun `test that onCallPermissionsResult is called with false when the record audio permission is denied`() {
        isRecordAudioGranted = false
        setEntry(previewChatRoomInfoUiState().copy(requestCallPermissionsEvent = triggered))

        assertThat(requestedPermissions).hasSize(1)
        verify(viewModel).onCallPermissionsResult(false)
    }

    @Test
    fun `test that the paywall opens when the state has the paywall event`() {
        setEntry(previewChatRoomInfoUiState().copy(paywallEvent = triggered))

        verify(navigationHandler).navigate(OverDiskQuotaPaywallWarningNavKey)
        verify(viewModel).onPaywallEventConsumed()
    }

    @Test
    fun `test that the waiting room opens when the state has the open waiting room event`() {
        setEntry(previewChatRoomInfoUiState().copy(openWaitingRoomEvent = triggered))

        verify(navigationHandler).navigate(
            LegacyWaitingRoomNavKey(
                chatId = CHAT_ID,
                waitingRoomInfo = WaitingRoomNavKeyInfo.OpenFromChat,
            )
        )
        verify(viewModel).onOpenWaitingRoomEventConsumed()
    }

    @Test
    fun `test that the microphone permission denied event is consumed when the state has it`() {
        setEntry(previewChatRoomInfoUiState().copy(microphonePermissionDeniedEvent = triggered))

        verify(viewModel).onMicrophonePermissionDeniedEventConsumed()
    }

    @Test
    fun `test that the bottom answer button opens the join answer call dialog when the user is in another call`() {
        setEntry(
            previewChatRoomInfoUiState().copy(
                callInThisChat = call(chatId = CHAT_ID, status = ChatCallStatus.UserNoPresent),
                callsInOtherChats = persistentListOf(
                    call(chatId = OTHER_CHAT_ID, status = ChatCallStatus.InProgress)
                ),
            )
        )

        composeRule.onNodeWithText(callTexts.answerCallAction).performClick()

        verify(navigationHandler).navigate(
            ChatRoomJoinAnswerCallDialogNavKey(
                chatId = CHAT_ID,
                isGroup = false,
                canHoldOtherCall = true,
            )
        )
        assertThat(requestedPermissions).isEmpty()
    }

    @Test
    fun `test that the bottom join button opens the join answer call dialog that cannot hold when the user is in two other calls`() {
        setEntry(
            previewChatRoomInfoUiState(isGroup = true).copy(
                callInThisChat = call(chatId = CHAT_ID, status = ChatCallStatus.UserNoPresent),
                callsInOtherChats = persistentListOf(
                    call(chatId = OTHER_CHAT_ID, status = ChatCallStatus.InProgress),
                    call(chatId = THIRD_CHAT_ID, status = ChatCallStatus.InProgress)
                        .copy(isOnHold = true),
                ),
            )
        )

        composeRule.onNodeWithText(callTexts.joinCallAction).performClick()

        verify(navigationHandler).navigate(
            ChatRoomJoinAnswerCallDialogNavKey(
                chatId = CHAT_ID,
                isGroup = true,
                canHoldOtherCall = false,
            )
        )
    }

    @Test
    fun `test that onCallRequested is called with AnswerCall when the banner answers the call and the microphone permission is granted`() {
        shadowOf(composeRule.activity.application).grantPermissions(Manifest.permission.RECORD_AUDIO)
        setEntry(
            previewChatRoomInfoUiState().copy(
                callInThisChat = call(chatId = CHAT_ID, status = ChatCallStatus.UserNoPresent),
            )
        )

        composeRule.onNodeWithText(callTexts.joinCall).performClick()

        verify(viewModel).onCallRequested(CallAfterPermission.AnswerCall)
    }

    @Test
    fun `test that the ringing call opens with the microphone off when the banner answers the call and the microphone permission is denied`() {
        shadowOf(composeRule.activity.application).denyPermissions(Manifest.permission.RECORD_AUDIO)
        setEntry(
            previewChatRoomInfoUiState().copy(
                callInThisChat = call(chatId = CHAT_ID, status = ChatCallStatus.UserNoPresent),
            )
        )

        composeRule.onNodeWithText(callTexts.joinCall).performClick()

        verify(navigationHandler).navigate(
            LegacyMeetingNavKey(
                chatId = CHAT_ID,
                meetingInfo = MeetingNavKeyInfo.RingingCallWithMicrophoneOff,
            )
        )
        verify(viewModel, never()).onCallRequested(any())
    }

    @Test
    fun `test that the muted message shows in a snackbar and is consumed when notifications are muted`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.MuteResult(ChatPushNotificationMuteOption.Mute),
            expectedText = getString(sharedR.string.chat_list_notifications_muted_message),
        )
    }

    @Test
    fun `test that the muted message shows in a snackbar and is consumed when notifications are muted until turned back on`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.MuteResult(
                ChatPushNotificationMuteOption.MuteUntilTurnBackOn
            ),
            expectedText = getString(sharedR.string.chat_list_notifications_muted_message),
        )
    }

    @Test
    fun `test that the unmuted message shows in a snackbar and is consumed when notifications are enabled`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.MuteResult(ChatPushNotificationMuteOption.Unmute),
            expectedText = "Unmuted",
        )
    }

    @Test
    fun `test that the muted for message shows 30 minutes in a snackbar and is consumed when notifications are muted for 30 minutes`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.MuteResult(ChatPushNotificationMuteOption.Mute30Minutes),
            expectedText = "Muted for 30 minutes",
        )
    }

    @Test
    fun `test that the muted for message shows 1 hour in a snackbar and is consumed when notifications are muted for 1 hour`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.MuteResult(ChatPushNotificationMuteOption.Mute1Hour),
            expectedText = "Muted for 1 hour",
        )
    }

    @Test
    fun `test that the muted for message shows 6 hours in a snackbar and is consumed when notifications are muted for 6 hours`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.MuteResult(ChatPushNotificationMuteOption.Mute6Hours),
            expectedText = "Muted for 6 hours",
        )
    }

    @Test
    fun `test that the muted for message shows 24 hours in a snackbar and is consumed when notifications are muted for 24 hours`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.MuteResult(ChatPushNotificationMuteOption.Mute24Hours),
            expectedText = "Muted for 24 hours",
        )
    }

    @Test
    fun `test that the muted until message shows the morning time in a snackbar and is consumed when notifications are muted until this morning`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.MuteResult(
                ChatPushNotificationMuteOption.MuteUntilThisMorning
            ),
            expectedText = "Muted until 08:00 (8)",
        )
    }

    @Test
    fun `test that the muted until tomorrow message shows the morning time in a snackbar and is consumed when notifications are muted until tomorrow morning`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.MuteResult(
                ChatPushNotificationMuteOption.MuteUntilTomorrowMorning
            ),
            expectedText = "Muted until tomorrow at 08:00 (8)",
        )
    }

    @Test
    fun `test that the contact added message shows in a snackbar and is consumed when one contact is invited`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.InviteResult(
                InviteContactToChatResult.OnlyOneContactAdded
            ),
            expectedText = "Participant added",
        )
    }

    @Test
    fun `test that the contacts added message shows the count in a snackbar and is consumed when several contacts are invited`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.InviteResult(
                InviteContactToChatResult.MultipleContactsAdded(success = 3)
            ),
            expectedText = "3 participants added",
        )
    }

    @Test
    fun `test that the already a participant message shows in a snackbar and is consumed when the contact is already in the chat room`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.InviteResult(
                InviteContactToChatResult.AlreadyExistsError
            ),
            expectedText = "Already a participant",
        )
    }

    @Test
    fun `test that the contact not added message shows in a snackbar and is consumed when the invitation fails`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.InviteResult(InviteContactToChatResult.GeneralError),
            expectedText = "Participant not added",
        )
    }

    @Test
    fun `test that the some not added message shows the counts in a snackbar and is consumed when some invitations fail`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.InviteResult(
                InviteContactToChatResult.SomeAddedSomeNot(success = 2, error = 1)
            ),
            expectedText = "2 added, 1 not added",
        )
    }

    @Test
    fun `test that the history cleared message shows in a snackbar and is consumed when the history is cleared`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.HistoryCleared,
            expectedText = getString(sharedR.string.clear_history_success),
        )
    }

    @Test
    fun `test that the clear history error shows in a snackbar and is consumed when clearing the history fails`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.ClearHistoryFailed,
            expectedText = getString(sharedR.string.clear_history_error),
        )
    }

    @Test
    fun `test that the archive error shows the chat title in a snackbar and is consumed when archiving fails`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.ArchiveFailed,
            expectedText = getString(sharedR.string.error_archive_chat, CHAT_TITLE),
        )
    }

    @Test
    fun `test that the archive error shows the note to self title in a snackbar when archiving the note to self chat fails`() {
        val state = previewChatRoomInfoUiState()
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.ArchiveFailed,
            expectedText = getString(
                sharedR.string.error_archive_chat,
                getString(sharedR.string.chat_note_to_self_chat_title),
            ),
            state = state.copy(chatRoom = state.chatRoom.copy(isNoteToSelf = true)),
        )
    }

    @Test
    fun `test that the unarchived message shows the chat title in a snackbar and is consumed when the chat room is unarchived`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.Unarchived,
            expectedText = getString(sharedR.string.success_unarchive_chat, CHAT_TITLE),
        )
    }

    @Test
    fun `test that the unarchive error shows the chat title in a snackbar and is consumed when unarchiving fails`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.UnarchiveFailed,
            expectedText = getString(sharedR.string.error_unarchive_chat, CHAT_TITLE),
        )
    }

    @Test
    fun `test that the too many participants error shows in a snackbar and is consumed when the call is full`() {
        assertMessageShowsSnackbar(
            message = ChatRoomInfoMessage.TooManyParticipants,
            expectedText = getString(sharedR.string.call_error_too_many_participants),
        )
    }

    private fun setEntry(state: ChatRoomInfoUiState) {
        uiState.value = state
        composeRule.setContent {
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides registryOwner,
                LocalSnackBarHostState provides snackbarHostState,
            ) {
                AndroidThemeForPreviews {
                    val currentState by uiState.collectAsState()
                    ChatRoomInfoHost(
                        uiState = currentState,
                        actions = rememberChatRoomInfoActions(viewModel),
                        navigationHandler = navigationHandler,
                        chatId = CHAT_ID,
                        appBarTexts = previewChatRoomAppBarTexts(),
                        callTexts = callTexts,
                        messageTexts = messageTexts,
                        onBack = {},
                        onDeleteMessages = { deletedMessageIds.add(it) },
                        onSelectClick = null,
                        selectionTopBar = null,
                        bottomBar = {},
                        content = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun assertMessageShowsSnackbar(
        message: ChatRoomInfoMessage,
        expectedText: String,
        state: ChatRoomInfoUiState.Data = previewChatRoomInfoUiState(),
    ) {
        setEntry(state.copy(messageEvent = triggered(message)))

        assertThat(snackbarHostState.currentSnackbarData?.visuals?.message)
            .isEqualTo(expectedText)
        verify(viewModel).onMessageEventConsumed()
    }

    private fun getString(id: Int, vararg args: Any) =
        composeRule.activity.getString(id, *args)

    private fun stateWithMenuOptions(vararg options: ChatRoomMenuOption) =
        previewChatRoomInfoUiState().copy(menuOptions = persistentListOf(*options))

    private fun clickMenuOption(tag: String) {
        if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty()) {
            composeRule.onNodeWithTag(TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE).performClick()
        }
        composeRule.onNodeWithTag(tag).performClick()
    }

    private fun returnDialogResult(result: ChatRoomDialogResult) {
        dialogResult.value = result
        composeRule.waitForIdle()
    }

    private fun call(chatId: Long, status: ChatCallStatus) = ChatCall(
        chatId = chatId,
        callId = chatId + 100,
        status = status,
    )

    private companion object {
        const val CHAT_ID = 1L
        const val OTHER_CHAT_ID = 2L
        const val THIRD_CHAT_ID = 3L
        const val CHAT_TITLE = "Alice Smith"
    }
}
