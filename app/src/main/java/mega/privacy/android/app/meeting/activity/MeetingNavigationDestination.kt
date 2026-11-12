package mega.privacy.android.app.meeting.activity

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import dagger.Lazy
import dagger.hilt.android.EntryPointAccessors
import mega.privacy.android.app.components.ChatManagement
import mega.privacy.android.app.globalmanagement.MegaChatRequestHandler
import mega.privacy.android.app.meeting.CallServiceStarterEntryPoint
import mega.privacy.android.app.meeting.gateway.RTCAudioManagerGateway
import mega.privacy.android.app.presentation.meeting.CreateScheduledMeetingActivity
import mega.privacy.android.app.presentation.meeting.WaitingRoomActivity
import mega.privacy.android.app.utils.CallUtil
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.call.SetChatVideoInDeviceUseCase
import mega.privacy.android.feature.chat.navigation.CreateMeetingEntry
import mega.privacy.android.feature.chat.navigation.JoinMeetingAsGuestEntry
import mega.privacy.android.feature.chat.navigation.JoinMeetingEntry
import mega.privacy.android.feature.chat.navigation.MeetingHasEndedDialogNavKey
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagGate
import mega.privacy.android.navigation.contract.navOptions
import mega.privacy.android.navigation.contract.transparent.transparentMetadata
import mega.privacy.android.navigation.destination.CallStartSettings
import mega.privacy.android.navigation.destination.CreateMeetingNavKey
import mega.privacy.android.navigation.destination.CreateScheduledMeetingNavKey
import mega.privacy.android.navigation.destination.JoinMeetingAsGuestNavKey
import mega.privacy.android.navigation.destination.JoinMeetingNavKey
import mega.privacy.android.navigation.destination.LegacyMeetingNavKey
import mega.privacy.android.navigation.destination.LegacyWaitingRoomNavKey
import mega.privacy.android.navigation.destination.MeetingNavKeyInfo
import mega.privacy.android.navigation.destination.WaitingRoomNavKeyInfo
import nz.mega.sdk.MegaChatApiJava.MEGACHAT_INVALID_HANDLE


