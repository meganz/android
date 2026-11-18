package mega.privacy.android.feature.sync.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.withContext
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.gateway.preferences.BackgroundWorkRunTimingPreferenceGateway
import mega.privacy.android.data.mapper.backup.SyncErrorMapper
import mega.privacy.android.data.mapper.sync.SyncTypeMapper
import mega.privacy.android.data.model.GlobalUpdate
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.exception.MegaSyncException
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.feature.sync.data.gateway.SyncGateway
import mega.privacy.android.feature.sync.data.gateway.SyncStatsCacheGateway
import mega.privacy.android.feature.sync.data.gateway.SyncWorkManagerGateway
import mega.privacy.android.feature.sync.data.mapper.FolderPairMapper
import mega.privacy.android.feature.sync.data.mapper.SyncByWifiToNetworkTypeMapper
import mega.privacy.android.feature.sync.data.mapper.stalledissue.StalledIssuesMapper
import mega.privacy.android.feature.sync.data.model.MegaSyncListenerEvent
import mega.privacy.android.feature.sync.domain.entity.FolderPair
import mega.privacy.android.feature.sync.domain.entity.StalledIssue
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineSignals
import mega.privacy.android.feature.sync.domain.repository.SyncRepository
import nz.mega.sdk.MegaError
import nz.mega.sdk.MegaSyncList
import timber.log.Timber
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal class SyncRepositoryImpl @Inject constructor(
    private val syncWorkManagerGateway: SyncWorkManagerGateway,
    private val syncGateway: SyncGateway,
    private val syncStatsCacheGateway: SyncStatsCacheGateway,
    private val megaApiGateway: MegaApiGateway,
    private val folderPairMapper: FolderPairMapper,
    private val stalledIssuesMapper: StalledIssuesMapper,
    private val syncErrorMapper: SyncErrorMapper,
    private val syncTypeMapper: SyncTypeMapper,
    private val syncByWifiToNetworkTypeMapper: SyncByWifiToNetworkTypeMapper,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @ApplicationScope private val appScope: CoroutineScope,
    private val backgroundWorkRunTimingPreferenceGateway: BackgroundWorkRunTimingPreferenceGateway,
) : SyncRepository {

    private val _refreshShow = MutableSharedFlow<Unit>()

    override suspend fun setupFolderPair(
        syncType: SyncType,
        name: String?,
        localPath: String,
        remoteFolderId: Long,
    ): Long? = withContext(ioDispatcher) {
        syncGateway.syncFolderPair(
            syncType = syncTypeMapper(syncType),
            name = name,
            localPath = localPath,
            remoteFolderId = remoteFolderId
        )
    }

    override suspend fun pauseSync(folderPairId: Long) = withContext(ioDispatcher) {
        syncGateway.pauseSync(folderPairId)
    }

    override suspend fun resumeSync(folderPairId: Long) = withContext(ioDispatcher) {
        syncGateway.resumeSync(folderPairId)
    }

    override suspend fun rescanSync(folderPairId: Long, reFingerprint: Boolean) =
        withContext(ioDispatcher) {
            syncGateway.rescanSync(folderPairId, reFingerprint)
        }

    override suspend fun getFolderPairs(): List<FolderPair> = withContext(ioDispatcher) {
        runCatching {
            mapToDomain(syncGateway.getFolderPairs())
        }
            .onFailure { Timber.e("Syncs fetching error: $it") }
            .getOrElse { emptyList() }
    }

    private suspend fun mapToDomain(model: MegaSyncList): List<FolderPair> {
        return (0 until model.size())
            .map { index ->
                val folderPairModel = model.get(index)
                val megaFolderName =
                    megaApiGateway.getMegaNodeByHandle(folderPairModel.megaHandle)?.name ?: ""
                val syncStats = syncStatsCacheGateway.getSyncStatsById(folderPairModel.backupId)
                folderPairMapper(
                    model = folderPairModel,
                    megaFolderName = megaFolderName,
                    syncStats = syncStats,
                )
            }
    }


    override suspend fun removeFolderPair(folderPairId: Long) = withContext(ioDispatcher) {
        syncGateway.removeFolderPair(folderPairId)
    }


    private val _syncChanges by lazy {
        merge(
            megaApiGateway
                .globalUpdates.filter { it is GlobalUpdate.OnGlobalSyncStateChanged }
                .map { MegaSyncListenerEvent.OnGlobalSyncStateChanged },
            syncGateway.syncUpdate
                .onEach {
                    if (it is MegaSyncListenerEvent.OnSyncStatsUpdated) {
                        syncStatsCacheGateway.setSyncStats(it.syncStats)
                    }
                },
            _refreshShow.map {
                MegaSyncListenerEvent.OnRefreshSyncState
            }
        ).flowOn(ioDispatcher)
            .shareIn(appScope, SharingStarted.Lazily)
    }
    override val syncChanges: Flow<MegaSyncListenerEvent> get() = _syncChanges

    override suspend fun getSyncStalledIssues(): List<StalledIssue> = withContext(ioDispatcher) {
        runCatching {
            syncGateway.getSyncStalledIssues()?.let { stalledIssues ->
                stalledIssuesMapper(
                    syncs = getFolderPairs(),
                    stalledIssues = stalledIssues
                )
            }.orEmpty()
        }
            .onFailure { Timber.e("Stalled Issues fetching error: $it") }
            .getOrElse { emptyList() }
    }

    private val _syncStalledIssues by lazy {
        // Conflated: the refresh delay must never back-pressure the shared sync event flow.
        _syncChanges
            .conflate()
            .onEach {
                delay(SYNC_REFRESH_DELAY.milliseconds)
            }
            .map { getSyncStalledIssues() }
            .onStart { emit(getSyncStalledIssues()) }
            .flowOn(ioDispatcher)
            .shareIn(appScope, SharingStarted.Lazily, replay = 1)
    }

    override fun monitorStalledIssues() = _syncStalledIssues

    private val _folderPair by lazy {
        _syncChanges
            .map { getFolderPairs() }
            .onStart { emit(getFolderPairs()) }
            .flowOn(ioDispatcher)
            .shareIn(appScope, SharingStarted.Lazily, replay = 1)
    }

    override fun monitorFolderPairChanges() = _folderPair

    override suspend fun refreshSync() {
        _refreshShow.emit(Unit)
    }

    @Throws(MegaSyncException::class)
    override suspend fun tryNodeSync(nodeId: NodeId) {
        val megaNode = megaApiGateway.getMegaNodeByHandle(nodeId.longValue)
            ?: throw MegaSyncException(
                errorCode = MegaError.API_EARGS,
                "Node not found"
            )
        val error = syncGateway.isNodeSyncableWithError(megaNode)

        if (error.errorCode != MegaError.API_OK) {
            val syncError = syncErrorMapper(error.syncError)

            throw MegaSyncException(
                error.errorCode,
                error.errorString,
                syncError = syncError
            )
        }
    }

    override suspend fun startSyncWorker(frequencyInMinutes: Int, wifiOnly: Boolean) {
        val networkType = syncByWifiToNetworkTypeMapper(wifiOnly)
        syncWorkManagerGateway.enqueueSyncWorkerRequest(frequencyInMinutes, networkType)
        recordRunTiming {
            recordScheduled(
                kind = BackgroundWorkKind.Sync,
                firstRunDelay = Duration.ZERO,
                interval = frequencyInMinutes.minutes,
            )
        }
    }

    override suspend fun stopSyncWorker() {
        syncWorkManagerGateway.cancelSyncWorkerRequest()
        recordRunTiming { recordCancelled(BackgroundWorkKind.Sync) }
    }

    /**
     * Writes the run timing and logs a failure instead of throwing it, because the timing is only
     * measured and must not change the result of the scheduling call.
     */
    private suspend fun recordRunTiming(
        block: suspend BackgroundWorkRunTimingPreferenceGateway.() -> Unit,
    ) {
        try {
            backgroundWorkRunTimingPreferenceGateway.block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Sync run timing was not recorded")
        }
    }

    override suspend fun changeSyncLocalRoot(
        syncBackupId: Long,
        newLocalSyncRootUri: String,
    ): Long? = withContext(ioDispatcher) {
        syncGateway.changeSyncLocalRoot(syncBackupId, newLocalSyncRootUri)
    }

    override suspend fun getSyncedNodeIds(): List<NodeId> = withContext(ioDispatcher) {
        runCatching {
            val megaSyncList = syncGateway.getFolderPairs()
            (0 until megaSyncList.size()).map { index ->
                NodeId(megaSyncList.get(index).megaHandle)
            }
        }.getOrElse { emptyList() }
    }

    private val signals: Flow<SyncEngineSignals> by lazy {
        merge(
            // The SDK fires no callback when the waiting reason changes, so it is polled.
            flow { while (true) { emit(Unit); delay(WAITING_POLL) } },
            megaApiGateway.globalUpdates
                .filter { it is GlobalUpdate.OnGlobalSyncStateChanged }
                .map { }
                .catch { Timber.w(it, "Global updates failed; the waiting poll continues") },
        )
            .map { read() }
            .distinctUntilChanged()
            .flowOn(ioDispatcher)
            .shareIn(
                scope = appScope,
                started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000, replayExpirationMillis = 0),
                replay = 1,
            )
    }

    override fun monitorSyncEngineSignals(): Flow<SyncEngineSignals> = signals

    private fun read(): SyncEngineSignals = runCatching {
        SyncEngineSignals(
            isWaiting = megaApiGateway.getWaitingReason() != 0,
            isSyncStalled = syncGateway.isSyncStalled(),
        )
    }.onFailure { Timber.w(it, "Failed to read the sync engine signals") }
        .getOrDefault(SyncEngineSignals.NotWaiting)

    private companion object {
        /**
         * Delay to ensure two things:
         * 1. correct stalled issues are loaded on app start (without the delay
         * we would get empty issues list first before getting the correct one)
         * 2. Prevent the situation when the SDK is too fast detecting
         * issues that are later resolved by the following sync loop.
         */
        const val SYNC_REFRESH_DELAY = 5000L

        val WAITING_POLL = 5.seconds
    }
}
