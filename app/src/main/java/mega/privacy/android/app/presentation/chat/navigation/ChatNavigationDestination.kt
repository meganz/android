package mega.privacy.android.app.presentation.chat.navigation

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.app.R
import mega.privacy.android.app.presentation.meeting.chat.ChatActivity
import mega.privacy.android.app.presentation.meeting.chat.model.EXTRA_ACTION
import mega.privacy.android.app.presentation.meeting.chat.model.EXTRA_LINK
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.feature.chat.navigation.ChatRoomEntry
import mega.privacy.android.feature.chat.location.view.ChatLocationPickerTexts
import mega.privacy.android.feature.chat.navigation.chatRoomAttachDestinations
import mega.privacy.android.feature.chat.navigation.chatRoomDialogDestinations
import mega.privacy.android.feature.chat.navigation.chatRoomMessageSheetDestinations
import mega.privacy.android.feature.chat.room.view.ChatMessageActionTexts
import mega.privacy.android.feature.chat.room.view.ChatRoomAppBarTexts
import mega.privacy.android.feature.chat.room.view.ChatRoomAttachTexts
import mega.privacy.android.feature.chat.room.view.ChatRoomBottomBarTexts
import mega.privacy.android.feature.chat.room.view.ChatRoomCallTexts
import mega.privacy.android.feature.chat.room.view.ChatRoomDialogTexts
import mega.privacy.android.feature.chat.room.view.ChatRoomMessageSheetTexts
import mega.privacy.android.feature.chat.room.view.ChatRoomMessageTexts
import mega.privacy.android.feature.chat.room.view.list.ChatMessageListTexts
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagGate
import mega.privacy.android.navigation.destination.ChatNavKey
import mega.privacy.android.navigation.destination.ShowChatMessagesNavKey
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Destination for [ChatNavKey]. Behind [ApiFeatures.SingleActivityChatRoom] either renders the
 * Compose [ChatRoomEntry] inline (flag on) or launches the legacy [ChatActivity] and pops the
 * entry (flag off).
 *
 * The entry is not transparent for the same reason as the chat list destination: with the flag on
 * it is a screen of its own, and the flag is only known once the entry is composed, after its
 * metadata has been fixed.
 *
 * @param navigationHandler
 * @param transferHandler Starts the transfers of the chat room.
 */
fun EntryProviderScope<NavKey>.chatLegacyDestination(
    navigationHandler: NavigationHandler,
    transferHandler: TransferHandler,
) {
    entry<ChatNavKey> { key ->
        FeatureFlagGate(
            feature = ApiFeatures.SingleActivityChatRoom,
            disabled = {
                LegacyChatEntry(
                    createIntent = { context -> createChatIntent(context, key) },
                    removeDestination = navigationHandler::back,
                )
            },
            enabled = {
                ChatRoomEntry(
                    navigationHandler = navigationHandler,
                    transferHandler = transferHandler,
                    chatId = key.chatId,
                    action = key.action,
                    link = key.link,
                    openFromList = false,
                    appBarTexts = rememberChatRoomAppBarTexts(),
                    bottomBarTexts = rememberChatRoomBottomBarTexts(),
                    callTexts = rememberChatRoomCallTexts(),
                    messageTexts = rememberChatRoomMessageTexts(),
                    messageListTexts = rememberChatMessageListTexts(),
                    attachTexts = rememberChatRoomAttachTexts(),
                    messageActionTexts = rememberChatMessageActionTexts(),
                    messageSheetTexts = rememberChatRoomMessageSheetTexts(),
                    onBack = navigationHandler::back,
                )
            },
        )
    }
}

/**
 * Destination for [ShowChatMessagesNavKey]. Behind [ApiFeatures.SingleActivityChatRoom] either
 * renders the Compose [ChatRoomEntry] inline (flag on) or opens [ChatActivity] for the given chat
 * with the "show messages" action hardcoded and pops the entry (flag off).
 *
 * The entry is not transparent for the same reason as [chatLegacyDestination].
 *
 * @param navigationHandler
 * @param transferHandler Starts the transfers of the chat room.
 */