fun EntryProviderScope<NavKey>.legacyMeetingScreen(
    removeDestination: () -> Unit,
    megaChatRequestHandler: Lazy<MegaChatRequestHandler>,
    chatManagement: Lazy<ChatManagement>,
    setChatVideoInDeviceUseCase: Lazy<SetChatVideoInDeviceUseCase>,
    rtcAudioManagerGateway: Lazy<RTCAudioManagerGateway>,
) {
    entry<LegacyMeetingNavKey>(
        metadata = transparentMetadata()
    ) { key ->
        val context = LocalContext.current
        val callServiceStarter = remember(context) {
            EntryPointAccessors.fromApplication(
                context,
                CallServiceStarterEntryPoint::class.java,
            ).callServiceStarter()
        }
        LaunchedEffect(Unit) {
            val intent = Intent(context, MeetingActivity::class.java).apply {
                putExtra(MeetingActivity.MEETING_CHAT_ID, key.chatId)
                when (val meetingInfo = key.meetingInfo) {
                    is MeetingNavKeyInfo.CreateMeeting -> {
                        setAction(MeetingActivity.MEETING_ACTION_CREATE)
                        putExtra(MeetingActivity.MEETING_NAME, meetingInfo.meetingName)
                        putCallStartSettings(meetingInfo.callStartSettings)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }

                    is MeetingNavKeyInfo.JoinAsGuest -> {
                        initGuestMeeting(
                            key.chatId,
                            megaChatRequestHandler.get(),
                            chatManagement.get()
                        )

                        setAction(MeetingActivity.MEETING_ACTION_GUEST)
                        putExtra(MeetingActivity.MEETING_IS_GUEST, true)
                        putExtra(MeetingActivity.MEETING_NAME, meetingInfo.meetingName)
                        putExtra(MeetingActivity.MEETING_LINK, meetingInfo.link)
                        putExtra(
                            MeetingActivity.MEETING_GUEST_FIRST_NAME,
                            meetingInfo.guestFirstName
                        )
                        putExtra(
                            MeetingActivity.MEETING_GUEST_LAST_NAME,
                            meetingInfo.guestLastName
                        )
                        putCallStartSettings(meetingInfo.callStartSettings)
                        setData(meetingInfo.link.toUri())
                        setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }

                    is MeetingNavKeyInfo.RejoinInProgressCall -> {
                        chatManagement.get().setOpeningMeetingLink(key.chatId, true)

                        setAction(MeetingActivity.MEETING_ACTION_JOIN)
                        putExtra(
                            MeetingActivity.MEETING_PUBLIC_CHAT_HANDLE,
                            meetingInfo.publicChatHandle
                        )
                        putExtra(MeetingActivity.MEETING_NAME, meetingInfo.meetingName)
                        putExtra(MeetingActivity.MEETING_LINK, meetingInfo.link)
                        putCallStartSettings(meetingInfo.callStartSettings)
                        setData(meetingInfo.link.toUri())
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }

                    is MeetingNavKeyInfo.JoinInProgressCall -> {
                        chatManagement.get().setOpeningMeetingLink(key.chatId, true)

                        setAction(MeetingActivity.MEETING_ACTION_JOIN)
                        putExtra(MeetingActivity.MEETING_NAME, meetingInfo.meetingName)
                        putExtra(MeetingActivity.MEETING_LINK, meetingInfo.link)
                        putCallStartSettings(meetingInfo.callStartSettings)
                        setData(meetingInfo.link.toUri())
                        setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }

                    is MeetingNavKeyInfo.ReturnToInProgressCall -> {
                        setAction(MeetingActivity.MEETING_ACTION_IN)
                        putExtra(MeetingActivity.MEETING_IS_GUEST, meetingInfo.isGuest)
                        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }

                    is MeetingNavKeyInfo.OpenCall -> {
                        val chatMgmt = chatManagement.get()
                        if (meetingInfo.answer) {
                            setChatVideoInDeviceUseCase.get().invoke()
                            rtcAudioManagerGateway.get().stopIncomingCallAlert(key.chatId)
                            CallUtil.clearIncomingCallNotification(meetingInfo.callId)
                        }
                        chatMgmt.setSpeakerStatus(key.chatId, meetingInfo.hasLocalVideo)
                        chatMgmt.setRequestSentCall(
                            meetingInfo.callId,
                            meetingInfo.isOutgoing
                        )
                        callServiceStarter(key.chatId)

                        setAction(MeetingActivity.MEETING_ACTION_IN)
                        putExtra(MeetingActivity.MEETING_IS_GUEST, meetingInfo.isGuest)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }

                    is MeetingNavKeyInfo.StartOutgoingCall -> {
                        val chatMgmt = chatManagement.get()
                        chatMgmt.setSpeakerStatus(key.chatId, meetingInfo.isVideoEnable)
                        meetingInfo.callId?.let { chatMgmt.setRequestSentCall(it, true) }
                        callServiceStarter(key.chatId)

                        setAction(MeetingActivity.MEETING_ACTION_IN)
                        putExtra(MeetingActivity.MEETING_AUDIO_ENABLE, meetingInfo.isAudioEnable)
                        putExtra(MeetingActivity.MEETING_VIDEO_ENABLE, meetingInfo.isVideoEnable)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }

                    MeetingNavKeyInfo.RingingCallWithMicrophoneOff -> {
                        setAction(MeetingActivity.MEETING_ACTION_RINGING)
                        putExtra(MeetingActivity.MEETING_AUDIO_ENABLE, false)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
            }
            context.startActivity(intent)

            // Immediately pop this destination from the back stack
            removeDestination()
        }
    }
}

fun EntryProviderScope<NavKey>.legacyWaitingRoomScreen(
    removeDestination: () -> Unit,
    chatRequestHandler: Lazy<MegaChatRequestHandler>,
    chatManagement: Lazy<ChatManagement>,
) {
    entry<LegacyWaitingRoomNavKey>(
        metadata = transparentMetadata()
    ) { key ->
        val context = LocalContext.current
        LaunchedEffect(Unit) {
            val intent = Intent(context, WaitingRoomActivity::class.java).apply {
                putExtra(WaitingRoomActivity.EXTRA_CHAT_ID, key.chatId)
                when (val waitingRoomInfo = key.waitingRoomInfo) {
                    is WaitingRoomNavKeyInfo.JoinWaitingRoom -> {
                        chatManagement.get().setOpeningMeetingLink(key.chatId, true)
                        putExtra(WaitingRoomActivity.EXTRA_CHAT_LINK, waitingRoomInfo.link)
                        setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }

                    is WaitingRoomNavKeyInfo.JoinAsGuest -> {
                        initGuestMeeting(
                            key.chatId,
                            chatRequestHandler.get(),
                            chatManagement.get()
                        )
                        putExtra(WaitingRoomActivity.EXTRA_CHAT_LINK, waitingRoomInfo.link)
                        setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }

                    WaitingRoomNavKeyInfo.OpenFromChat -> Unit
                }
            }
            context.startActivity(intent)

            // Immediately pop this destination from the back stack
            removeDestination()
        }
    }
}

fun EntryProviderScope<NavKey>.createScheduledMeetingScreen(
    removeDestination: () -> Unit,
    navigateToMeetingsTab: () -> Unit,
) {
    entry<CreateScheduledMeetingNavKey>(
        metadata = transparentMetadata()
    ) {
        val context = LocalContext.current
        val launcher = rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                navigateToMeetingsTab()
            } else {
                removeDestination()
            }
        }
        LaunchedEffect(Unit) {
            launcher.launch(Intent(context, CreateScheduledMeetingActivity::class.java))
        }
    }
}

