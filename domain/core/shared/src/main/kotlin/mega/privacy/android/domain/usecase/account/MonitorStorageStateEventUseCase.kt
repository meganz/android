package mega.privacy.android.domain.usecase.account

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.stateIn
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.StorageStateEvent
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.repository.NotificationsRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Use case to monitor the latest state of [StorageStateEvent]
 */
@Singleton
class MonitorStorageStateEventUseCase @Inject constructor(
    private val notificationsRepository: NotificationsRepository,
    @ApplicationScope private val scope: CoroutineScope,
) {

    private val events: StateFlow<StorageStateEvent> by lazy {
        notificationsRepository
            .monitorEvent()
            .filterIsInstance<StorageStateEvent>()
            // A `StorageState.Change` event asks for a refresh of the account details and is not a
            // storage state of the account. It must not replace the cached state, because readers
            // compare the cached state with `StorageState.PayWall` and `StorageState.Red`.
            .filter { it.storageState != StorageState.Change }
            .stateIn(
                scope = scope,
                started = SharingStarted.Eagerly,
                initialValue = StorageStateEvent(
                    handle = 1L,
                    storageState = StorageState.Unknown  // initial state is [StorageState.Unknown]
                )
            )
    }

    /**
     *
     * The state flow of [StorageStateEvent]
     */
    operator fun invoke() = events
}