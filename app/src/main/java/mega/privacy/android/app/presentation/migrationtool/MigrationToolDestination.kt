package mega.privacy.android.app.presentation.migrationtool

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.app.presentation.browser.launchInBrowser
import mega.privacy.android.app.presentation.migrationtool.model.MigrationToolUiState
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.navigation.contract.transparent.transparentMetadata
import mega.privacy.android.navigation.destination.MigrationToolNavKey
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Adds the [MigrationToolNavKey] entry, which opens the mobile-web migration tool and then
 * removes the entry from the back stack. If the session transfer URL cannot be created or no
 * browser opens, the entry shows an error snackbar and does not open the migration tool
 * without a session.
 */
fun EntryProviderScope<NavKey>.migrationToolDestination(
    removeDestination: () -> Unit,
    snackbarEventQueue: SnackbarEventQueue,
) {
    entry<MigrationToolNavKey>(
        metadata = transparentMetadata()
    ) {
        val context = LocalContext.current
        val viewModel = hiltViewModel<MigrationToolViewModel>()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()

        LaunchedEffect(uiState) {
            val isOpened = when (val state = uiState) {
                MigrationToolUiState.Loading -> return@LaunchedEffect
                is MigrationToolUiState.Ready -> launchInBrowser(context, state.url)
                MigrationToolUiState.Failed -> false
            }
            if (!isOpened) {
                snackbarEventQueue.queueMessage(sharedR.string.general_text_error)
            }
            removeDestination()
        }
    }
}