/**
 * Registers the [CreateMeetingNavKey] destination. Behind [ApiFeatures.MeetingComposeFeature]
 * either renders the Compose [CreateMeetingEntry] screen (flag on) or launches the legacy
 * [MeetingActivity] create meeting screen and pops the entry (flag off).
 *
 * When the user starts the meeting on the Compose screen, the entry is replaced by a
 * [LegacyMeetingNavKey] with [MeetingNavKeyInfo.CreateMeeting], which opens the in-call screen of
 * [MeetingActivity]. The in-call screen creates the meeting and starts the call.
 *
 * @param navigationHandler Navigation handler of the host.
 */
fun EntryProviderScope<NavKey>.createMeetingScreen(
    navigationHandler: NavigationHandler,
) {
    entry<CreateMeetingNavKey> {
        FeatureFlagGate(
            feature = ApiFeatures.MeetingComposeFeature,
            disabled = {
                LegacyCreateMeetingEntry(removeDestination = navigationHandler::back)
            },
            enabled = {
                CreateMeetingEntry(
                    onBack = navigationHandler::back,
                    onStartMeeting = { meetingName, callStartSettings ->
                        navigationHandler.navigate(
                            destination = LegacyMeetingNavKey(
                                chatId = MEGACHAT_INVALID_HANDLE,
                                meetingInfo = MeetingNavKeyInfo.CreateMeeting(
                                    meetingName = meetingName,
                                    callStartSettings = callStartSettings,
                                ),
                            ),
                            navOptions = navOptions {
                                popUpTo<CreateMeetingNavKey> { inclusive = true }
                            },
                        )
                    },
                )
            },
        )
    }
}

/**
 * Launches the legacy [MeetingActivity] create meeting screen and pops the entry.
 */
@Composable
private fun LegacyCreateMeetingEntry(removeDestination: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        context.startActivity(
            Intent(context, MeetingActivity::class.java).apply {
                action = MeetingActivity.MEETING_ACTION_CREATE
            }
        )
        removeDestination()
    }
}

