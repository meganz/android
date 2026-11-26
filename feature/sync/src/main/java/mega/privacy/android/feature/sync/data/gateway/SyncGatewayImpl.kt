package mega.privacy.android.feature.sync.data.gateway

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.suspendCancellableCoroutine
import mega.privacy.android.data.listener.OptionalMegaListenerInterface
import mega.privacy.android.data.listener.OptionalMegaRequestListenerInterface
import mega.privacy.android.data.mapper.backup.SyncErrorMapper
import mega.privacy.android.data.qualifier.MegaApi
import mega.privacy.android.domain.entity.sync.SyncError
import mega.privacy.android.domain.exception.MegaSyncException
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.feature.sync.data.model.MegaSyncListenerEvent
import mega.privacy.android.feature.sync.domain.exception.BackupAlreadyExistsException
import nz.mega.sdk.MegaApiAndroid
import nz.mega.sdk.MegaError
import nz.mega.sdk.MegaNode
import nz.mega.sdk.MegaRequest
import nz.mega.sdk.MegaSync
import nz.mega.sdk.MegaSync.SyncType
import nz.mega.sdk.MegaSyncList
import nz.mega.sdk.MegaSyncStall
import nz.mega.sdk.MegaSyncStats
import nz.mega.sdk.StalledIssuesReceiver
import timber.log.Timber
import javax.inject.Inject
import kotlin.coroutines.resume

/**
 * Gateway implementation to access Sync API
 */
internal class SyncGatewayImpl @Inject constructor(
    @MegaApi private val megaApiLazy: dagger.Lazy<MegaApiAndroid>,
    @ApplicationScope private val appScope: CoroutineScope,
    private val syncErrorMapper: SyncErrorMapper,
) : SyncGateway {

    private val megaApi: MegaApiAndroid
        get() = megaApiLazy.get()

    override val syncUpdate = callbackFlow {
        val listener = OptionalMegaListenerInterface(
            onSyncDeleted = {
                trySend(MegaSyncListenerEvent.OnSyncDeleted(it))
            },
            onSyncStatsUpdated = {
                trySend(MegaSyncListenerEvent.OnSyncStatsUpdated(it))
            },
            onSyncStateChanged = {
                trySend(MegaSyncListenerEvent.OnSyncStateChanged(it))
            }
        )
        megaApi.addListener(listener)
        awaitClose {
            megaApi.removeListener(listener)
        }
    }.shareIn(
        appScope,
        SharingStarted.WhileSubscribed()
    )

    override suspend fun syncFolderPair(
        syncType: SyncType,
        name: String?,
        localPath: String,
        remoteFolderId: Long,
    ): Long? =
        suspendCancellableCoroutine { continuation ->
            val requestListener = OptionalMegaRequestListenerInterface(
                onRequestFinish = { request: MegaRequest, error: MegaError ->
                    if (error.errorCode == MegaError.API_OK) {
                        continuation.resumeWith(Result.success(request.parentHandle))
                    } else {
                        val syncError = syncErrorMapper(error.syncError)
                        // The SDK also returns API_EACCESS for other reasons, such as a cloud folder
                        // in the Rubbish bin, and only those come with a sync error.
                        val isBackupNameTaken = syncType == SyncType.TYPE_BACKUP
                                && error.errorCode == MegaError.API_EACCESS
                                && syncError == SyncError.NO_SYNC_ERROR
                        val exception = if (isBackupNameTaken) {
                            BackupAlreadyExistsException()
                        } else {
                            MegaSyncException(
                                errorCode = error.errorCode,
                                errorString = error.errorString,
                                syncError = syncError,
                            )
                        }
                        continuation.resumeWith(Result.failure(exception))
                    }
                }
            )
            megaApi.syncFolder(
                syncType,
                localPath,
                name,
                remoteFolderId,
                null,
                requestListener
            )
        }

    override suspend fun getFolderPairs(): MegaSyncList =
        megaApi.syncs

    override suspend fun removeFolderPair(folderPairId: Long) {
        megaApi.removeSync(folderPairId)
    }

    override fun monitorOnSyncDeleted(): Flow<MegaSync> =
        syncUpdate
            .filterIsInstance<MegaSyncListenerEvent.OnSyncDeleted>()
            .map { it.sync }

    override fun monitorOnSyncStatsUpdated(): Flow<MegaSyncStats> =
        syncUpdate
            .filterIsInstance<MegaSyncListenerEvent.OnSyncStatsUpdated>()
            .map { it.syncStats }

    override fun monitorOnSyncStateChanged(): Flow<MegaSync> =
        syncUpdate
            .filterIsInstance<MegaSyncListenerEvent.OnSyncStateChanged>()
            .map { it.sync }

    override fun resumeSync(folderPairId: Long) {
        megaApi.resumeSync(folderPairId)
    }

    override fun pauseSync(folderPairId: Long) {
        Timber.d("Pausing sync for folderPairId: $folderPairId")
        megaApi.pauseSync(folderPairId)
    }

    override fun rescanSync(folderPairId: Long, reFingerprint: Boolean) {
        Timber.d("Rescanning sync $folderPairId, reFingerprint: $reFingerprint")
        megaApi.rescanSync(folderPairId, reFingerprint)
    }

    override suspend fun getSyncStalledIssues(): List<MegaSyncStall>? {
        return if (megaApi.isSyncStalled) {
            suspendCancellableCoroutine { continuation ->
                val stalledIssuesListener = StalledIssuesReceiver { megaSyncStallList ->
                    continuation.resume(megaSyncStallList)
                }
                megaApi.requestMegaSyncStallList(stalledIssuesListener)
            }
        } else {
            null
        }
    }

    override fun isSyncStalled(): Boolean = megaApi.isSyncStalled

    override suspend fun isNodeSyncableWithError(megaNode: MegaNode): MegaError =
        megaApi.isNodeSyncableWithError(megaNode)


    override suspend fun changeSyncLocalRoot(
        syncBackupId: Long,
        newLocalSyncRootUri: String,
    ): Long? =
        suspendCancellableCoroutine { continuation ->
            val requestListener = OptionalMegaRequestListenerInterface(
                onRequestFinish = { request: MegaRequest, error: MegaError ->
                    when (error.errorCode) {
                        MegaError.API_OK -> {
                            continuation.resumeWith(Result.success(request.parentHandle))
                        }

                        else -> {
                            continuation.resumeWith(Result.success(null))
                        }
                    }
                }
            )
            megaApi.changeSyncLocalRoot(
                syncBackupId,
                newLocalSyncRootUri,
                requestListener
            )
        }
}
