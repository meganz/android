package mega.privacy.android.app.presentation.meeting.chat.view.navigation.compose

import androidx.compose.material.ScaffoldState
import androidx.compose.material.navigation.BottomSheetNavigator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import mega.privacy.android.app.presentation.meeting.chat.model.ChatUiState
import mega.privacy.android.app.presentation.meeting.chat.model.ChatViewModel
import mega.privacy.android.app.presentation.meeting.chat.view.ChatView
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.navigation.destination.AddChatParticipantsNavKey
import mega.privacy.android.navigation.destination.AddContactsNavKey
import mega.privacy.android.navigation.destination.ShareFilesToChatNavKey

internal const val ConversationRoute = "conversation"

internal fun NavGraphBuilder.chatScreen(
    navController: NavHostController,
    bottomSheetNavigator: BottomSheetNavigator,
    scaffoldState: ScaffoldState,
    navigateToFreePlanLimitParticipants: () -> Unit,
    showOptionsModal: (Long) -> Unit,
    showEmojiModal: (Long) -> Unit,
    showNoContactToAddDialog: () -> Unit,
    showParticipatingInACallDialog: (Long) -> Unit,
    showAllContactsParticipateInChat: () -> Unit,
    showGroupOrContactInfoActivity: (ChatUiState) -> Unit,
    showClearChatConfirmationDialog: (Boolean) -> Unit,
    showMutePushNotificationDialog: (Boolean) -> Unit,
    showEndCallForAllDialog: () -> Unit,
    showToolbarModal: () -> Unit,
    showJoinCallDialog: (Boolean, Int) -> Unit,
    showUpgradeToProDialog: () -> Unit,
    navigateToChat: (Long) -> Unit,
    navigateToContactInfo: (String) -> Unit,
    navigateToMeeting: (Long, Boolean, Boolean) -> Unit,
    navigateToWaitingRoom: (Long) -> Unit,
    navigateToReactionInfo: () -> Unit,
    navigateToNotSentModal: () -> Unit,
    navigateToConversation: (Long) -> Unit,
    navigateToEditLocation: (Long) -> Unit,
    onBackPress: () -> Unit,
    enablePasscodeCheck: () -> Unit,
    navigateToWebSite: (String) -> Unit,
    onNavigate: (NavKey) -> Unit = {},
    monitorResult: (String) -> Flow<Any?> = { emptyFlow() },
    clearResult: (String) -> Unit = {},
) {
    composable(
        route = ConversationRoute
    ) { backStackEntry ->

        val viewModel = backStackEntry.sharedViewModel<ChatViewModel>(navController)
        val uiState by viewModel.state.collectAsStateWithLifecycle()

        val shareFilesToChatResult by monitorResult(ShareFilesToChatNavKey.RESULT)
            .collectAsStateWithLifecycle(null)
        LaunchedEffect(shareFilesToChatResult) {
            @Suppress("UNCHECKED_CAST")
            val nodeIds = (shareFilesToChatResult as? List<NodeId>)
                ?.takeIf { it.isNotEmpty() } ?: return@LaunchedEffect
            viewModel.onAttachNodes(nodeIds)
            clearResult(ShareFilesToChatNavKey.RESULT)
        }

        val addContactsResult by monitorResult(AddContactsNavKey.KEY)
            .collectAsStateWithLifecycle(null)
        LaunchedEffect(addContactsResult) {
            @Suppress("UNCHECKED_CAST")
            val emails = (addContactsResult as? List<String>)
                ?.takeIf { it.isNotEmpty() } ?: return@LaunchedEffect
            viewModel.onAttachContacts(emails)
            clearResult(AddContactsNavKey.KEY)
        }

        val addParticipantsResult by monitorResult(AddChatParticipantsNavKey.KEY)
            .collectAsStateWithLifecycle(null)
        LaunchedEffect(addParticipantsResult) {
            @Suppress("UNCHECKED_CAST")
            val emails = (addParticipantsResult as? List<String>)
                ?.takeIf { it.isNotEmpty() } ?: return@LaunchedEffect
            viewModel.inviteContactsToChat(uiState.chatId, emails)
            clearResult(AddChatParticipantsNavKey.KEY)
        }

        ChatView(
            bottomSheetNavigator = bottomSheetNavigator,
            uiState = uiState,
            onBackPressed = onBackPress,
            onMenuActionPressed = viewModel::handleActionPress,
            scaffoldState = scaffoldState,
            setSelectedMessages = viewModel::selectMessages,
            setSelectMode = viewModel::setSelectMode,
            setSelectedReaction = viewModel::setSelectedReaction,
            setReactionList = viewModel::setReactionList,
            setPendingAction = viewModel::setPendingAction,
            setAddingReactionTo = viewModel::setAddingReactionTo,
            getApplicableActions = viewModel::getApplicableActions,
            navigateToFreePlanLimitParticipants = navigateToFreePlanLimitParticipants,
            showOptionsModal = showOptionsModal,
            showEmojiModal = showEmojiModal,
            showNoContactToAddDialog = showNoContactToAddDialog,
            showParticipatingInACallDialog = showParticipatingInACallDialog,
            showAllContactsParticipateInChat = showAllContactsParticipateInChat,
            showGroupOrContactInfoActivity = showGroupOrContactInfoActivity,
            showClearChatConfirmationDialog = showClearChatConfirmationDialog,
            showMutePushNotificationDialog = showMutePushNotificationDialog,
            showEndCallForAllDialog = showEndCallForAllDialog,
            showToolbarModal = showToolbarModal,
            showJoinCallDialog = showJoinCallDialog,
            showUpgradeToProDialog = showUpgradeToProDialog,
            navigateToChat = navigateToChat,
            navigateToContactInfo = navigateToContactInfo,
            navigateToMeeting = navigateToMeeting,
            navigateToWaitingRoom = navigateToWaitingRoom,
            navigateToReactionInfo = navigateToReactionInfo,
            navigateToNotSentModal = navigateToNotSentModal,
            navigateToConversation = navigateToConversation,
            navigateToEditLocation = navigateToEditLocation,
            navigateToWebSite = navigateToWebSite,
            onNavigate = onNavigate,
            navHostController = navController,
            onNavigateToAddParticipants = { onNavigate(AddChatParticipantsNavKey(uiState.chatId)) },
            onInfoToShowConsumed = viewModel::onInfoToShowEventConsumed,
            enablePasscodeCheck = enablePasscodeCheck,
            archiveChat = viewModel::archiveChat,
            unarchiveChat = viewModel::unarchiveChat,
            startCall = viewModel::startCall,
            onCallStarted = viewModel::onCallStarted,
            onWaitingRoomOpened = viewModel::onWaitingRoomOpened,
            onStartOrJoinMeeting = viewModel::onStartOrJoinMeeting,
            onAnswerCall = viewModel::onAnswerCall,
            onSendClick = viewModel::sendTextMessage,
            onJoinChat = viewModel::onJoinChat,
            onSetPendingJoinLink = viewModel::onSetPendingJoinLink,
            onCloseEditing = viewModel::onCloseEditing,
            onAddReaction = viewModel::onAddReaction,
            onDeleteReaction = viewModel::onDeleteReaction,
            onForwardMessages = viewModel::onForwardMessages,
            consumeDownloadEvent = viewModel::consumeDownloadEvent,
            onActionToManageEventConsumed = viewModel::onActionToManageEventConsumed,
            onNavigationEventConsumed = viewModel::onNavigationEventConsumed,
            onVoiceClipRecordEvent = viewModel::onVoiceClipRecordEvent,
            onConsumeShouldUpgradeToProPlan = viewModel::onConsumeShouldUpgradeToProPlan,
        )
    }
}