/**
 * Registers the [JoinMeetingNavKey] destination. Behind [ApiFeatures.MeetingComposeFeature]
 * either renders the Compose [JoinMeetingEntry] screen (flag on) or opens the legacy
 * [MeetingActivity] join meeting screen and pops the entry (flag off).
 *
 * When the user has joined on the Compose screen, the entry is replaced by a [LegacyMeetingNavKey]
 * with the call settings, which opens the in-call screen of [MeetingActivity]. The in-call screen
 * answers the call. When the meeting has ended, the entry is replaced by the meeting has ended
 * dialog.
 *
 * @param navigationHandler Navigation handler of the host.
 * @param chatManagement [ChatManagement] for the legacy screen.
 */
fun EntryProviderScope<NavKey>.joinMeetingScreen(
    navigationHandler: NavigationHandler,
    chatManagement: Lazy<ChatManagement>,
) {
    entry<JoinMeetingNavKey> { key ->
        FeatureFlagGate(
            feature = ApiFeatures.MeetingComposeFeature,
            disabled = {
                LegacyJoinMeetingEntry(
                    key = key,
                    chatManagement = chatManagement,
                    removeDestination = navigationHandler::back,
                )
            },
            enabled = {
                val popJoinMeeting = navOptions {
                    popUpTo<JoinMeetingNavKey> { inclusive = true }
                }
                JoinMeetingEntry(
                    chatId = key.chatId,
                    meetingName = key.meetingName,
                    meetingLink = key.link,
                    publicChatHandle = key.publicChatHandle,
                    onBack = navigationHandler::back,
                    onJoined = { callStartSettings ->
                        navigationHandler.navigate(
                            destination = key.toLegacyMeetingNavKey(callStartSettings),
                            navOptions = popJoinMeeting,
                        )
                    },
                    onMeetingEnded = {
                        navigationHandler.navigate(
                            destination = MeetingHasEndedDialogNavKey(chatId = key.chatId),
                            navOptions = popJoinMeeting,
                        )
                    },
                )
            },
        )
    }
}

/**
 * Launches the legacy [MeetingActivity] join meeting screen and pops the entry.
 */
@Composable
private fun LegacyJoinMeetingEntry(
    key: JoinMeetingNavKey,
    chatManagement: Lazy<ChatManagement>,
    removeDestination: () -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        chatManagement.get().setOpeningMeetingLink(key.chatId, true)
        context.startActivity(
            Intent(context, MeetingActivity::class.java).apply {
                action = MeetingActivity.MEETING_ACTION_JOIN
                putExtra(MeetingActivity.MEETING_CHAT_ID, key.chatId)
                key.publicChatHandle?.let {
                    putExtra(MeetingActivity.MEETING_PUBLIC_CHAT_HANDLE, it)
                }
                putExtra(MeetingActivity.MEETING_NAME, key.meetingName)
                putExtra(MeetingActivity.MEETING_LINK, key.link)
                data = key.link.toUri()
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        )
        removeDestination()
    }
}

private fun JoinMeetingNavKey.toLegacyMeetingNavKey(callStartSettings: CallStartSettings) =
    LegacyMeetingNavKey(
        chatId = chatId,
        meetingInfo = publicChatHandle?.let {
            MeetingNavKeyInfo.RejoinInProgressCall(
                meetingName = meetingName,
                publicChatHandle = it,
                link = link,
                callStartSettings = callStartSettings,
            )
        } ?: MeetingNavKeyInfo.JoinInProgressCall(
            meetingName = meetingName,
            link = link,
            callStartSettings = callStartSettings,
        ),
    )

private fun Intent.putCallStartSettings(settings: CallStartSettings?) {
    settings ?: return
    putExtra(MeetingActivity.MEETING_AUDIO_ENABLE, settings.isMicEnabled)
    putExtra(MeetingActivity.MEETING_VIDEO_ENABLE, settings.isCameraEnabled)
    putExtra(MeetingActivity.MEETING_SPEAKER_ENABLE, settings.isSpeakerEnabled)
}

private fun initGuestMeeting(
    chatId: Long,
    megaChatRequestHandler: MegaChatRequestHandler,
    chatManagement: ChatManagement,
) {
    chatManagement.setOpeningMeetingLink(chatId, true)
    megaChatRequestHandler.setIsLoginRunning(true)
}

