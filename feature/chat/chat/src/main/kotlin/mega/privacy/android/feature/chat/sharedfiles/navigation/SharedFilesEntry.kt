package mega.privacy.android.feature.chat.sharedfiles.navigation

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
import kotlinx.coroutines.launch
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.extensions.showAutoDurationSnackbar
import mega.privacy.android.domain.entity.node.NameCollision
import mega.privacy.android.feature.chat.files.navigation.rememberForwardDestinationsPicker
import mega.privacy.android.feature.chat.files.navigation.rememberImportFolderPicker
import mega.privacy.android.feature.chat.files.view.forwardMessagesResultText
import mega.privacy.android.feature.chat.files.view.receivingChatId
import mega.privacy.android.feature.chat.sharedfiles.SharedFilesViewModel
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFileOpening
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFilesActionResult
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFilesUiState
import mega.privacy.android.feature.chat.sharedfiles.view.SharedFilesScreen
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.destination.OverDiskQuotaPaywallWarningNavKey
import mega.privacy.android.navigation.destination.ShowChatMessagesNavKey
import mega.privacy.android.shared.nodes.mapper.message.CopyRequestMessageMapperImpl
import mega.privacy.android.shared.nodes.mapper.message.toCopyRequestResult
import mega.privacy.android.shared.nodes.namecollision.NameCollisionOutcome
import mega.privacy.android.shared.nodes.namecollision.NameCollisionResultEffect
import mega.privacy.android.shared.nodes.namecollision.rememberNameCollisionLauncher
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Shared files entry, rendering the Compose shared files screen for the chat the destination was
 * opened with. It opens the viewers and the pickers that the screen asks for, hands downloads to
 * the transfer handler and shows the result of each action. Pops itself when the chat cannot be
 * found.
 *
 * @param navigationHandler
 * @param transferHandler Starts the downloads of the screen.
 * @param chatId Id of the chat whose shared files are shown.
 */
