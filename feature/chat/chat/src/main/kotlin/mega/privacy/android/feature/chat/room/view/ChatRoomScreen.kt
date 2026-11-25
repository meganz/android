package mega.privacy.android.feature.chat.room.view

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.palm.composestateevents.consumed
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.MegaScaffold
import mega.android.core.ui.components.contact.component.ContactStatusDot
import mega.android.core.ui.components.contact.state.ContactItemStatus
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.prompt.ErrorPrompt
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.model.menu.MenuAction
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.values.IconColor
import mega.privacy.android.domain.entity.ChatRoomPermission
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import mega.privacy.android.feature.chat.room.info.model.ChatRoomInfoUiState
import mega.privacy.android.feature.chat.room.info.model.ChatRoomMenuOption
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.contact.components.getLastSeenString
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The texts of the [ChatRoomScreen] app bar that the caller supplies.
 *
 * @property callAction Label of the option that starts an audio call.
 * @property addParticipantsAction Label of the option that invites contacts to the group.
 * @property endCallForAllAction Label of the option that ends the call for all the participants.
 * @property archivedSubtitle Subtitle of an archived chat room.
 * @property readOnlySubtitle Subtitle of a chat room where the user can only read.
 * @property inactiveSubtitle Subtitle of a chat room that the user was removed from.
 * @property me Name of the user in the subtitle of a group with a custom title.
 * @property customSubtitle Subtitle of a group with a custom title and more than three other
 * participants. It receives the first three names and the number of other participants.
 */
@Immutable
data class ChatRoomAppBarTexts(
    val callAction: String,
    val addParticipantsAction: String,
    val endCallForAllAction: String,
    val archivedSubtitle: String,
    val readOnlySubtitle: String,
    val inactiveSubtitle: String,
    val me: String,
    val customSubtitle: (names: String, moreCount: Int) -> String,
)

/**
 * The chat room screen frame: the app bar with the menu options of the chat room, and slots for
 * the message list and the bottom bar.
 *
 * While [ChatRoomInfoUiState.Data.isOfflineMode] is true, the menu options stay visible but the
 * user cannot select them, because they need the server. Back stays available. A no connection
 * prompt shows above the app bar, and the subtitle does not say that the chat is reconnecting.
 *
 * The return-to-call banner shows below the app bar, the scheduled meeting button at the top of
 * [content], and the call button of a call on hold or a call to join at the bottom of [content].
 *
 * @param uiState State of the chat room.
 * @param appBarTexts Texts of the app bar that the caller supplies.
 * @param callTexts Texts of the call buttons and the banner that the caller supplies.
 * @param onBack Leaves the chat room.
 * @param onMenuOptionClick Called when the user selects a menu option. A tap on the title also
 * calls it with [ChatRoomMenuOption.Info] when the chat room info can open.
 * @param onCallAction Called when the user selects a call button or the banner.
 * @param modifier [Modifier]
 * @param onSelectClick Starts select mode from the menu, or null when the message list has no
 * message that the user can select. Then the menu has no Select option.
 * @param selectionTopBar The app bar of select mode, or null when the chat room is not in select
 * mode. It replaces the app bar and the return-to-call banner.
 * @param bottomBar Content below the message list, for example the composer.
 * @param content The message list.
 */