/**
 * Registers the [JoinMeetingAsGuestNavKey] destination. Behind
 * [ApiFeatures.MeetingComposeFeature] either renders the Compose [JoinMeetingAsGuestEntry] screen
 * (flag on) or launches the legacy [MeetingActivity] join as guest screen and pops the entry
 * (flag off).
 *
 * When the guest joins on the Compose screen, the entry is replaced by a [LegacyMeetingNavKey]
 * with [MeetingNavKeyInfo.JoinAsGuest], which opens the in-call screen of [MeetingActivity]. The
 * in-call screen creates the guest account and joins the call. When the meeting has ended, the
 * entry is replaced by the [MeetingHasEndedDialogNavKey] dialog.
 *
 * Guests have no session, so the flag comes from the miscellaneous flags that the app fetches at
 * start when no user is logged in. If the server does not send the flag, the default value
 * applies and the legacy screen opens.
 *
 * @param navigationHandler Navigation handler of the host.
 * @param megaChatRequestHandler [MegaChatRequestHandler] for the legacy screen.
 * @param chatManagement [ChatManagement] for the legacy screen.
 */
fun EntryProviderScope<NavKey>.joinMeetingAsGuestScreen(
    navigationHandler: NavigationHandler,
    megaChatRequestHandler: Lazy<MegaChatRequestHandler>,
    chatManagement: Lazy<ChatManagement>,
) {
    entry<JoinMeetingAsGuestNavKey> { key ->
        FeatureFlagGate(
            feature = ApiFeatures.MeetingComposeFeature,
            disabled = {
                LegacyJoinMeetingAsGuestEntry(
                    key = key,
                    megaChatRequestHandler = megaChatRequestHandler,
                    chatManagement = chatManagement,
                    removeDestination = navigationHandler::back,
                )
            },
            enabled = {
                val replaceEntry = navOptions {
                    popUpTo<JoinMeetingAsGuestNavKey> { inclusive = true }
                }
                JoinMeetingAsGuestEntry(
                    meetingName = key.meetingName,
                    meetingLink = key.link,
                    onClose = navigationHandler::back,
                    onMeetingEnded = {
                        navigationHandler.navigate(
                            destination = MeetingHasEndedDialogNavKey(chatId = null),
                            navOptions = replaceEntry,
                        )
                    },
                    onJoinMeeting = { firstName, lastName, callStartSettings ->
                        navigationHandler.navigate(
                            destination = LegacyMeetingNavKey(
                                chatId = key.chatId,
                                meetingInfo = MeetingNavKeyInfo.JoinAsGuest(
                                    meetingName = key.meetingName,
                                    link = key.link,
                                    guestFirstName = firstName,
                                    guestLastName = lastName,
                                    callStartSettings = callStartSettings,
                                ),
                            ),
                            navOptions = replaceEntry,
                        )
                    },
                )
            },
        )
    }
}

/**
 * Launches the legacy [MeetingActivity] join as guest screen and pops the entry.
 */
@Composable
private fun LegacyJoinMeetingAsGuestEntry(
    key: JoinMeetingAsGuestNavKey,
    megaChatRequestHandler: Lazy<MegaChatRequestHandler>,
    chatManagement: Lazy<ChatManagement>,
    removeDestination: () -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        initGuestMeeting(key.chatId, megaChatRequestHandler.get(), chatManagement.get())
        context.startActivity(
            Intent(context, MeetingActivity::class.java).apply {
                action = MeetingActivity.MEETING_ACTION_GUEST
                putExtra(MeetingActivity.MEETING_CHAT_ID, key.chatId)
                putExtra(MeetingActivity.MEETING_IS_GUEST, true)
                putExtra(MeetingActivity.MEETING_NAME, key.meetingName)
                putExtra(MeetingActivity.MEETING_LINK, key.link)
                data = key.link.toUri()
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        )
        removeDestination()
    }
}