@SuppressLint("ComposeViewModelInjection")
@Composable
fun SharedFilesEntry(
    navigationHandler: NavigationHandler,
    transferHandler: TransferHandler,
    chatId: Long,
) {
    val viewModel = hiltViewModel<SharedFilesViewModel, SharedFilesViewModel.Factory> { factory ->
        factory.create(chatId)
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pickImportFolder = rememberImportFolderPicker(
        navigationHandler = navigationHandler,
        onPicked = viewModel::onImport,
    )
    val pickForwardDestinations = rememberForwardDestinationsPicker(
        onPicked = viewModel::onForward,
    )
    val nameCollisionLauncher = rememberNameCollisionLauncher(navigationHandler::navigate)
    var requestedOptionsMessageId by remember { mutableStateOf<Long?>(null) }

    SharedFilesEvents(
        uiState = uiState,
        navigationHandler = navigationHandler,
        transferHandler = transferHandler,
        onShowOptions = { requestedOptionsMessageId = it },
        onLaunchNameCollisions = nameCollisionLauncher::launch,
        onTransferEventConsumed = viewModel::onTransferEventConsumed,
        onNameCollisionEventConsumed = viewModel::onNameCollisionEventConsumed,
        onActionResultEventConsumed = viewModel::onActionResultEventConsumed,
        onPaywallEventConsumed = viewModel::onPaywallEventConsumed,
        onOpenFileEventConsumed = viewModel::onOpenFileEventConsumed,
    )

    SharedFilesScreen(
        uiState = uiState,
        onBackClick = navigationHandler::back,
        onLoadMore = viewModel::loadMore,
        onFileClick = { message ->
            viewModel.onUserInteraction()
            viewModel.onOpenFile(message.messageId)
        },
        onDownload = viewModel::onDownload,
        onSaveOffline = viewModel::onSaveOffline,
        onRemoveOffline = viewModel::onRemoveOffline,
        onImport = pickImportFolder,
        onForward = pickForwardDestinations,
        onRemove = viewModel::onDelete,
        requestedOptionsMessageId = requestedOptionsMessageId,
        onOptionsRequestHandled = { requestedOptionsMessageId = null },
    )
}

/**
 * Runs the one-time events of the shared files screen: it opens the viewers, the name collision
 * screen and the storage paywall, hands downloads to [transferHandler] and shows a snackbar for
 * each action result.
 *
 * @param uiState State with the events.
 * @param navigationHandler Opens the destinations and the chat that received forwarded messages.
 * @param transferHandler Starts the downloads.
 * @param onShowOptions Called with the message whose options show because no viewer can open its
 * file.
 * @param onLaunchNameCollisions Opens the name collision screen.
 * @param onTransferEventConsumed Called when the download is handed over.
 * @param onNameCollisionEventConsumed Called when the name collision screen opens.
 * @param onActionResultEventConsumed Called when the snackbar of an action result shows.
 * @param onPaywallEventConsumed Called when the paywall opens.
 * @param onOpenFileEventConsumed Called when the file opens.
 */
@Composable
internal fun SharedFilesEvents(
    uiState: SharedFilesUiState,
    navigationHandler: NavigationHandler,
    transferHandler: TransferHandler,
    onShowOptions: (messageId: Long) -> Unit,
    onLaunchNameCollisions: (List<NameCollision>) -> Unit,
    onTransferEventConsumed: () -> Unit,
    onNameCollisionEventConsumed: () -> Unit,
    onActionResultEventConsumed: () -> Unit,
    onPaywallEventConsumed: () -> Unit,
    onOpenFileEventConsumed: () -> Unit,
) {
    val context = LocalContext.current
    val snackbarHostState = LocalSnackBarHostState.current
    val coroutineScope = rememberCoroutineScope()

    NameCollisionResultEffect(
        monitorResult = navigationHandler::monitorResult,
        clearResult = navigationHandler::clearResult,
        onOutcome = { outcome ->
            outcome.message(context)?.let { message ->
                coroutineScope.launch { snackbarHostState?.showAutoDurationSnackbar(message) }
            }
        },
    )

    when (uiState) {
        SharedFilesUiState.Loading -> Unit

        SharedFilesUiState.Unavailable -> LaunchedEffect(Unit) {
            navigationHandler.back()
        }

        is SharedFilesUiState.Data -> {
            EventEffect(
                event = uiState.transferEvent,
                onConsumed = onTransferEventConsumed,
                action = transferHandler::setTransferEvent,
            )
            EventEffect(
                event = uiState.nameCollisionEvent,
                onConsumed = onNameCollisionEventConsumed,
                action = onLaunchNameCollisions,
            )
            EventEffect(
                event = uiState.paywallEvent,
                onConsumed = onPaywallEventConsumed,
            ) {
                navigationHandler.navigate(OverDiskQuotaPaywallWarningNavKey)
            }
            EventEffect(
                event = uiState.openFileEvent,
                onConsumed = onOpenFileEventConsumed,
            ) { opening ->
                when (opening) {
                    is SharedFileOpening.Viewer -> navigationHandler.navigate(opening.destination)
                    is SharedFileOpening.Options -> onShowOptions(opening.messageId)
                }
            }
            EventEffect(
                event = uiState.actionResultEvent,
                onConsumed = onActionResultEventConsumed,
            ) { result ->
                val chatId = (result as? SharedFilesActionResult.Forwarded)
                    ?.result?.receivingChatId
                val message = result.message(context)
                // The snackbar is shown in a scope of its own, because the effect ends when the
                // event is consumed and that would dismiss a snackbar that waits for its action.
                coroutineScope.launch {
                    val snackbarResult = snackbarHostState?.showAutoDurationSnackbar(
                        message = message,
                        actionLabel = chatId?.let {
                            context.getString(sharedR.string.general_view_button)
                        },
                    )
                    if (chatId != null && snackbarResult == SnackbarResult.ActionPerformed) {
                        navigationHandler.navigate(ShowChatMessagesNavKey(chatId))
                    }
                }
            }
        }
    }
}

private fun SharedFilesActionResult.message(context: Context): String = when (this) {
    is SharedFilesActionResult.Imported ->
        CopyRequestMessageMapperImpl(context)(result.toCopyRequestResult())

    SharedFilesActionResult.ImportFailed ->
        context.getString(sharedR.string.import_success_error)

    is SharedFilesActionResult.Forwarded -> forwardMessagesResultText(context.resources, result)

    SharedFilesActionResult.ForwardFailed,
    SharedFilesActionResult.DeleteFailed,
        -> context.getString(sharedR.string.general_text_error)

    SharedFilesActionResult.AlreadyAvailableOffline ->
        context.getString(sharedR.string.file_already_exists)
}

private fun NameCollisionOutcome.message(context: Context): String? = when (this) {
    is NameCollisionOutcome.ActionCompleted -> result.message
    is NameCollisionOutcome.Failed -> context.getString(sharedR.string.general_text_error)
    // An import is a copy, so the screen never returns choices for the caller to apply.
    is NameCollisionOutcome.Resolved -> null
}
