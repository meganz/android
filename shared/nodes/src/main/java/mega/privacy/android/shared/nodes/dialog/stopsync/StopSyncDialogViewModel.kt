package mega.privacy.android.shared.nodes.dialog.stopsync

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.sync.StopSyncUseCase
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.resources.R as sharedR
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel of [StopSyncDialog]. [stopSync] runs in `applicationScope`, because the dialog
 * closes before the sync stops and `viewModelScope` is then cancelled.
 */
@HiltViewModel
class StopSyncDialogViewModel @Inject constructor(
    private val stopSyncUseCase: StopSyncUseCase,
    private val snackbarEventQueue: SnackbarEventQueue,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : ViewModel() {

    /**
     * Stops the sync [syncId] and queues a snackbar message if the sync stops successfully.
     */
    fun stopSync(syncId: Long) {
        applicationScope.launch {
            runCatching { stopSyncUseCase(syncId) }
                .onSuccess {
                    snackbarEventQueue.queueMessage(sharedR.string.sync_snackbar_message_confirm_sync_stopped)
                }
                .onFailure { Timber.e(it) }
        }
    }
}
