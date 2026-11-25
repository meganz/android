package mega.privacy.android.feature.chat.navigation

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.paging.compose.collectAsLazyPagingItems
import de.palm.composestateevents.EventEffect
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.extensions.showAutoDurationSnackbar
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.domain.entity.ChatRoomPermission
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.node.FileNodeContent
import mega.privacy.android.feature.chat.files.mapper.ChatFileNavKeyMapper
import mega.privacy.android.feature.chat.files.mapper.ChatPdfViewerNavKeyMapper
import mega.privacy.android.feature.chat.files.navigation.rememberForwardDestinationsPicker
import mega.privacy.android.feature.chat.files.navigation.rememberImportFolderPicker
import mega.privacy.android.feature.chat.room.actions.ChatRoomActionsViewModel
import mega.privacy.android.feature.chat.room.actions.model.ChatRoomActionEvent
import mega.privacy.android.feature.chat.room.actions.model.ChatRoomActionsUiState
import mega.privacy.android.feature.chat.room.actions.model.MessageAction
import mega.privacy.android.feature.chat.room.actions.rememberChatMessageSelectionState
import mega.privacy.android.feature.chat.room.attachment.ChatRoomAttachmentViewModel
import mega.privacy.android.feature.chat.room.composer.ChatComposerViewModel
import mega.privacy.android.feature.chat.room.info.ChatRoomInfoViewModel
import mega.privacy.android.feature.chat.room.info.model.ChatRoomInfoUiState
import mega.privacy.android.feature.chat.room.link.ChatLinkContentViewModel
import mega.privacy.android.feature.chat.room.messages.ChatMessageListViewModel
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.participants.ChatRoomParticipantsViewModel
import mega.privacy.android.feature.chat.room.view.list.ChatMessageList
import mega.privacy.android.feature.chat.room.view.list.ChatMessageListChat
import mega.privacy.android.feature.chat.room.view.list.ChatMessageListTexts
import mega.privacy.android.feature.chat.room.view.list.ChatMessageRowActions
import mega.privacy.android.feature.chat.room.view.row.ChatMessageRowCallbacks
import mega.privacy.android.feature.chat.room.voiceclip.ChatVoiceClipViewModel
import mega.privacy.android.feature.chat.room.view.ChatRoomAppBarTexts
import mega.privacy.android.feature.chat.room.view.ChatRoomAttachTexts
import mega.privacy.android.feature.chat.room.view.ChatRoomBottomBar
import mega.privacy.android.feature.chat.room.view.ChatRoomBottomBarTexts
import mega.privacy.android.feature.chat.room.view.ChatRoomCallTexts
import mega.privacy.android.feature.chat.room.view.ChatRoomMessageTexts
import mega.privacy.android.feature.chat.room.view.ChatMessageActionTexts
import mega.privacy.android.feature.chat.room.view.ChatRoomMessageSheetTexts
import mega.privacy.android.feature.chat.room.view.ChatRoomSelectionAppBar
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.shared.nodes.namecollision.NameCollisionOutcome
import mega.privacy.android.shared.nodes.namecollision.NameCollisionResultEffect
import mega.privacy.android.shared.nodes.namecollision.rememberNameCollisionLauncher
import mega.privacy.android.navigation.destination.ContactInfoNavKey
import mega.privacy.android.navigation.destination.GiphyViewerNavKey
import mega.privacy.android.navigation.destination.LegacyTextEditorNavKey
import mega.privacy.mobile.analytics.event.ChatMessageLongPressedEvent
import mega.privacy.mobile.analytics.event.ChatConversationAddToCloudDriveActionMenuEvent
import mega.privacy.mobile.analytics.event.ChatConversationCopyActionMenuEvent
import mega.privacy.mobile.analytics.event.ChatConversationDeleteActionMenuEvent
import mega.privacy.mobile.analytics.event.ChatConversationDownloadActionMenuEvent
import mega.privacy.mobile.analytics.event.ChatConversationEditActionMenuEvent
import mega.privacy.mobile.analytics.event.ChatConversationEditActionMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationForwardActionMenuEvent
import mega.privacy.mobile.analytics.event.ChatConversationInviteActionMenuEvent
import mega.privacy.mobile.analytics.event.ChatConversationResumeTransfersMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationRetryMenuItemEvent
import mega.privacy.mobile.analytics.event.ChatConversationSelectMenuToolbarEvent
import mega.privacy.mobile.analytics.event.ChatConversationSendMessageActionMenuEvent
import mega.privacy.mobile.analytics.event.ChatConversationShareActionMenuEvent
import mega.privacy.mobile.analytics.event.ChatConversationScreenEvent
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Entry point for the single-activity chat room, hosted in MegaActivity behind the `nchat` remote
 * flag (`ApiFeatures.SingleActivityChatRoom`).
 *
 * Hosted by the app module's gated `ChatNavKey` and `ShowChatMessagesNavKey` destinations. It
 * creates the view models of the chat room, and builds the bottom bar, the select mode app bar and
 * the message list. [ChatRoomInfoHost] shows the chat room information, opens its dialogs and
 * destinations, and runs the call actions. The entry runs the message actions of
 * [ChatRoomActionsViewModel] in select mode. It opens the message sheets of
 * [chatRoomMessageSheetDestinations], and runs the actions that they return. It opens the attach
 * sheets of [chatRoomAttachDestinations] and sends what the user picks.
 *
 * @param navigationHandler Opens the destinations of the chat room.
 * @param transferHandler Starts the transfers of the chat room, for example the upload of a voice
 * clip.
 * @param chatId Id of the chat room to open.
 * @param action Legacy intent action the chat room was opened with, if any.
 * @param link Chat link the chat room was opened from, if any.
 * @param openFromList Whether the chat room was opened from the chat list.
 * @param appBarTexts Texts of the app bar that the app module supplies.
 * @param bottomBarTexts Texts of the bottom bar that the app module supplies.
 * @param callTexts Texts of the call buttons and the banner that the app module supplies.
 * @param messageTexts Texts of the snackbars that the app module supplies.
 * @param messageListTexts Texts of the message list that the app module supplies.
 * @param attachTexts Texts of the attach sheets and the attach actions that the app module
 * supplies.
 * @param messageActionTexts Texts of the message actions and of select mode that the app module
 * supplies.
 * @param messageSheetTexts Texts of the message sheets that the app module supplies.
 * @param onBack Leaves the chat room.
 */
