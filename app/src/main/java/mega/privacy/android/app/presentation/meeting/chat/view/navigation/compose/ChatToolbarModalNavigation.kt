package mega.privacy.android.app.presentation.meeting.chat.view.navigation.compose

import androidx.compose.material.ScaffoldState
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavOptions
import androidx.navigation.navOptions
import androidx.compose.material.navigation.bottomSheet
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.app.presentation.meeting.chat.model.ChatViewModel
import mega.privacy.android.app.presentation.meeting.chat.view.sheet.ChatToolbarBottomSheet
import mega.privacy.android.navigation.destination.AddContactsNavKey

internal fun NavGraphBuilder.chatToolbarModal(
    navController: NavHostController,
    scaffoldState: ScaffoldState,
    onCameraPermissionDenied: () -> Unit,
    onLocationPermissionDenied: () -> Unit,
    onNavigate: (NavKey) -> Unit,
    closeBottomSheets: () -> Unit,
) {
    bottomSheet(route = "toolbarModal") { backStackEntry ->
        val viewModel = backStackEntry.sharedViewModel<ChatViewModel>(navController)
        val uiState by viewModel.state.collectAsStateWithLifecycle()

        ChatToolbarBottomSheet(
            onNavigateToAddContacts = { onNavigate(AddContactsNavKey(preselectedHandles = emptyList())) },
            uiState = uiState,
            scaffoldState = scaffoldState,
            onPickLocation = {
                navController.navigateChatLocationDialog(
                    navOptions {
                        popUpTo("toolbarModal") {
                            inclusive = true
                        }
                    }
                )
            },
            onSendGiphyMessage = viewModel::onSendGiphyMessage,
            closeModal = navController::popBackStack,
            onAttachFiles = { files, pitagTrigger ->
                viewModel.onAttachFiles(files, pitagTrigger)
            },
            onGalleryFilesPicked = viewModel::onGalleryFilesPicked,
            hideSheet = closeBottomSheets,
            navigateToFileModal = navController::navigateChatFileModal,
            isVisible = true,
            onCameraPermissionDenied = onCameraPermissionDenied,
            onLocationPermissionDenied = onLocationPermissionDenied,
            onAttachScan = viewModel::onAttachScan,
            onDocumentScannerInitializationFailed = {
                navController.navigateToDocumentScanningErrorDialog(
                    navOptions {
                        popUpTo("toolbarModal") {
                            inclusive = true
                        }
                    }
                )
            },
            onDocumentScannerFailedToOpen = viewModel::onDocumentScannerFailedToOpen,
            onGmsDocumentScannerConsumed = viewModel::onGmsDocumentScannerConsumed,
        )
    }
}

internal fun NavHostController.navigateToChatToolbarModal(navOptions: NavOptions? = null) {
    navigate("toolbarModal", navOptions)
}