package mega.privacy.android.app.presentation.meeting.chat.view.navigation.compose

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavOptions
import androidx.navigation.NavType
import androidx.navigation.compose.dialog
import androidx.navigation.navArgument
import mega.privacy.android.app.presentation.meeting.chat.model.ChatViewModel
import mega.privacy.android.app.presentation.meeting.chat.view.ChatLocationView
import mega.privacy.android.app.presentation.meeting.chat.view.navigation.INVALID_LOCATION_MESSAGE_ID

internal fun NavGraphBuilder.chatLocationDialog(
    navController: NavHostController,
) {
    dialog(
        route = "location?$msgIdArg={$msgIdArg}",
        arguments = listOf(
            navArgument(msgIdArg) {
                type = NavType.LongType
                defaultValue = INVALID_LOCATION_MESSAGE_ID
            },
        ),
    ) { backStackEntry ->
        val viewModel = backStackEntry.sharedViewModel<ChatViewModel>(navController)
        val state by viewModel.state.collectAsStateWithLifecycle()
        ChatLocationView(
            isGeolocationEnabled = state.isGeolocationEnabled,
            onEnableGeolocation = viewModel::onEnableGeolocation,
            onSendLocationMessage = viewModel::sendLocationMessage,
            onDismissView = navController::popBackStack,
            onLocationPermissionMissing = viewModel::onLocationPermissionMissing,
            msgId = backStackEntry.arguments?.getLong(msgIdArg) ?: INVALID_LOCATION_MESSAGE_ID,
        )
    }
}

/**
 * Opens the location picker.
 *
 * [msgId] is a navigation argument, so that the result of the picker is still delivered when the
 * system restarts the app while the picker is open. From API 37, the system can restart the app
 * when the one-time grant of the location button ends in the background.
 *
 * @param msgId Id of the location message to edit, or [INVALID_LOCATION_MESSAGE_ID] to send a new one.
 */
internal fun NavHostController.navigateChatLocationDialog(
    navOptions: NavOptions? = null,
    msgId: Long = INVALID_LOCATION_MESSAGE_ID,
) {
    navigate("location?$msgIdArg=$msgId", navOptions)
}

private const val msgIdArg = "msgId"