@SuppressLint("ComposeViewModelInjection")
@Composable
fun ChatRoomEntry(
    navigationHandler: NavigationHandler,
    transferHandler: TransferHandler,
    chatId: Long,
    action: String?,
    link: String?,
    openFromList: Boolean,
    appBarTexts: ChatRoomAppBarTexts,
    bottomBarTexts: ChatRoomBottomBarTexts,
    callTexts: ChatRoomCallTexts,
    messageTexts: ChatRoomMessageTexts,
    messageListTexts: ChatMessageListTexts,
    attachTexts: ChatRoomAttachTexts,
    messageActionTexts: ChatMessageActionTexts,
    messageSheetTexts: ChatRoomMessageSheetTexts,
    onBack: () -> Unit,
) {
    val viewModel = hiltViewModel<ChatRoomInfoViewModel, ChatRoomInfoViewModel.Factory> { factory ->
        factory.create(
            ChatRoomInfoViewModel.Args(chatId = chatId, chatLink = link)
        )
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val composerViewModel =
        hiltViewModel<ChatComposerViewModel, ChatComposerViewModel.Factory> { factory ->
            factory.create(chatId)
        }
    val composerUiState by composerViewModel.uiState.collectAsStateWithLifecycle()
    val messageListViewModel =
        hiltViewModel<ChatMessageListViewModel, ChatMessageListViewModel.Factory> { factory ->
            factory.create(chatId)
        }
    val messageListUiState by messageListViewModel.uiState.collectAsStateWithLifecycle()
    val messages = messageListViewModel.messages.collectAsLazyPagingItems()
    val voiceClipViewModel =
        hiltViewModel<ChatVoiceClipViewModel, ChatVoiceClipViewModel.Factory> { factory ->
            factory.create(chatId)
        }
    val voiceClipUiState = voiceClipViewModel.uiState.collectAsStateWithLifecycle()
    val actionsViewModel =
        hiltViewModel<ChatRoomActionsViewModel, ChatRoomActionsViewModel.Factory> { factory ->
            factory.create(chatId)
        }
    val actionsUiState by actionsViewModel.uiState.collectAsStateWithLifecycle()
    val selectionState = rememberChatMessageSelectionState()
    val loadedMessageItems = messages.itemSnapshotList.items.filterIsInstance<ChatMessageItem>()
    // The dialog results arrive in an effect that outlives a composition, so it must read the
    // messages that are loaded when the result arrives.
    val currentLoadedMessageItems by rememberUpdatedState(loadedMessageItems)
    val linkContentViewModel = hiltViewModel<ChatLinkContentViewModel>()
    val linkContentUiState = linkContentViewModel.uiState.collectAsStateWithLifecycle()
    val participantsViewModel = hiltViewModel<
            ChatRoomParticipantsViewModel,
            ChatRoomParticipantsViewModel.Factory,
            > { factory -> factory.create(chatId) }
    val participantsUiState = participantsViewModel.uiState.collectAsStateWithLifecycle()
    val rowSource = remember(
        voiceClipUiState,
        linkContentViewModel,
        linkContentUiState,
        participantsViewModel,
        participantsUiState,
    ) {
        ChatRoomMessageRowSource(
            voiceClips = voiceClipUiState,
            linkContentViewModel = linkContentViewModel,
            linkContent = linkContentUiState,
            participantsViewModel = participantsViewModel,
            participants = participantsUiState,
        )
    }
    val attachmentViewModel =
        hiltViewModel<ChatRoomAttachmentViewModel, ChatRoomAttachmentViewModel.Factory> { factory ->
            factory.create(chatId)
        }
    val fileNavKeyMapper = remember { ChatFileNavKeyMapper(ChatPdfViewerNavKeyMapper()) }
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val openSheet = rememberChatRoomSheetOpener(navigate = navigationHandler::navigate)
    val snackbarHostState = LocalSnackBarHostState.current
    val coroutineScope = rememberCoroutineScope()
    val noteToSelfTitle = stringResource(sharedR.string.chat_note_to_self_chat_title)
    LaunchedEffect(navigationHandler, chatId) {
        navigationHandler.monitorResult<ChatRoomMessageSheetResult>(ChatRoomMessageSheetResult.KEY)
            .filter { it?.chatId == chatId }
            .collect {
                val result = navigationHandler
                    .takeResult<ChatRoomMessageSheetResult>(ChatRoomMessageSheetResult.KEY)
                    ?.takeIf { it.chatId == chatId }
                when (result) {
                    is ChatRoomMessageSheetResult.ReactionUserIsMe -> coroutineScope.launch {
                        snackbarHostState?.showAutoDurationSnackbar(
                            messageSheetTexts.reactionUserIsMe
                        )
                    }

                    is ChatRoomMessageSheetResult.ReactionSelected ->
                        actionsViewModel.onAddReaction(result.messageId, result.reaction)

                    is ChatRoomMessageSheetResult.ActionSelected -> if (
                        result.action == MessageAction.Select
                    ) {
                        selectionState.enableSelectMode(result.messageId)
                    } else {
                        actionsViewModel.onMessageAction(
                            action = result.action,
                            messages = currentLoadedMessageItems
                                .messagesWithIds(listOf(result.messageId)),
                        )
                    }

                    null -> Unit
                }
            }
    }

    BackHandler(enabled = selectionState.isSelectMode) { selectionState.exitSelectMode() }

    LifecycleResumeEffect(chatId) {
        viewModel.onChatShown()
        messageListViewModel.onChatShown()
        Analytics.tracker.trackEvent(ChatConversationScreenEvent)
        onPauseOrDispose {
            viewModel.onChatHidden()
            messageListViewModel.onChatHidden()
        }
    }

    val chatRoom = (uiState as? ChatRoomInfoUiState.Data)?.chatRoom
    val pickLocation = rememberChatLocationPicker(
        navigationHandler = navigationHandler,
        permissionDeniedMessage = attachTexts.locationPermissionDenied,
    )
    ChatRoomAttachEffects(
        navigationHandler = navigationHandler,
        transferHandler = transferHandler,
        chatId = chatId,
        chatTitle = if (chatRoom?.isNoteToSelf == true) {
            noteToSelfTitle
        } else {
            chatRoom?.title.orEmpty()
        },
        hasAnyContact = (uiState as? ChatRoomInfoUiState.Data)?.hasAnyContact == true,
        texts = attachTexts,
        viewModel = attachmentViewModel,
        pickLocation = { pickLocation(ChatRoomLocationPickerNavKey(chatId)) },
        onSendLocation = { location ->
            composerViewModel.onSendLocation(
                latitude = location.latitude.toFloat(),
                longitude = location.longitude.toFloat(),
                snapshot = location.snapshot,
                editingMessageId = location.editingMessageId,
            )
        },
    )

    // The pickers need the app components, so they are created only when the message actions
    // can run. A picker that is created later still gets its result after a process death,
    // because the result waits in the activity result registry.
    (actionsUiState as? ChatRoomActionsUiState.Data)?.let { state ->
        val pickForwardDestinations = rememberForwardDestinationsPicker(
            onPicked = { messageIds, chatIds, contactIds ->
                actionsViewModel.onForwardMessages(
                    messages = currentLoadedMessageItems.messagesWithIds(messageIds),
                    chatIds = chatIds,
                    contactHandles = contactIds,
                )
            },
        )
        val pickImportFolder = rememberImportFolderPicker(
            navigationHandler = navigationHandler,
            onPicked = { messageIds, targetFolder ->
                actionsViewModel.onImportFolderSelected(
                    messages = currentLoadedMessageItems.messagesWithIds(messageIds)
                        .filterIsInstance<NodeAttachmentMessage>(),
                    parentHandle = targetFolder.longValue,
                )
            },
        )
        val nameCollisionLauncher = rememberNameCollisionLauncher(navigationHandler::navigate)
        NameCollisionResultEffect(
            monitorResult = navigationHandler::monitorResult,
            clearResult = navigationHandler::clearResult,
            onOutcome = { outcome ->
                val message = when (outcome) {
                    is NameCollisionOutcome.ActionCompleted -> outcome.result.message
                    is NameCollisionOutcome.Failed ->
                        context.getString(sharedR.string.general_text_error)
                    // An import is a copy, so the screen never returns choices.
                    is NameCollisionOutcome.Resolved -> null
                }
                message?.let {
                    coroutineScope.launch { snackbarHostState?.showAutoDurationSnackbar(it) }
                }
            },
        )

        EventEffect(
            event = state.actionEvent,
            onConsumed = actionsViewModel::onActionEventConsumed,
        ) { event ->
            when (event) {
                is ChatRoomActionEvent.EditMessage ->
                    composerViewModel.onEditMessage(event.messageId, event.content)

                is ChatRoomActionEvent.EditLocation -> pickLocation(
                    editLocationPicker(
                        chatId = chatId,
                        messageId = event.messageId,
                        messages = currentLoadedMessageItems,
                    )
                )

                is ChatRoomActionEvent.CopyText -> event.copyToClipboard(context)
                is ChatRoomActionEvent.PickForwardDestinations ->
                    pickForwardDestinations(event.messages.map { it.msgId })

                is ChatRoomActionEvent.PickImportFolder ->
                    pickImportFolder(event.messages.map { it.msgId })

                is ChatRoomActionEvent.ResolveNameCollisions ->
                    nameCollisionLauncher.launch(event.collisions)

                is ChatRoomActionEvent.ShareFiles ->
                    context.startActivity(event.toShareChooser(context))

                is ChatRoomActionEvent.OpenWith ->
                    context.startActivity(event.toOpenWithChooser(context))

                is ChatRoomActionEvent.ShowMessageOptions,
                is ChatRoomActionEvent.ShowNotSentOptions,
                    -> event.actionNavKey(chatId)?.let(openSheet)

                else -> (event.actionNavKey(chatId)
                    ?: event.openFileNavKey(fileNavKeyMapper))
                    ?.let(navigationHandler::navigate)
            }
        }
        EventEffect(
            event = state.transferEvent,
            onConsumed = actionsViewModel::onTransferEventConsumed,
        ) { event -> transferHandler.setTransferEvent(event) }
    }

    ChatRoomInfoHost(
        uiState = uiState,
        actions = rememberChatRoomInfoActions(viewModel),
        navigationHandler = navigationHandler,
        chatId = chatId,
        appBarTexts = appBarTexts,
        callTexts = callTexts,
        messageTexts = messageTexts,
        onBack = onBack,
        onDeleteMessages = { messageIds ->
            actionsViewModel.onDeleteConfirmed(currentLoadedMessageItems.messagesWithIds(messageIds))
        },
        onSelectClick = if (loadedMessageItems.any { it.isSelectable }) {
            {
                Analytics.tracker.trackEvent(ChatConversationSelectMenuToolbarEvent)
                selectionState.enableSelectMode()
            }
        } else {
            null
        },
        selectionTopBar = if (selectionState.isSelectMode) {
            {
                val selectedMessages = loadedMessageItems
                    .filter { it.id in selectionState.selectedIds }
                    .map { it.message }
                // The actions depend on the actions state, so they must update when it changes.
                val actions = remember(selectedMessages, actionsUiState) {
                    actionsViewModel.getApplicableActions(selectedMessages)
                }
                ChatRoomSelectionAppBar(
                    selectedCount = selectedMessages.size,
                    actions = actions,
                    texts = messageActionTexts,
                    onActionClick = { action ->
                        action.toolbarAnalyticsEvent()?.let { Analytics.tracker.trackEvent(it) }
                        actionsViewModel.onMessageAction(action, selectedMessages)
                        selectionState.exitSelectMode()
                    },
                    onClose = selectionState::exitSelectMode,
                )
            }
        } else {
            null
        },
        bottomBar = {
            ChatRoomBottomBar(
                infoUiState = uiState,
                composerUiState = composerUiState,
                texts = bottomBarTexts,
                onSendText = composerViewModel::onSendText,
                onUserTyping = composerViewModel::onUserTyping,
                onCloseEditing = composerViewModel::onCloseEditing,
                onSaveDraft = composerViewModel::onSaveDraft,
                onTextToApplyEventConsumed = composerViewModel::onTextToApplyEventConsumed,
                onVoiceClipEvent = composerViewModel::onVoiceClipRecordEvent,
                onAttachmentClick = {
                    navigationHandler.navigate(ChatRoomAttachSheetNavKey(chatId))
                },
                onJoin = viewModel::onJoinChat,
                onTransferEvent = transferHandler::setTransferEvent,
                onTransferEventConsumed = composerViewModel::onTransferEventConsumed,
                onMessageCannotBeEditedEventConsumed =
                    composerViewModel::onMessageCannotBeEditedEventConsumed,
            )
        },
    ) { contentPadding ->
        val infoState = uiState as? ChatRoomInfoUiState.Data
        // A long press works offline, because select mode does not need the server.
        val canActOnMessages = infoState?.chatRoom?.ownPrivilege.let {
            it == ChatRoomPermission.Standard || it == ChatRoomPermission.Moderator
        }
        ChatMessageList(
            items = messages,
            uiState = messageListUiState,
            isOfflineMode = infoState?.isOfflineMode == true,
            chat = ChatMessageListChat(
                title = infoState?.chatRoom?.title,
                firstMessageSubtitle = null,
                isNoteToSelf = infoState?.chatRoom?.isNoteToSelf == true,
                isOneToOneChat = infoState?.chatRoom?.let { !it.isGroup && !it.isMeeting } == true,
                areTransfersPaused = (actionsUiState as? ChatRoomActionsUiState.Data)
                    ?.areTransfersPaused == true,
            ),
            texts = messageListTexts,
            isSelectMode = selectionState.isSelectMode,
            selectedIds = selectionState.selectedIds,
            source = rowSource,
            callbacks = remember(
                actionsViewModel,
                selectionState,
                canActOnMessages,
                focusManager,
                chatId,
                openSheet,
            ) {
                ChatMessageRowCallbacks(
                    onLongClick = if (canActOnMessages) {
                        { item ->
                            Analytics.tracker.trackEvent(ChatMessageLongPressedEvent)
                            // The keyboard starts to hide while the actions of the message
                            // load, so that the sheet opens sooner.
                            focusManager.clearFocus()
                            actionsViewModel.onMessageLongClick(item.message)
                        }
                    } else {
                        null
                    },
                    onSelectionChanged = { item, _ -> selectionState.toggleSelection(item.id) },
                    onForwardClick = { item ->
                        actionsViewModel.onMessageAction(
                            action = MessageAction.Forward,
                            messages = listOf(item.message),
                        )
                    },
                    onNotSentClick = { item -> actionsViewModel.onNotSentClick(item.message) },
                    onReactionClick = { item, emoji ->
                        item.reactions.firstOrNull { it.reaction == emoji }
                            ?.let { actionsViewModel.onReactionClicked(item.id, it) }
                    },
                    onReactionLongClick = { item, emoji ->
                        if (emoji.isNotEmpty() && item.reactions.isNotEmpty()) {
                            openSheet(
                                ChatRoomReactionsInfoSheetNavKey(
                                    chatId = chatId,
                                    messageId = item.id,
                                    initialReaction = emoji,
                                )
                            )
                        }
                    },
                    onMoreReactionsClick = { item ->
                        openSheet(
                            ChatRoomEmojiPickerSheetNavKey(chatId = chatId, messageId = item.id)
                        )
                    },
                )
            },
            actions = remember(actionsViewModel, voiceClipViewModel, navigationHandler) {
                ChatMessageRowActions(
                    onFileClick = actionsViewModel::onOpenFile,
                    onGiphyClick = { src, title ->
                        navigationHandler.navigate(GiphyViewerNavKey(src = src, title = title))
                    },
                    onNavigate = navigationHandler::navigate,
                    onContactLinkClick = { contact ->
                        if (contact.isContact) {
                            navigationHandler.navigate(ContactInfoNavKey(email = contact.email))
                        }
                    },
                    onVoiceClipShown = voiceClipViewModel::onVoiceClipShown,
                    onVoiceClipPlayOrPauseClick = voiceClipViewModel::onPlayOrPauseClick,
                    onVoiceClipSeek = voiceClipViewModel::onSeek,
                )
            },
            onLatestMessageShown = messageListViewModel::onLatestMessageShown,
            onScrolledToLatestMessage = messageListViewModel::onScrolledToLatestMessage,
            onScrolledToUnreadHeader = messageListViewModel::onScrolledToUnreadHeader,
            contentPadding = contentPadding,
        )
    }
}

/**
 * The [ChatRoomInfoActions] that call [viewModel].
 */
@Composable
internal fun rememberChatRoomInfoActions(viewModel: ChatRoomInfoViewModel) =
    remember(viewModel) {
        ChatRoomInfoActions(
            onCallRequested = viewModel::onCallRequested,
            onCallPermissionsResult = viewModel::onCallPermissionsResult,
            onClearHistory = viewModel::onClearHistory,
            onMute = viewModel::onMute,
            onEndCallForAll = viewModel::onEndCallForAll,
            onInviteContacts = viewModel::onInviteContacts,
            onArchive = viewModel::onArchive,
            onUnarchive = viewModel::onUnarchive,
            onUnmute = viewModel::onUnmute,
            muteOptions = viewModel::muteOptions,
            onOpenCallEventConsumed = viewModel::onOpenCallEventConsumed,
            onCloseEventConsumed = viewModel::onCloseEventConsumed,
            onOpenWaitingRoomEventConsumed = viewModel::onOpenWaitingRoomEventConsumed,
            onPaywallEventConsumed = viewModel::onPaywallEventConsumed,
            onMicrophonePermissionDeniedEventConsumed =
                viewModel::onMicrophonePermissionDeniedEventConsumed,
            onRequestCallPermissionsEventConsumed = viewModel::onRequestCallPermissionsEventConsumed,
            onMessageEventConsumed = viewModel::onMessageEventConsumed,
        )
    }

/**
 * The destination that opens the file of a message, or null if the event does not open a file.
 */
internal fun ChatRoomActionEvent.openFileNavKey(fileNavKeyMapper: ChatFileNavKeyMapper): NavKey? =
    when (this) {
        is ChatRoomActionEvent.OpenPdf -> fileNavKeyMapper(
            message = message,
            content = FileNodeContent.Pdf(content),
            isZipBrowserRevampEnabled = false,
        )

        is ChatRoomActionEvent.OpenImageViewer -> fileNavKeyMapper(
            message = message,
            content = FileNodeContent.ImageForChat(messageIds),
            isZipBrowserRevampEnabled = false,
        )

        is ChatRoomActionEvent.OpenMediaPlayer -> fileNavKeyMapper(
            message = message,
            content = FileNodeContent.AudioOrVideo(content),
            isZipBrowserRevampEnabled = false,
        )

        is ChatRoomActionEvent.OpenTextEditor ->
            LegacyTextEditorNavKey(chatId = chatId, messageId = messageId)

        else -> null
    }

/**
 * The messages of the loaded rows with the given ids. A message that is not loaded any more is
 * left out.
 */
private fun List<ChatMessageItem>.messagesWithIds(messageIds: Collection<Long>) =
    filter { it.id in messageIds }.map { it.message }

/**
 * The analytics event of a message action that the user selected in the app bar in select mode.
 */
private fun MessageAction.toolbarAnalyticsEvent() = when (this) {
    MessageAction.SendMessage -> ChatConversationSendMessageActionMenuEvent
    MessageAction.Invite -> ChatConversationInviteActionMenuEvent
    MessageAction.Edit -> ChatConversationEditActionMenuEvent
    MessageAction.EditLocation -> ChatConversationEditActionMenuItemEvent
    MessageAction.Copy -> ChatConversationCopyActionMenuEvent
    MessageAction.Forward -> ChatConversationForwardActionMenuEvent
    MessageAction.Share -> ChatConversationShareActionMenuEvent
    MessageAction.Import -> ChatConversationAddToCloudDriveActionMenuEvent
    MessageAction.SaveToDevice -> ChatConversationDownloadActionMenuEvent
    MessageAction.Retry -> ChatConversationRetryMenuItemEvent
    MessageAction.ResumeTransfers -> ChatConversationResumeTransfersMenuItemEvent
    MessageAction.Delete -> ChatConversationDeleteActionMenuEvent
    MessageAction.OpenWith,
    MessageAction.ContactInfo,
    MessageAction.Select,
    MessageAction.AvailableOffline,
        -> null
}

/**
 * Test tag of the [ChatRoomEntry] screen.
 */
const val CHAT_ROOM_ENTRY_TAG = "chat_room_entry"
