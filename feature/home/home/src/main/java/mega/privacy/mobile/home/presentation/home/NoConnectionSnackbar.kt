package mega.privacy.mobile.home.presentation.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.launch
import mega.android.core.ui.model.SnackbarAttributes
import mega.android.core.ui.model.SnackbarDuration
import mega.privacy.android.navigation.contract.queue.snackbar.rememberSnackBarQueue
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Returns a callback that tells the user the action they tapped needs an internet connection.
 *
 * The duration is [SnackbarDuration.Short], because the automatic duration gives a message of
 * more than 50 characters 10 seconds, and this message is 59 characters in English. The message
 * has no action button, so 10 seconds keeps it on screen long after the user has read it.
 */
@Composable
internal fun rememberNoConnectionSnackbar(): () -> Unit {
    val coroutineScope = rememberCoroutineScope()
    val snackBarEventQueue = rememberSnackBarQueue()
    val message = stringResource(sharedR.string.check_internet_connection_error)
    return remember(coroutineScope, snackBarEventQueue, message) {
        {
            coroutineScope.launch {
                snackBarEventQueue.queueMessage(
                    SnackbarAttributes(message = message, duration = SnackbarDuration.Short)
                )
            }
        }
    }
}
