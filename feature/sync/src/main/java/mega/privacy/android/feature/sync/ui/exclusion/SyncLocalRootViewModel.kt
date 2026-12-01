package mega.privacy.android.feature.sync.ui.exclusion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.feature.sync.domain.usecase.sync.GetFolderPairsUseCase
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Reads the local root of a sync, for a caller outside the sync feature that knows only the sync
 * id and opens its exclusions. When the sync is gone, it queues an error snackbar, because the
 * destination then closes and the user must know why.
 */
@HiltViewModel(assistedFactory = SyncLocalRootViewModel.Factory::class)
internal class SyncLocalRootViewModel @AssistedInject constructor(
    @Assisted private val syncId: Long,
    private val getFolderPairsUseCase: GetFolderPairsUseCase,
    private val snackbarEventQueue: SnackbarEventQueue,
) : ViewModel() {

    private val _state = MutableStateFlow<SyncLocalRootState>(SyncLocalRootState.Loading)

    /**
     * The local root of the sync
     */
    val state: StateFlow<SyncLocalRootState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val localRoot = runCatching { getFolderPairsUseCase() }
                .logAndSwallowExceptions()
                .getOrNull()
                ?.firstOrNull { it.id == syncId }
                ?.let { UriPath(it.localFolderPath) }
            if (localRoot == null) {
                snackbarEventQueue.queueMessage(sharedR.string.general_text_error)
                _state.value = SyncLocalRootState.NotFound
            } else {
                _state.value = SyncLocalRootState.Found(localRoot)
            }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(syncId: Long): SyncLocalRootViewModel
    }
}

/**
 * The local root of a sync
 */
internal sealed interface SyncLocalRootState {

    /**
     * The folder pairs are being read
     */
    data object Loading : SyncLocalRootState

    /**
     * @property localRoot The local root of the sync
     */
    data class Found(val localRoot: UriPath) : SyncLocalRootState

    /**
     * The sync does not exist any more, or the read failed
     */
    data object NotFound : SyncLocalRootState
}
