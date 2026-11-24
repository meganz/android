package mega.privacy.android.data.repository.backgroundwork

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import mega.privacy.android.data.gateway.preferences.BackgroundWorkRunTimingPreferenceGateway
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLatenessEvent
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunStart
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunTiming
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

@Singleton
internal class DefaultBackgroundWorkRunTimingRepository @Inject constructor(
    private val backgroundWorkRunTimingPreferenceGateway: BackgroundWorkRunTimingPreferenceGateway,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : BackgroundWorkRunTimingRepository {

    override suspend fun recordScheduled(
        kind: BackgroundWorkKind,
        firstRunDelay: Duration,
        interval: Duration,
    ) = withContext(ioDispatcher) {
        backgroundWorkRunTimingPreferenceGateway.recordScheduled(kind, firstRunDelay, interval)
    }

    override suspend fun recordCancelled(kind: BackgroundWorkKind) = withContext(ioDispatcher) {
        backgroundWorkRunTimingPreferenceGateway.recordCancelled(kind)
    }

    override suspend fun recordRunStart(
        kind: BackgroundWorkKind,
        start: BackgroundWorkRunStart,
    ): BackgroundWorkRunTiming? = withContext(ioDispatcher) {
        backgroundWorkRunTimingPreferenceGateway.recordRunStart(kind, start)
    }

    override suspend fun recordRunEnd(
        kind: BackgroundWorkKind,
        finishedAt: Long,
        finishedElapsedRealtime: Long,
    ) = withContext(ioDispatcher) {
        backgroundWorkRunTimingPreferenceGateway.recordRunEnd(
            kind = kind,
            finishedAt = finishedAt,
            finishedElapsedRealtime = finishedElapsedRealtime,
        )
    }

    override suspend fun clearRunTiming(kind: BackgroundWorkKind) = withContext(ioDispatcher) {
        backgroundWorkRunTimingPreferenceGateway.clearRunTiming(kind)
    }

    override suspend fun clearAll() = withContext(ioDispatcher) {
        backgroundWorkRunTimingPreferenceGateway.clearAll()
    }

    override suspend fun incrementLongLateCount(now: Long): Int = withContext(ioDispatcher) {
        backgroundWorkRunTimingPreferenceGateway.incrementLongLateCount(now, LONG_LATE_COUNT_WINDOW)
    }

    override suspend fun getLongLateCount(now: Long): Int = withContext(ioDispatcher) {
        backgroundWorkRunTimingPreferenceGateway.getLongLateCount(now, LONG_LATE_COUNT_WINDOW)
    }

    override fun monitorPromptDismissedAt(): Flow<Long?> =
        backgroundWorkRunTimingPreferenceGateway.monitorPromptDismissedAt().flowOn(ioDispatcher)

    override suspend fun setPromptDismissedAt(timestamp: Long) = withContext(ioDispatcher) {
        backgroundWorkRunTimingPreferenceGateway.setPromptDismissedAt(timestamp)
    }

    override suspend fun addPendingLatenessEvent(event: BackgroundWorkLatenessEvent) =
        withContext(ioDispatcher) {
            backgroundWorkRunTimingPreferenceGateway.addPendingLatenessEvent(
                event = event,
                limit = MAX_PENDING_LATENESS_EVENTS,
            )
        }

    override suspend fun takePendingLatenessEvents(): List<BackgroundWorkLatenessEvent> =
        withContext(ioDispatcher) {
            backgroundWorkRunTimingPreferenceGateway.takePendingLatenessEvents()
        }

    override fun monitorPendingLatenessEvents(): Flow<List<BackgroundWorkLatenessEvent>> =
        backgroundWorkRunTimingPreferenceGateway.monitorPendingLatenessEvents()
            .flowOn(ioDispatcher)

    companion object {
        private val LONG_LATE_COUNT_WINDOW = 7.days

        /**
         * Limits the stored size while the app process does not start to report the events.
         */
        private const val MAX_PENDING_LATENESS_EVENTS = 50
    }
}
