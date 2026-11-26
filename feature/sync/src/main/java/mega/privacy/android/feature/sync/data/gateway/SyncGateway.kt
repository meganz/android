package mega.privacy.android.feature.sync.data.gateway

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.feature.sync.data.model.MegaSyncListenerEvent
import nz.mega.sdk.MegaError
import nz.mega.sdk.MegaNode
import nz.mega.sdk.MegaSync
import nz.mega.sdk.MegaSync.SyncType
import nz.mega.sdk.MegaSyncList
import nz.mega.sdk.MegaSyncStall
import nz.mega.sdk.MegaSyncStats

/**
 * Gateway for accessing Sync portion of Mega API
 */
internal interface SyncGateway {

    /**
     * Flow that emits events when syncs are created, deleted, paused, resumed, etc.
     */
    val syncUpdate: Flow<MegaSyncListenerEvent>

    /**
     * Creates a new folder pair between localPath and MEGA folder
     *
     * @param syncType Sync type of the folder pair
     * @param name Name of the folder pair
     * @param localPath Local path on the device
     * @param remoteFolderId MEGA folder handle
     * @return The backup ID of the new folder pair
     * @throws mega.privacy.android.feature.sync.domain.exception.BackupAlreadyExistsException if a backup with the same name already exists
     * @throws mega.privacy.android.domain.exception.MegaSyncException with the reason if the SDK refuses the folder pair
     */
    suspend fun syncFolderPair(
        syncType: SyncType,
        name: String?,
        localPath: String,
        remoteFolderId: Long,
    ): Long?

    /**
     * Returns all folder pairs
     */
    suspend fun getFolderPairs(): MegaSyncList

    /**
     * Remove folder pair (a sync)
     *
     * @param folderPairId
     */
    suspend fun removeFolderPair(folderPairId: Long)

    /**
     * Monitor changes to MegaSync objects
     *
     */
    fun monitorOnSyncDeleted(): Flow<MegaSync>

    fun monitorOnSyncStatsUpdated(): Flow<MegaSyncStats>

    fun monitorOnSyncStateChanged(): Flow<MegaSync>

    /**
     * Resume sync
     *
     * @param folderPairId - id of the folder pair to resume
     */
    fun resumeSync(folderPairId: Long)

    /**
     * Pause sync
     *
     * @param folderPairId - id of the folder pair to pause
     */
    fun pauseSync(folderPairId: Long)

    /**
     * Force the sync to re-read its filters and walk its local root again.
     *
     * @param folderPairId - id of the folder pair to rescan. Passing MegaApiJava.INVALID_HANDLE
     * (-1) makes the SDK rescan every sync, so callers must pass a resolved id.
     * @param reFingerprint - whether local files are fingerprinted again, which catches content
     * changes that mtime alone does not reveal
     */
    fun rescanSync(folderPairId: Long, reFingerprint: Boolean)

    /**
     * Get sync stalled issues
     */
    suspend fun getSyncStalledIssues(): List<MegaSyncStall>?

    /** The SDK's sync stall or name-conflict flag; a lock-free read. */
    fun isSyncStalled(): Boolean

    suspend fun isNodeSyncableWithError(megaNode: MegaNode): MegaError

    /**
     * Change the local path that is being used as root for a sync.
     *
     * @param syncBackupId - id of the folder pair to change
     * @param newLocalSyncRootUri - new local uri to be used as root for the sync
     */
    suspend fun changeSyncLocalRoot(
        syncBackupId: Long,
        newLocalSyncRootUri: String,
    ): Long?
}