@Composable
fun ChatRoomScreen(
    uiState: ChatRoomInfoUiState,
    appBarTexts: ChatRoomAppBarTexts,
    callTexts: ChatRoomCallTexts,
    onBack: () -> Unit,
    onMenuOptionClick: (ChatRoomMenuOption) -> Unit,
    onCallAction: (ChatRoomCallAction) -> Unit,
    modifier: Modifier = Modifier,
    onSelectClick: (() -> Unit)? = null,
    selectionTopBar: (@Composable () -> Unit)? = null,
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit = {},
) {
    MegaScaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            val isOfflineMode = (uiState as? ChatRoomInfoUiState.Data)?.isOfflineMode == true
            Column(
                modifier = if (isOfflineMode) Modifier.statusBarsPadding() else Modifier,
            ) {
                AnimatedVisibility(visible = isOfflineMode) {
                    ErrorPrompt(
                        message = stringResource(sharedR.string.sync_no_network_state),
                        modifier = Modifier.testTag(CHAT_ROOM_NO_CONNECTION_PROMPT_TAG),
                    )
                }
                when {
                    selectionTopBar != null -> selectionTopBar()
                    uiState is ChatRoomInfoUiState.Data -> {
                        ChatRoomAppBar(
                            uiState = uiState,
                            texts = appBarTexts,
                            onBack = onBack,
                            onMenuOptionClick = onMenuOptionClick,
                            onSelectClick = onSelectClick,
                        )
                        ChatRoomReturnToCallBanner(
                            uiState = uiState,
                            texts = callTexts,
                            onCallAction = onCallAction,
                        )
                    }

                    else -> MegaTopAppBar(
                        modifier = Modifier.testTag(CHAT_ROOM_APP_BAR_TAG),
                        title = "",
                        navigationType = AppBarNavigationType.Back(onBack),
                    )
                }
            }
        },
        bottomBar = bottomBar,
    ) { paddingValues ->
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        var topCallButtonHeight by remember { mutableStateOf(0.dp) }
        var bottomCallButtonHeight by remember { mutableStateOf(0.dp) }
        Box(modifier = Modifier.fillMaxSize()) {
            // The call buttons are drawn over the message list, so the list gets their heights
            // as padding. Otherwise the first and the last messages are hidden below them.
            content(
                PaddingValues(
                    start = paddingValues.calculateStartPadding(layoutDirection),
                    top = paddingValues.calculateTopPadding() + topCallButtonHeight,
                    end = paddingValues.calculateEndPadding(layoutDirection),
                    bottom = paddingValues.calculateBottomPadding() + bottomCallButtonHeight,
                )
            )
            // The boxes stay when the buttons are hidden, so that the measured height goes back
            // to 0.
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(paddingValues)
                    .onSizeChanged { topCallButtonHeight = with(density) { it.height.toDp() } },
            ) {
                if (uiState is ChatRoomInfoUiState.Data) {
                    ChatRoomTopCallButton(uiState = uiState, onCallAction = onCallAction)
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(paddingValues)
                    .onSizeChanged { bottomCallButtonHeight = with(density) { it.height.toDp() } },
            ) {
                if (uiState is ChatRoomInfoUiState.Data) {
                    ChatRoomBottomCallButton(
                        uiState = uiState,
                        texts = callTexts,
                        onCallAction = onCallAction,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatRoomAppBar(
    uiState: ChatRoomInfoUiState.Data,
    texts: ChatRoomAppBarTexts,
    onBack: () -> Unit,
    onMenuOptionClick: (ChatRoomMenuOption) -> Unit,
    onSelectClick: (() -> Unit)?,
) {
    val chatRoom = uiState.chatRoom
    val actions = uiState.menuOptions.map { it.toMenuAction(texts) } +
            listOfNotNull(SelectMenuAction.takeIf { onSelectClick != null })
    val canOpenInfo = uiState.canOpenInfo()
    // A tap gesture instead of clickable, because clickable on the app bar merges the semantics
    // of the back button and the actions into one node. The Info option stays available in the
    // menu for accessibility services.
    val titleModifier = if (canOpenInfo) {
        Modifier.pointerInput(onMenuOptionClick) {
            detectTapGestures { onMenuOptionClick(ChatRoomMenuOption.Info) }
        }
    } else {
        Modifier
    }
    val subtitle = if (chatRoom.isNoteToSelf) null else chatRoomSubtitle(uiState, texts)
    val hasTitleIcons = !chatRoom.isNoteToSelf
            && (uiState.userChatStatus.toContactItemStatus() != ContactItemStatus.Unknown
            || !chatRoom.isPublic
            || uiState.isNotificationMuted)

    MegaTopAppBar(
        modifier = titleModifier.testTag(CHAT_ROOM_APP_BAR_TAG),
        title = if (chatRoom.isNoteToSelf) {
            stringResource(sharedR.string.chat_note_to_self_chat_title)
        } else {
            chatRoom.title
        },
        subtitle = subtitle?.takeIf { it.isNotEmpty() || hasTitleIcons },
        navigationType = AppBarNavigationType.Back(onBack),
        actions = actions,
        onActionPressed = { action ->
            when (action) {
                is ChatRoomMenuOptionHolder -> onMenuOptionClick(action.option)
                SelectMenuAction -> onSelectClick?.invoke()
            }
        },
        actionsEnabled = !uiState.isOfflineMode,
        maxActionsToShow = MAX_ACTIONS_TO_SHOW,
        subtitleTrailingContent = if (hasTitleIcons) {
            { ChatRoomTitleIcons(uiState) }
        } else {
            null
        },
    )
}

@Composable
private fun RowScope.ChatRoomTitleIcons(uiState: ChatRoomInfoUiState.Data) {
    val status = uiState.userChatStatus.toContactItemStatus()
    if (status != ContactItemStatus.Unknown) {
        Box(
            modifier = Modifier
                .padding(start = 4.dp)
                .testTag(CHAT_ROOM_STATUS_ICON_TAG),
        ) {
            ContactStatusDot(status = status)
        }
    }
    if (!uiState.chatRoom.isPublic) {
        TitleIcon(
            icon = IconPack.Medium.Thin.Outline.Key02,
            testTag = CHAT_ROOM_PRIVATE_ICON_TAG,
        )
    }
    if (uiState.isNotificationMuted) {
        TitleIcon(
            icon = IconPack.Medium.Thin.Outline.BellOff,
            testTag = CHAT_ROOM_MUTED_ICON_TAG,
        )
    }
}

@Composable
private fun TitleIcon(icon: ImageVector, testTag: String) {
    MegaIcon(
        painter = rememberVectorPainter(icon),
        tint = IconColor.Secondary,
        contentDescription = null,
        modifier = Modifier
            .padding(start = 4.dp)
            .size(16.dp)
            .testTag(testTag),
    )
}

/**
 * The user can open the chat room info only for a chat room that the user participates in and
 * that is connected, because the info screens need the server.
 */
private fun ChatRoomInfoUiState.Data.canOpenInfo(): Boolean =
    !isJoining && !isLeaving && !chatRoom.isPreview && isConnected
            && (chatRoom.isGroup || chatRoom.ownPrivilege != ChatRoomPermission.ReadOnly)

@Composable
private fun chatRoomSubtitle(
    uiState: ChatRoomInfoUiState.Data,
    texts: ChatRoomAppBarTexts,
): String = with(uiState) {
    val isPreview = chatRoom.isPreview
    when {
        !isConnected && !isOfflineMode -> stringResource(sharedR.string.invalid_connection_state)
        chatRoom.isArchived -> texts.archivedSubtitle
        chatRoom.ownPrivilege == ChatRoomPermission.ReadOnly && !isPreview -> texts.readOnlySubtitle
        chatRoom.ownPrivilege == ChatRoomPermission.Removed && !isPreview -> texts.inactiveSubtitle
        userLastGreen != null -> getLastSeenString(userLastGreen).orEmpty()
        !chatRoom.isGroup && userChatStatus.statusText() != null ->
            stringResource(requireNotNull(userChatStatus.statusText()))

        customSubtitleList != null -> customSubtitle(customSubtitleList, isPreview, texts)
        participantsCount != null -> {
            val count = if (isPreview) participantsCount.toInt() - 1 else participantsCount.toInt()
            pluralStringResource(sharedR.plurals.general_number_participants, count, count)
        }

        else -> ""
    }
}

/**
 * Builds the subtitle of a group with a custom title. The list has the names of up to three
 * other participants, and a fourth item with the number of more participants. The user is not
 * a participant of a previewed chat room, so the subtitle does not name the user then.
 */
@Composable
private fun customSubtitle(
    names: List<String>,
    isPreview: Boolean,
    texts: ChatRoomAppBarTexts,
): String {
    if (names.size > MAX_CUSTOM_SUBTITLE_NAMES) {
        return texts.customSubtitle(
            names.take(MAX_CUSTOM_SUBTITLE_NAMES).joinToString(", "),
            names[MAX_CUSTOM_SUBTITLE_NAMES].toIntOrNull() ?: 0,
        )
    }
    if (names.isEmpty() && isPreview) {
        return pluralStringResource(sharedR.plurals.general_number_participants, 0, 0)
    }
    return (if (isPreview) names else names + texts.me).joinToString(", ")
}

private fun UserChatStatus?.statusText(): Int? = when (this) {
    UserChatStatus.Online -> sharedR.string.online_status
    UserChatStatus.Away -> sharedR.string.away_status
    UserChatStatus.Busy -> sharedR.string.busy_status
    UserChatStatus.Offline -> sharedR.string.offline_status
    UserChatStatus.Invalid, null -> null
}

private fun UserChatStatus?.toContactItemStatus(): ContactItemStatus = when (this) {
    UserChatStatus.Online -> ContactItemStatus.Online
    UserChatStatus.Away -> ContactItemStatus.Away
    UserChatStatus.Busy -> ContactItemStatus.Busy
    UserChatStatus.Offline -> ContactItemStatus.Offline
    UserChatStatus.Invalid, null -> ContactItemStatus.Unknown
}

private fun ChatRoomMenuOption.toMenuAction(texts: ChatRoomAppBarTexts): MenuAction = when (this) {
    is ChatRoomMenuOption.AudioCall -> ChatRoomMenuOptionIconAction(
        option = this,
        label = texts.callAction,
        icon = IconPack.Medium.Thin.Outline.Phone01,
        testTag = CHAT_ROOM_AUDIO_CALL_ACTION_TAG,
        enabled = enabled,
    )

    is ChatRoomMenuOption.VideoCall -> ChatRoomMenuOptionIconAction(
        option = this,
        labelId = sharedR.string.start_video_call_button_text,
        icon = IconPack.Medium.Thin.Outline.Video,
        testTag = CHAT_ROOM_VIDEO_CALL_ACTION_TAG,
        enabled = enabled,
    )

    ChatRoomMenuOption.AddParticipants -> ChatRoomMenuOptionAction(
        option = this,
        label = texts.addParticipantsAction,
        testTag = CHAT_ROOM_ADD_PARTICIPANTS_ACTION_TAG,
        orderInCategory = 110,
    )

    ChatRoomMenuOption.Info -> ChatRoomMenuOptionAction(
        option = this,
        labelId = sharedR.string.general_info,
        testTag = CHAT_ROOM_INFO_ACTION_TAG,
        orderInCategory = 125,
    )

    ChatRoomMenuOption.ClearHistory -> ChatRoomMenuOptionAction(
        option = this,
        labelId = sharedR.string.general_clear,
        testTag = CHAT_ROOM_CLEAR_HISTORY_ACTION_TAG,
        orderInCategory = 130,
    )

    ChatRoomMenuOption.Archive -> ChatRoomMenuOptionAction(
        option = this,
        labelId = sharedR.string.general_archive,
        testTag = CHAT_ROOM_ARCHIVE_ACTION_TAG,
        orderInCategory = 135,
    )

    ChatRoomMenuOption.Unarchive -> ChatRoomMenuOptionAction(
        option = this,
        labelId = sharedR.string.general_unarchive,
        testTag = CHAT_ROOM_UNARCHIVE_ACTION_TAG,
        orderInCategory = 135,
    )

    ChatRoomMenuOption.EndCallForAll -> ChatRoomMenuOptionAction(
        option = this,
        label = texts.endCallForAllAction,
        testTag = CHAT_ROOM_END_CALL_FOR_ALL_ACTION_TAG,
        orderInCategory = 145,
    )

    ChatRoomMenuOption.Mute -> ChatRoomMenuOptionAction(
        option = this,
        labelId = sharedR.string.general_mute,
        testTag = CHAT_ROOM_MUTE_ACTION_TAG,
        orderInCategory = 150,
    )

    ChatRoomMenuOption.Unmute -> ChatRoomMenuOptionAction(
        option = this,
        labelId = sharedR.string.general_unmute,
        testTag = CHAT_ROOM_UNMUTE_ACTION_TAG,
        orderInCategory = 155,
    )
}

/**
 * The menu option that starts select mode. It is not a [ChatRoomMenuOption], because it depends
 * on the messages of the list and not on the chat room.
 */
private data object SelectMenuAction : MenuAction {
    override val testTag: String = CHAT_ROOM_SELECT_ACTION_TAG
    override val orderInCategory: Int = 110

    @Composable
    override fun getDescription(): String = stringResource(sharedR.string.general_select)
}

private interface ChatRoomMenuOptionHolder {
    val option: ChatRoomMenuOption
}

/**
 * A menu option that the app bar shows as an icon. The label is a caller text when [labelId]
 * is null.
 */
private data class ChatRoomMenuOptionIconAction(
    override val option: ChatRoomMenuOption,
    val icon: ImageVector,
    override val testTag: String,
    override val enabled: Boolean,
    val label: String? = null,
    val labelId: Int? = null,
) : MenuActionWithIcon, ChatRoomMenuOptionHolder {

    @Composable
    override fun getDescription(): String = label ?: stringResource(requireNotNull(labelId))

    @Composable
    override fun getIconPainter() = rememberVectorPainter(icon)
}

/**
 * A menu option that the app bar shows in the overflow menu. The label is a caller text when
 * [labelId] is null.
 */
private data class ChatRoomMenuOptionAction(
    override val option: ChatRoomMenuOption,
    override val testTag: String,
    override val orderInCategory: Int,
    val label: String? = null,
    val labelId: Int? = null,
) : MenuAction, ChatRoomMenuOptionHolder {

    @Composable
    override fun getDescription(): String = label ?: stringResource(requireNotNull(labelId))
}

@CombinedThemePreviews
@Composable
private fun ChatRoomScreenPreview() {
    AndroidThemeForPreviews {
        ChatRoomScreen(
            uiState = previewChatRoomInfoUiState(),
            appBarTexts = previewChatRoomAppBarTexts(),
            callTexts = previewChatRoomCallTexts(),
            onBack = {},
            onMenuOptionClick = {},
            onCallAction = {},
        )
    }
}

internal fun previewChatRoomAppBarTexts() = ChatRoomAppBarTexts(
    callAction = "Call",
    addParticipantsAction = "Add participants",
    endCallForAllAction = "End call for all",
    archivedSubtitle = "Archived",
    readOnlySubtitle = "Read-only",
    inactiveSubtitle = "Inactive chat",
    me = "Me",
    customSubtitle = { names, moreCount -> "$names and $moreCount more" },
)

internal fun previewChatRoomInfoUiState(
    isGroup: Boolean = false,
    isOfflineMode: Boolean = false,
    isNotificationMuted: Boolean = true,
    userChatStatus: UserChatStatus? = UserChatStatus.Online,
) = ChatRoomInfoUiState.Data(
    chatRoom = ChatRoom(
        chatId = 1L,
        ownPrivilege = ChatRoomPermission.Moderator,
        numPreviewers = 0L,
        peerPrivilegesByHandles = emptyMap(),
        peerCount = if (isGroup) 4L else 1L,
        peerHandlesList = emptyList(),
        peerPrivilegesList = emptyList(),
        isGroup = isGroup,
        isPublic = false,
        isPreview = false,
        authorizationToken = null,
        title = if (isGroup) "Project team" else "Alice Smith",
        hasCustomTitle = isGroup,
        unreadCount = 0,
        userTyping = 0L,
        userHandle = 2L,
        isActive = true,
        isArchived = false,
        retentionTime = 0L,
        creationTime = 0L,
        isMeeting = false,
        isWaitingRoom = false,
        isOpenInvite = false,
        isSpeakRequest = false,
        isNoteToSelf = false,
    ),
    isJoining = false,
    isLeaving = false,
    isAnonymousMode = false,
    isConnected = !isOfflineMode,
    isOfflineMode = isOfflineMode,
    isNotificationMuted = isNotificationMuted,
    participantsCount = if (isGroup) 5L else null,
    customSubtitleList = null,
    userChatStatus = if (isGroup) null else userChatStatus,
    userLastGreen = null,
    hasAnyContact = true,
    allContactsParticipateInChat = false,
    menuOptions = if (isGroup) {
        persistentListOf(
            ChatRoomMenuOption.AudioCall(enabled = true),
            ChatRoomMenuOption.AddParticipants,
            ChatRoomMenuOption.Info,
            ChatRoomMenuOption.ClearHistory,
            ChatRoomMenuOption.Archive,
            ChatRoomMenuOption.Mute,
        )
    } else {
        persistentListOf(
            ChatRoomMenuOption.AudioCall(enabled = true),
            ChatRoomMenuOption.VideoCall(enabled = true),
            ChatRoomMenuOption.Info,
            ChatRoomMenuOption.ClearHistory,
            ChatRoomMenuOption.Archive,
            ChatRoomMenuOption.Unmute,
        )
    },
    callInThisChat = null,
    callsInOtherChats = persistentListOf(),
    isScheduledMeetingPending = false,
    scheduledMeetingId = null,
    isParticipatingWithAnotherClient = false,
    isOneToOneCallBeingEnded = false,
    messageEvent = consumed(),
    closeEvent = consumed,
    openCallEvent = consumed(),
    openWaitingRoomEvent = consumed,
    paywallEvent = consumed,
    microphonePermissionDeniedEvent = consumed,
    requestCallPermissionsEvent = consumed,
)

private const val MAX_ACTIONS_TO_SHOW = 2
private const val MAX_CUSTOM_SUBTITLE_NAMES = 3

/**
 * Test tag of the [ChatRoomScreen] app bar.
 */
const val CHAT_ROOM_APP_BAR_TAG = "chat_room_screen:app_bar"
internal const val CHAT_ROOM_NO_CONNECTION_PROMPT_TAG = "chat_room_screen:no_connection_prompt"

internal const val CHAT_ROOM_STATUS_ICON_TAG = "chat_room_screen:status_icon"
internal const val CHAT_ROOM_PRIVATE_ICON_TAG = "chat_room_screen:private_icon"
internal const val CHAT_ROOM_MUTED_ICON_TAG = "chat_room_screen:muted_icon"
internal const val CHAT_ROOM_AUDIO_CALL_ACTION_TAG = "chat_room_screen:action_audio_call"
internal const val CHAT_ROOM_VIDEO_CALL_ACTION_TAG = "chat_room_screen:action_video_call"
internal const val CHAT_ROOM_ADD_PARTICIPANTS_ACTION_TAG = "chat_room_screen:action_add_participants"
internal const val CHAT_ROOM_INFO_ACTION_TAG = "chat_room_screen:action_info"
internal const val CHAT_ROOM_CLEAR_HISTORY_ACTION_TAG = "chat_room_screen:action_clear_history"
internal const val CHAT_ROOM_ARCHIVE_ACTION_TAG = "chat_room_screen:action_archive"
internal const val CHAT_ROOM_UNARCHIVE_ACTION_TAG = "chat_room_screen:action_unarchive"
internal const val CHAT_ROOM_END_CALL_FOR_ALL_ACTION_TAG = "chat_room_screen:action_end_call_for_all"
internal const val CHAT_ROOM_MUTE_ACTION_TAG = "chat_room_screen:action_mute"
internal const val CHAT_ROOM_UNMUTE_ACTION_TAG = "chat_room_screen:action_unmute"
internal const val CHAT_ROOM_SELECT_ACTION_TAG = "chat_room_screen:action_select"
