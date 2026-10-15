package mega.privacy.android.feature.sync.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.model.GlobalUpdate
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.qualifier.SystemTime
import mega.privacy.android.feature.sync.data.forEach
import mega.privacy.android.feature.sync.data.gateway.SyncGateway
import mega.privacy.android.feature.sync.data.gateway.SyncStatsCacheGateway
import mega.privacy.android.feature.sync.data.mapper.progress.SyncStatsSampleMapper
import mega.privacy.android.feature.sync.data.mapper.progress.SyncWorkStateMapper
import mega.privacy.android.feature.sync.data.model.MegaSyncListenerEvent
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunSnapshot
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncStatsSample
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkStatesUpdate
import mega.privacy.android.feature.sync.domain.repository.SyncProgressRepository
import nz.mega.sdk.MegaEvent
import nz.mega.sdk.MegaSyncStats
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

/**
 * Holds the app-wide run snapshot, so every surface shares one run baseline, and reads the
 * existing sync listener into the sync states its run folds. Building it starts nothing.
 */
@Singleton
internal class SyncProgressRepositoryImpl @Inject constructor(
    private val syncGateway: SyncGateway,
    private val megaApiGateway: MegaApiGateway,
    private val syncStatsCacheGateway: SyncStatsCacheGateway,
    private val syncWorkStateMapper: SyncWorkStateMapper,
    private val syncStatsSampleMapper: SyncStatsSampleMapper,
    @SystemTime private val currentTimeProvider: () -> Long,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : SyncProgressRepository {

    private val published = MutableStateFlow(SyncRunSnapshot.NotSeeded)
    private val runSnapshot: StateFlow<SyncRunSnapshot> = published.asStateFlow()
    private val currentGeneration = MutableStateFlow(0L)

    // Keeps a reset from landing between a publish's generation check and its write.
    private val publishLock = Mutex()

    override fun monitorSyncRunSnapshot(): Flow<SyncRunSnapshot> = runSnapshot

    override fun monitorSyncWorkStates(): Flow<SyncWorkStatesUpdate> = channelFlow {
        val inputs = Channel<Input>(Channel.UNLIMITED)
        // One subscription for the whole collection: a reset must not re-register the SDK listener,
        // and every seed read must find it already subscribed.
        launch(start = CoroutineStart.UNDISPATCHED) {
            syncGateway.syncUpdate.collect { inputs.send(Input.Event(it)) }
        }
        // The SDK can load the syncs after the seed read, and a sync it loads without resuming
        // sends no sync event. The syncs-restored event comes after the load, so the list is read again.
        launch(start = CoroutineStart.UNDISPATCHED) {
            runCatching {
                megaApiGateway.globalUpdates.collect {
                    if (it.isSyncsRestored()) inputs.send(Input.Reread)
                }
            }.logAndSwallowExceptions()
        }
        var fold: Job? = null
        currentGeneration.collect { generation ->
            fold?.cancelAndJoin()
            fold = launch(start = CoroutineStart.UNDISPATCHED) {
                // A reset can change the account, so an event from before it must not be applied;
                // the seed read below already covers it.
                while (inputs.tryReceive().isSuccess) Unit
                var isFirst = true
                syncWorkStates(inputs).collect { syncs ->
                    // An empty seed can come from a read before the SDK loaded the syncs, and offline
                    // the SDK never reports the syncs restored, so an empty seed is read once more.
                    if (isFirst && syncs.isEmpty()) {
                        launch {
                            delay(SEED_RECHECK)
                            inputs.send(Input.Reread)
                        }
                    }
                    isFirst = false
                    send(SyncWorkStatesUpdate(generation, syncs))
                }
            }
        }
    }.flowOn(ioDispatcher)

    override suspend fun publishSyncRunSnapshot(snapshot: SyncRunSnapshot, generation: Long) {
        publishLock.withLock {
            if (generation == currentGeneration.value) published.value = snapshot
        }
    }

    override suspend fun resetSyncRunSnapshot() {
        publishLock.withLock {
            currentGeneration.value += 1
            published.value = SyncRunSnapshot.NotSeeded
        }
    }

    // Null until the seed read succeeds, so an unreadable seed is retried at the next event.
    private fun syncWorkStates(inputs: ReceiveChannel<Input>): Flow<List<SyncWorkState>> =
        flow {
            emit(Input.Refresh)
            for (input in inputs) emit(input)
        }
            .runningFold<Input, Map<Long, SyncWorkState>?>(null) { syncs, input -> reduce(syncs, input) }
            .filterNotNull()
            .map { it.values.toList() }

    private suspend fun reduce(syncs: Map<Long, SyncWorkState>?, input: Input): Map<Long, SyncWorkState>? {
        val now = currentTimeProvider()
        val seeded = syncs ?: readSyncList(previous = emptyMap(), isSeed = true, now = now) ?: return null
        return when (input) {
            Input.Refresh -> seeded
            Input.Reread -> if (syncs == null) {
                seeded
            } else {
                readSyncList(previous = syncs, isSeed = false, now = now) ?: syncs
            }

            is Input.Event -> apply(seeded, input.event, now)
        }
    }

    private suspend fun apply(
        syncs: Map<Long, SyncWorkState>,
        event: MegaSyncListenerEvent,
        now: Long,
    ): Map<Long, SyncWorkState> = when (event) {
        is MegaSyncListenerEvent.OnSyncStatsUpdated -> applyStats(syncs, event.syncStats, now)

        is MegaSyncListenerEvent.OnSyncStateChanged -> {
            val (stats, runningSince) = carriedOver(syncs[event.sync.backupId], now)
            syncs + (event.sync.backupId to syncWorkStateMapper(event.sync, stats, runningSince))
        }

        is MegaSyncListenerEvent.OnSyncDeleted -> syncs - event.sync.backupId

        MegaSyncListenerEvent.OnGlobalSyncStateChanged,
        MegaSyncListenerEvent.OnRefreshSyncState,
            -> syncs
    }

    private suspend fun applyStats(
        syncs: Map<Long, SyncWorkState>,
        stats: MegaSyncStats,
        now: Long,
    ): Map<Long, SyncWorkState> {
        val backupId = stats.backupId
        val known = if (backupId in syncs) {
            syncs
        } else {
            readSyncList(previous = syncs, isSeed = false, now = now) ?: return syncs
        }
        val entry = known[backupId]
        return if (entry?.runState == SyncRunState.Running) {
            known + (backupId to entry.copy(stats = syncStatsSampleMapper(stats)))
        } else {
            known
        }
    }

    /**
     * Returns the syncs of a fresh list read, or null when the read fails. Cached stats are read
     * only at the seed: after a suspend the SDK restarts its counters, so a cached entry is stale.
     */
    private suspend fun readSyncList(
        previous: Map<Long, SyncWorkState>,
        isSeed: Boolean,
        now: Long,
    ): Map<Long, SyncWorkState>? {
        val list = try {
            syncGateway.getFolderPairs()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Could not read the sync list")
            return null
        }
        val cached = if (isSeed) readCachedStats() else emptyMap()
        return buildMap {
            list.forEach { sync ->
                val (stats, runningSince) = if (isSeed) {
                    cached[sync.backupId]?.let { syncStatsSampleMapper(it) } to null
                } else {
                    carriedOver(previous[sync.backupId], now)
                }
                put(sync.backupId, syncWorkStateMapper(sync, stats, runningSince))
            }
        }
    }

    private fun readCachedStats(): Map<Long, MegaSyncStats> = try {
        syncStatsCacheGateway.getAllSyncStats().associateBy { it.backupId }
    } catch (e: Exception) {
        Timber.w(e, "Could not read the cached sync stats")
        emptyMap()
    }

    /** A sync staying Running keeps its stats; one entering Running starts without stats, now. */
    private fun carriedOver(previous: SyncWorkState?, now: Long): Pair<SyncStatsSample?, Long?> =
        if (previous?.runState == SyncRunState.Running) {
            previous.stats to previous.runningSinceMillis
        } else {
            null to now
        }

    private sealed interface Input {
        data object Refresh : Input
        data class Event(val event: MegaSyncListenerEvent) : Input
        data object Reread : Input
    }

    private fun GlobalUpdate.isSyncsRestored() =
        this is GlobalUpdate.OnEvent && event?.type == MegaEvent.EVENT_SYNCS_RESTORED

    companion object {
        /** How long after an empty seed the sync list is read once more. */
        val SEED_RECHECK = 2.seconds
    }
}
