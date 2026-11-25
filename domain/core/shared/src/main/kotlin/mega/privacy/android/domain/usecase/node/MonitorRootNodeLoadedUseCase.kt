package mega.privacy.android.domain.usecase.node

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import mega.privacy.android.domain.usecase.RootNodeExistsUseCase
import mega.privacy.android.domain.usecase.login.MonitorFetchNodesFinishUseCase
import javax.inject.Inject

/**
 * Monitor whether the root node is loaded.
 */
class MonitorRootNodeLoadedUseCase @Inject constructor(
    private val rootNodeExistsUseCase: RootNodeExistsUseCase,
    private val monitorFetchNodesFinishUseCase: MonitorFetchNodesFinishUseCase,
) {

    /**
     * Invoke.
     *
     * @return Flow of true when the root node is loaded, false otherwise.
     */
    operator fun invoke(): Flow<Boolean> =
        channelFlow {
            launch(start = CoroutineStart.UNDISPATCHED) {
                monitorFetchNodesFinishUseCase().collect { send(Unit) }
            }
            send(Unit)
        }.conflate()
            .map { rootNodeExistsUseCase() }
            .distinctUntilChanged()
}