fun EntryProviderScope<NavKey>.showChatMessagesDestination(
    navigationHandler: NavigationHandler,
    transferHandler: TransferHandler,
) {
    entry<ShowChatMessagesNavKey> { key ->
        FeatureFlagGate(
            feature = ApiFeatures.SingleActivityChatRoom,
            disabled = {
                LegacyChatEntry(
                    createIntent = { context ->
                        createShowMessagesIntent(context, key.chatId, key.openFromList)
                    },
                    removeDestination = { navigationHandler.remove(key) },
                )
            },
            enabled = {
                ChatRoomEntry(
                    navigationHandler = navigationHandler,
                    transferHandler = transferHandler,
                    chatId = key.chatId,
                    action = Constants.ACTION_CHAT_SHOW_MESSAGES,
                    link = null,
                    openFromList = key.openFromList,
                    appBarTexts = rememberChatRoomAppBarTexts(),
                    bottomBarTexts = rememberChatRoomBottomBarTexts(),
                    callTexts = rememberChatRoomCallTexts(),
                    messageTexts = rememberChatRoomMessageTexts(),
                    messageListTexts = rememberChatMessageListTexts(),
                    attachTexts = rememberChatRoomAttachTexts(),
                    messageActionTexts = rememberChatMessageActionTexts(),
                    messageSheetTexts = rememberChatRoomMessageSheetTexts(),
                    onBack = navigationHandler::back,
                )
            },
        )
    }
}

/**
 * Destinations for the dialogs, the attach sheets and the message sheets of the chat room that
 * [ChatRoomEntry] opens. The texts that only exist in the app module are supplied here.
 *
 * @param navigationHandler
 */
fun EntryProviderScope<NavKey>.chatRoomDialogsDestination(navigationHandler: NavigationHandler) {
    chatRoomDialogDestinations(
        navigationHandler = navigationHandler,
        texts = { rememberChatRoomDialogTexts() },
    )
    chatRoomAttachDestinations(
        navigationHandler = navigationHandler,
        texts = { rememberChatRoomAttachTexts() },
    )
    chatRoomMessageSheetDestinations(
        navigationHandler = navigationHandler,
        texts = { rememberChatRoomMessageSheetTexts() },
        actionTexts = { rememberChatMessageActionTexts() },
    )
}

/**
 * The chat room app bar texts that only exist in the app module.
 */
@Composable
private fun rememberChatRoomAppBarTexts(): ChatRoomAppBarTexts {
    val resources = LocalResources.current
    return remember(resources) {
        ChatRoomAppBarTexts(
            callAction = resources.getString(R.string.call_button),
            addParticipantsAction = resources.getString(R.string.add_participants_menu_item),
            endCallForAllAction = resources.getString(
                R.string.meetings_chat_screen_menu_option_end_call_for_all
            ),
            archivedSubtitle = resources.getString(R.string.archived_chat),
            readOnlySubtitle = resources.getString(
                R.string.observer_permission_label_participants_panel
            ),
            inactiveSubtitle = resources.getString(R.string.inactive_chat),
            me = resources.getString(R.string.bucket_word_me),
            customSubtitle = { names, moreCount ->
                resources.getString(R.string.custom_subtitle_of_group_chat, names, moreCount)
            },
        )
    }
}

/**
 * The chat room bottom bar texts that only exist in the app module.
 */
@Composable
private fun rememberChatRoomBottomBarTexts(): ChatRoomBottomBarTexts {
    val resources = LocalResources.current
    return remember(resources) {
        ChatRoomBottomBarTexts(
            joinAction = resources.getString(R.string.action_join),
            placeholder = { title ->
                resources.getString(R.string.type_message_hint_with_customized_title, title)
            },
            usersTyping = { names, count ->
                resources.getQuantityString(R.plurals.user_typing, count, names)
            },
            moreUsersTyping = { names -> resources.getString(R.string.more_users_typing, names) },
            voiceClipPermissionDenied = resources.getString(
                R.string.chat_microphone_permissions_denied_for_voice_clip
            ),
            messageCannotBeEdited = resources.getString(R.string.error_editing_message),
        )
    }
}

/**
 * The chat room call texts that only exist in the app module.
 */
@Composable
private fun rememberChatRoomCallTexts(): ChatRoomCallTexts {
    val resources = LocalResources.current
    return remember(resources) {
        ChatRoomCallTexts(
            returnToCall = resources.getString(R.string.call_in_progress_layout),
            joinMeeting = resources.getString(R.string.join_meeting_layout_in_group_call),
            joinGroupCall = resources.getString(R.string.join_call_layout_in_group_call),
            joinCall = resources.getString(R.string.join_call_layout),
            callOnHold = resources.getString(R.string.call_on_hold),
            joinCallAction = resources.getString(R.string.title_join_call),
            answerCallAction = resources.getString(R.string.title_join_one_to_one_call),
        )
    }
}

