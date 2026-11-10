package mega.privacy.android.app.sslverification

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mega.privacy.android.app.extensions.launchUrl
import mega.privacy.android.app.sslverification.model.SSLDialogState
import mega.privacy.android.app.sslverification.view.SSLErrorDialog

/**
 * Shows the SSL error dialog in a legacy activity.
 *
 * Only [mega.privacy.android.app.appstate.MegaActivity] shows the queued SSL error dialog, so a
 * legacy activity in front must show the dialog itself. The dialog shows only while the activity
 * is started and the failure is unacknowledged. Closing the dialog acknowledges the failure, so
 * that the queued dialog does not show again.
 */
@Composable
fun SSLErrorContainer(
    viewModel: SSLErrorViewModel = hiltViewModel(),
    content: @Composable () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    content()
    (state as? SSLDialogState.Ready)?.let { readyState ->
        val context = LocalContext.current
        SSLErrorDialog(
            closeDialog = viewModel::onDialogClosed,
            onRetry = viewModel::onRetry,
            onOpenBrowser = {
                viewModel.onDialogClosed()
                context.launchUrl(readyState.webUrl)
            },
            launchUrl = context::launchUrl,
        )
    }
}
