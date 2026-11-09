package mega.privacy.android.domain.usecase.media

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import javax.inject.Inject

/**
 * Use case for monitoring the node updates that can change the result of a media query.
 *
 * Use it to read media again only when the result can be different, for example the photos of
 * an open system album.
 */
class MonitorMediaScopeChangesUseCase @Inject constructor(
    private val monitorNodeUpdatesUseCase: MonitorNodeUpdatesUseCase,
) {
    /**
     * Invoke
     *
     * @return Flow that emits [Unit] for each node update that can change a media query result
     */
    operator fun invoke(): Flow<Unit> =
        monitorNodeUpdatesUseCase()
            .filter { it.mediaScopeChanges().isNotEmpty() }
            .map { }
}