/**
 * The chat room snackbar texts that only exist in the app module.
 */
@Composable
private fun rememberChatRoomMessageTexts(): ChatRoomMessageTexts {
    val resources = LocalResources.current
    return remember(resources) {
        ChatRoomMessageTexts(
            notificationsUnmuted = resources.getString(R.string.success_unmuting_a_chat),
            mutedFor = { period ->
                resources.getString(R.string.success_muting_a_chat_for_specific_time, period)
            },
            mutedUntil = { hour, time ->
                resources.getQuantityString(
                    R.plurals.success_muting_chat_until_specific_time,
                    hour,
                    time,
                )
            },
            mutedUntilTomorrow = { hour, time ->
                resources.getQuantityString(
                    R.plurals.success_muting_chat_until_specific_date_and_time,
                    hour,
                    resources.getString(R.string.label_tomorrow).lowercase(),
                    time,
                )
            },
            contactAdded = resources.getString(R.string.add_participant_success),
            contactAlreadyParticipates = resources.getString(
                R.string.add_participant_error_already_exists
            ),
            contactNotAdded = resources.getString(R.string.add_participant_error),
            contactsAdded = { count ->
                resources.getString(R.string.number_correctly_add_participant, count)
            },
            someContactsNotAdded = { added, notAdded ->
                resources.getString(R.string.number_no_add_participant_request, added, notAdded)
            },
        )
    }
}

/**
 * The chat room dialog texts that only exist in the app module.
 */
@Composable
private fun rememberChatRoomDialogTexts(): ChatRoomDialogTexts {
    val resources = LocalResources.current
    return remember(resources) {
        ChatRoomDialogTexts(
            endCallForAllTitle = resources.getString(
                R.string.meetings_chat_screen_dialog_title_end_call_for_all
            ),
            endCallForAllMessage = resources.getString(
                R.string.meetings_chat_screen_dialog_description_end_call_for_all
            ),
            noContactsTitle = resources.getString(R.string.chat_add_participants_no_contacts_title),
            noContactsMessage = resources.getString(
                R.string.chat_add_participants_no_contacts_message
            ),
            allContactsAddedTitle = resources.getString(
                R.string.chat_add_participants_no_contacts_left_to_add_title
            ),
            allContactsAddedMessage = resources.getString(
                R.string.chat_add_participants_no_contacts_left_to_add_message
            ),
            participatingInACall = resources.getString(R.string.ongoing_call_content),
            joinCallTitle = resources.getString(R.string.title_join_call),
            answerCallTitle = resources.getString(R.string.title_join_one_to_one_call),
            joinAnotherCallMessage = resources.getString(R.string.text_join_another_call),
            holdAndJoinAction = resources.getString(R.string.hold_and_join_call_incoming),
            holdAndAnswerAction = resources.getString(R.string.hold_and_answer_call_incoming),
            endAndJoinAction = resources.getString(R.string.end_and_join_call_incoming),
            endAndAnswerAction = resources.getString(R.string.end_and_answer_call_incoming),
            deleteMessageTitle = resources.getString(R.string.confirmation_delete_one_message),
            deleteMessagesTitle = resources.getString(
                R.string.confirmation_delete_several_messages
            ),
        )
    }
}

/**
 * The chat room message list texts that only exist in the app module.
 */
@Composable
private fun rememberChatMessageListTexts(): ChatMessageListTexts {
    val resources = LocalResources.current
    return remember(resources) {
        ChatMessageListTexts(
            voiceClipUnavailable = resources.getString(R.string.error_message_voice_clip),
        )
    }
}

/**
 * The chat room attach texts that only exist in the app module.
 */
