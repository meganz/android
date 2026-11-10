package mega.privacy.android.feature.chat.files.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.chat.SendToChatResult
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.ImportNavKey
import mega.privacy.android.navigation.destination.ImportResult
import mega.privacy.android.navigation.extensions.rememberMegaResultContract

/**
 * Remembers a function that opens the chat picker, so that the user selects the chats and the
 * contacts that receive the given messages.
 *
 * The message ids are saved with the state, so that the result is not lost when the activity is
 * recreated while the picker shows.
 *
 * @param onPicked Called with the messages, the selected chats and the selected contacts. It is
 * not called when the user selects nothing.
 * @param contract Contract that starts the picker.
 * @return A function that opens the picker for the given message ids.
 */
@Composable
fun rememberForwardDestinationsPicker(
    onPicked: (messageIds: List<Long>, chatIds: List<Long>, contactIds: List<Long>) -> Unit,
    contract: ActivityResultContract<LongArray, SendToChatResult?> =
        rememberMegaResultContract().sendToChatActivityResultContract,
): (messageIds: List<Long>) -> Unit {
    val currentOnPicked by rememberUpdatedState(onPicked)
    var pendingMessageIds by rememberSaveable { mutableStateOf<LongArray?>(null) }
    // The picker returns no node when it starts without nodes, so the same picker selects the
    // receivers of forwarded messages.
    val launcher = rememberLauncherForActivityResult(contract) { result ->
        val messageIds = pendingMessageIds?.toList().orEmpty()
        pendingMessageIds = null
        val chatIds = result?.chatIds?.toList().orEmpty()
        val contactIds = result?.userHandles?.toList().orEmpty()
        if (messageIds.isNotEmpty() && (chatIds.isNotEmpty() || contactIds.isNotEmpty())) {
            currentOnPicked(messageIds, chatIds, contactIds)
        }
    }
    return remember(launcher) {
        { messageIds ->
            if (messageIds.isNotEmpty()) {
                pendingMessageIds = messageIds.toLongArray()
                launcher.launch(LongArray(0))
            }
        }
    }
}

/**
 * Remembers a function that opens the cloud drive folder picker, so that the user selects the
 * folder that receives the files of the given messages.
 *
 * Only a result that this picker asked for is taken, because other screens can use the same
 * result key.
 *
 * @param navigationHandler Opens the picker and returns its result.
 * @param onPicked Called with the messages and the selected folder.
 * @return A function that opens the picker for the given message ids.
 */
@Composable
fun rememberImportFolderPicker(
    navigationHandler: NavigationHandler,
    onPicked: (messageIds: List<Long>, targetFolder: NodeId) -> Unit,
): (messageIds: List<Long>) -> Unit {
    val currentOnPicked by rememberUpdatedState(onPicked)
    var pendingMessageIds by rememberSaveable { mutableStateOf<LongArray?>(null) }
    val results = remember(navigationHandler) {
        navigationHandler.monitorResult<ImportResult?>(ImportNavKey.RESULT)
    }
    val result by results.collectAsStateWithLifecycle(null)

    LaunchedEffect(result, pendingMessageIds) {
        val messageIds = pendingMessageIds ?: return@LaunchedEffect
        if (result == null) return@LaunchedEffect
        val claimed = navigationHandler.takeResult<Any>(ImportNavKey.RESULT) as? ImportResult
            ?: return@LaunchedEffect
        pendingMessageIds = null
        currentOnPicked(messageIds.toList(), claimed.target)
    }

    return remember(navigationHandler) {
        { messageIds ->
            if (messageIds.isNotEmpty()) {
                pendingMessageIds = messageIds.toLongArray()
                navigationHandler.navigate(ImportNavKey(nodeIds = emptyList()))
            }
        }
    }
}
