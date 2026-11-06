package mega.privacy.android.feature.sync.domain.usecase.progress

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.transformLatest
import mega.privacy.android.domain.qualifier.DefaultDispatcher
import mega.privacy.android.domain.qualifier.SystemTime
import mega.privacy.android.feature.sync.domain.entity.StalledIssue
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEpisodeProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunSnapshot
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferSpeeds
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import mega.privacy.android.feature.sync.domain.extension.throttleLatest
import mega.privacy.android.feature.sync.domain.usecase.sync.MonitorSyncStalledIssuesUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.MonitorSyncPauseReasonUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.MonitorUserPausedSyncIdsUseCase
import javax.inject.Inject
import kotlin.math.floor
import kotlin.time.Duration.Companion.seconds

/**
 * Monitors the card progress of every sync in the run snapshot, keyed by sync id. A sync that
 * the snapshot does not list has no entry, so Camera Uploads and Media Uploads keep their status.
 */
internal class MonitorSyncCardProgressUseCase @Inject constructor(
    private val monitorSyncRunSnapshotUseCase: MonitorSyncRunSnapshotUseCase,
    private val monitorSyncTransferStoreUseCase: MonitorSyncTransferStoreUseCase,
    private val monitorSyncTransferSpeedsUseCase: MonitorSyncTransferSpeedsUseCase,
    private val monitorSyncStalledIssuesUseCase: MonitorSyncStalledIssuesUseCase,
    private val monitorSyncPauseReasonUseCase: MonitorSyncPauseReasonUseCase,
    private val monitorUserPausedSyncIdsUseCase: MonitorUserPausedSyncIdsUseCase,
    private val getSyncCardStatusUseCase: GetSyncCardStatusUseCase,
    private val getSyncCardSpeedsUseCase: GetSyncCardSpeedsUseCase,
    private val getSyncPauseActionUseCase: GetSyncPauseActionUseCase,
    @SystemTime private val currentTimeProvider: () -> Long,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) {

    /** @return the map, distinct; empty while the run snapshot is not seeded */
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<Map<Long, SyncCardProgress>> = combine(
        monitorSyncRunSnapshotUseCase(),
        monitorSyncTransferStoreUseCase(),
        monitorSyncTransferSpeedsUseCase(),
        pauseInputs(),
        // The shared list can start late, and a card must not wait for it.
        monitorSyncStalledIssuesUseCase().onStart { emit(emptyList()) },
    ) { snapshot, store, appSpeeds, pause, issues ->
        Inputs(snapshot, store, appSpeeds, pause, issues)
    }
        .throttleLatest(THROTTLE)
        .transformLatest { inputs ->
            while (true) {
                val nowMillis = currentTimeProvider()
                val cards = buildCards(inputs, nowMillis)
                emit(cards.byId)
                val wakeAtMillis = cards.reevaluateAtMillis ?: break
                delay(wakeAtMillis - nowMillis)
            }
        }
        .distinctUntilChanged()
        .flowOn(defaultDispatcher)

    private fun pauseInputs(): Flow<PauseInputs> = combine(
        monitorSyncPauseReasonUseCase().distinctUntilChanged(),
        monitorUserPausedSyncIdsUseCase(),
    ) { reason, userPausedIds -> PauseInputs(reason, userPausedIds) }

    private fun buildCards(inputs: Inputs, nowMillis: Long): Cards {
        val issueCounts = inputs.issues.groupingBy { it.syncId }.eachCount()
        val speeds = getSyncCardSpeedsUseCase(inputs.store, inputs.appSpeeds)
        var reevaluateAtMillis: Long? = null
        val byId = inputs.snapshot.syncs.associate { sync ->
            val progress = inputs.snapshot.perSync[sync.syncId] ?: SyncEpisodeProgress.None
            val isUserPaused = sync.syncId in inputs.pause.userPausedIds
            val result = getSyncCardStatusUseCase(
                sync = sync,
                progress = progress,
                issueCount = issueCounts[sync.syncId] ?: 0,
                isUserPaused = isUserPaused,
                pauseReason = inputs.pause.reason,
                nowMillis = nowMillis,
            )
            result.reevaluateAtMillis?.let { wakeAt ->
                reevaluateAtMillis = minOf(wakeAt, reevaluateAtMillis ?: wakeAt)
            }
            val isSuspended = sync.runState == SyncRunState.Suspended
            val itemsLeft =
                if (isSuspended) progress.interruptedItems else progress.remainingItems
            sync.syncId to SyncCardProgress(
                status = result.status,
                percent = percent(result.status, progress.fraction, itemsLeft),
                itemsLeft = itemsLeft,
                uploadSpeed = speeds[sync.syncId]?.uploadSpeed,
                downloadSpeed = speeds[sync.syncId]?.downloadSpeed,
                pauseAction = getSyncPauseActionUseCase(isUserPaused, sync.runState),
            )
        }
        return Cards(byId, reevaluateAtMillis)
    }

    // Only a completed run may show 100 %, so the card stops at 99 while work remains. A paused
    // run that finished has nothing left, so it shows no percent.
    private fun percent(status: SyncCardStatus, fraction: Float?, itemsLeft: Int): Int? =
        fraction
            ?.takeIf { status == SyncCardStatus.Updating || status is SyncCardStatus.Paused }
            ?.takeIf { !(status is SyncCardStatus.Paused && it >= 1f && itemsLeft == 0) }
            ?.let { floor(it * 100).toInt().coerceIn(0, 99) }

    private data class PauseInputs(val reason: SyncPauseReason?, val userPausedIds: Set<Long>)

    private data class Inputs(
        val snapshot: SyncRunSnapshot,
        val store: SyncTransferStoreState,
        val appSpeeds: SyncTransferSpeeds,
        val pause: PauseInputs,
        val issues: List<StalledIssue>,
    )

    private class Cards(val byId: Map<Long, SyncCardProgress>, val reevaluateAtMillis: Long?)

    companion object {
        /** At most one fold per window; the fold is O(rows) and must not run per store event. */
        val THROTTLE = 1.seconds
    }
}