@Composable
private fun rememberChatRoomAttachTexts(): ChatRoomAttachTexts {
    val resources = LocalResources.current
    return remember(resources) {
        ChatRoomAttachTexts(
            gallery = resources.getString(R.string.chat_attach_panel_gallery),
            file = resources.getQuantityString(R.plurals.general_num_files, 1),
            gif = resources.getString(R.string.chat_room_toolbar_gif_option),
            scan = resources.getString(R.string.chat_room_toolbar_scan_option),
            location = resources.getString(R.string.chat_room_toolbar_location_option),
            contact = resources.getString(R.string.attachment_upload_panel_contact),
            allowGalleryAccessTitle = resources.getString(
                R.string.chat_toolbar_bottom_sheet_allow_gallery_access_title
            ),
            allowGalleryAccessAction = resources.getString(
                R.string.chat_toolbar_bottom_sheet_grant_gallery_access_button
            ),
            send = resources.getString(R.string.context_send),
            fromCloudDrive = resources.getString(R.string.attachment_upload_panel_from_cloud),
            noContacts = resources.getString(R.string.no_contacts_invite),
            filesNotSent = resources.getString(R.string.files_send_to_chat_error),
            allow = resources.getString(R.string.general_allow),
            cameraTitle = { title -> resources.getString(R.string.camera_send_to, title) },
            locationPermissionDenied = resources.getString(
                R.string.chat_attach_location_deny_permission
            ),
            locationPicker = ChatLocationPickerTexts(
                title = resources.getString(R.string.title_activity_maps),
                editTitle = resources.getString(sharedR.string.chat_location_picker_edit_title),
                geolocationExplanation = resources.getString(R.string.explanation_send_location),
                sendCurrentLocation = resources.getString(R.string.current_location_label),
                sendSelectedLocation = resources.getString(R.string.title_marker_maps),
                locationDisabledTitle = resources.getString(R.string.gps_disabled),
                locationDisabledMessage = resources.getString(R.string.open_location_settings),
            ),
        )
    }
}

/**
 * The texts of the chat room message actions and select mode that only exist in the app module.
 */
@Composable
private fun rememberChatMessageActionTexts(): ChatMessageActionTexts {
    val resources = LocalResources.current
    return remember(resources) {
        ChatMessageActionTexts(
            selectMessagesTitle = resources.getString(R.string.select_message_title),
            sendMessage = resources.getString(R.string.context_send_message),
            retry = resources.getString(R.string.message_option_retry),
            resumeTransfers = resources.getString(R.string.option_resume_transfers),
        )
    }
}

/**
 * The texts of the chat room message sheets that only exist in the app module.
 */
@Composable
private fun rememberChatRoomMessageSheetTexts(): ChatRoomMessageSheetTexts {
    val resources = LocalResources.current
    return remember(resources) {
        ChatRoomMessageSheetTexts(
            notSentTitle = resources.getString(R.string.title_message_not_sent_options),
            transfersPausedTitle = resources.getString(R.string.attachment_uploading_state_paused),
            reactionUserIsMe = resources.getString(R.string.contact_is_me),
            myReactionUserName = { name ->
                resources.getString(R.string.chat_me_text_bracket, name)
            },
        )
    }
}

/**
 * Launches the legacy [ChatActivity] and pops the entry.
 */
@Composable
private fun LegacyChatEntry(
    createIntent: (Context) -> Intent,
    removeDestination: () -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        context.startActivity(createIntent(context))
        removeDestination()
    }
}

@Suppress("DEPRECATION") // The activity is launched via the legacy intent action.
private fun createShowMessagesIntent(context: Context, chatId: Long, openFromList: Boolean): Intent =
    Intent(context, ChatActivity::class.java).apply {
        action = Constants.ACTION_CHAT_SHOW_MESSAGES
        putExtra(ChatNavKey.LEGACY_CHAT_ID, chatId)
        putExtra(EXTRA_ACTION, Constants.ACTION_CHAT_SHOW_MESSAGES)
        putExtra(ChatActivity.EXTRA_OPEN_FROM_LIST, openFromList)
    }

/**
 * Creates an Intent for ChatHostActivity with all relevant extras
 *
 * @param context Context to create the Intent
 * @param key ChatNavKey containing all navigation parameters
 * @return Intent configured for ChatHostActivity
 */
private fun createChatIntent(context: Context, key: ChatNavKey): Intent {
    return Intent(context, ChatActivity::class.java).apply {
        // Set action if provided
        key.action?.let { action = it }

        // Specific chat extras
        putExtra(ChatNavKey.LEGACY_CHAT_ID, key.chatId)
        key.action?.let { putExtra(EXTRA_ACTION, it) }
        key.link?.let { putExtra(EXTRA_LINK, it) }
        key.snackbarText?.let { putExtra(Constants.SHOW_SNACKBAR, it) }
        key.messageId?.let { putExtra(Constants.ID_MSG, it) }
        key.isOverQuota?.let { putExtra(Constants.IS_OVER_QUOTA, it) }
    }

}

