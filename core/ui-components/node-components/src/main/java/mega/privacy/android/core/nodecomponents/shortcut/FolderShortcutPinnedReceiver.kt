package mega.privacy.android.core.nodecomponents.shortcut

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.resources.R as sharedR
import timber.log.Timber
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/** Receives the explicit pin-success PendingIntent without retaining any screen or callback. */
@AndroidEntryPoint
class FolderShortcutPinnedReceiver : BroadcastReceiver() {
    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    @Inject
    lateinit var snackbarEventQueue: SnackbarEventQueue

    override fun onReceive(context: Context, intent: Intent) {
        reportPinned(goAsync())
    }

    internal fun reportPinned(pendingResult: PendingResult) {
        applicationScope.launch {
            try {
                // Limit the work to 5 s so that a blocked snackbar queue cannot keep the broadcast alive.
                withTimeoutOrNull(5.seconds) {
                    snackbarEventQueue.queueMessage(sharedR.string.add_to_home_screen_success)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Timber.e(exception, "Could not report the pinned folder shortcut")
            }
        }.invokeOnCompletion { pendingResult.finish() }
    }
}
