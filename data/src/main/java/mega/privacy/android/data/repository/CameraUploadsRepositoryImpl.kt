package mega.privacy.android.data.repository

import android.content.Context
import android.os.Build
import androidx.work.WorkInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import mega.privacy.android.data.R
import mega.privacy.android.data.extensions.failWithError
import mega.privacy.android.data.extensions.getRequestListener
import mega.privacy.android.data.gateway.AppEventGateway
import mega.privacy.android.data.gateway.CameraUploadsMediaGateway
import mega.privacy.android.data.gateway.DeviceGateway
import mega.privacy.android.data.gateway.MegaLocalRoomGateway
import mega.privacy.android.data.gateway.MegaLocalStorageGateway
import mega.privacy.android.data.gateway.CameraUploadsWorkScheduler
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.gateway.preferences.BackgroundWorkRunTimingPreferenceGateway
import mega.privacy.android.data.gateway.preferences.CameraUploadsSettingsPreferenceGateway
import mega.privacy.android.data.listener.OptionalMegaRequestListenerInterface
import mega.privacy.android.data.mapper.MediaStoreFileTypeUriMapper
import mega.privacy.android.data.mapper.VideoQualityIntMapper
import mega.privacy.android.data.mapper.VideoQualityMapper
import mega.privacy.android.data.mapper.camerauploads.BackupStateIntMapper
import mega.privacy.android.data.mapper.camerauploads.BackupStateMapper
import mega.privacy.android.data.mapper.camerauploads.CameraUploadsCopyInProgressTransferMapper
import mega.privacy.android.data.mapper.camerauploads.CameraUploadsHandlesMapper
import mega.privacy.android.data.mapper.camerauploads.CameraUploadsStatusInfoMapper
import mega.privacy.android.data.mapper.camerauploads.HeartbeatStatusIntMapper
import mega.privacy.android.data.mapper.camerauploads.UploadOptionIntMapper
import mega.privacy.android.data.mapper.camerauploads.UploadOptionMapper
import mega.privacy.android.data.mapper.transfer.InProgressTransferMapper
import mega.privacy.android.domain.entity.BackupState
import mega.privacy.android.domain.entity.CameraUploadsFolderDestinationUpdate
import mega.privacy.android.domain.entity.CameraUploadsRecordType
import mega.privacy.android.domain.entity.MediaStoreFileType
import mega.privacy.android.domain.entity.VideoQuality
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.entity.backup.Backup
import mega.privacy.android.domain.entity.backup.BackupRemovalStatus
import mega.privacy.android.domain.entity.camerauploads.CameraUploadFolderType
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsMedia
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsRecord
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsRecordUploadStatus
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsSettingsAction
import mega.privacy.android.domain.entity.camerauploads.HeartbeatStatus
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.settings.camerauploads.UploadOption
import mega.privacy.android.domain.entity.transfer.InProgressTransfer
import mega.privacy.android.domain.entity.transfer.Transfer
import mega.privacy.android.domain.entity.transfer.TransferType
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.CameraUploadsRepository
import nz.mega.sdk.MegaApiJava
import nz.mega.sdk.MegaError
import nz.mega.sdk.MegaRequest
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.Continuation
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * Implementation of [CameraUploadsRepository]
 */
@Singleton
internal class CameraUploadsRepositoryImpl @Inject constructor(
    private val localStorageGateway: MegaLocalStorageGateway,
    private val megaApiGateway: MegaApiGateway,
    private val cameraUploadsMediaGateway: CameraUploadsMediaGateway,
    private val heartbeatStatusIntMapper: HeartbeatStatusIntMapper,
    private val mediaStoreFileTypeUriMapper: MediaStoreFileTypeUriMapper,
    private val appEventGateway: AppEventGateway,
    private val cameraUploadsWorkScheduler: CameraUploadsWorkScheduler,
    private val videoQualityIntMapper: VideoQualityIntMapper,
    private val videoQualityMapper: VideoQualityMapper,
    private val backupStateMapper: BackupStateMapper,
    private val backupStateIntMapper: BackupStateIntMapper,
    private val cameraUploadsHandlesMapper: CameraUploadsHandlesMapper,
    private val uploadOptionMapper: UploadOptionMapper,
    private val uploadOptionIntMapper: UploadOptionIntMapper,
    private val deviceGateway: DeviceGateway,
    private val megaLocalRoomGateway: MegaLocalRoomGateway,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @ApplicationContext private val context: Context,
    private val cameraUploadsSettingsPreferenceGateway: CameraUploadsSettingsPreferenceGateway,
    private val cameraUploadsStatusInfoMapper: CameraUploadsStatusInfoMapper,
    private val inProgressTransferMapper: InProgressTransferMapper,
    private val cameraUploadsCopyInProgressTransferMapper: CameraUploadsCopyInProgressTransferMapper,
    private val backgroundWorkRunTimingPreferenceGateway: BackgroundWorkRunTimingPreferenceGateway,
) : CameraUploadsRepository {

    /**
     * To store in progress Camera Uploads transfers in memory instead of in database
     */
    private val cameraUploadsInProgressTransfersFlow =
        MutableStateFlow<Map<Long, InProgressTransfer>>(emptyMap())

    override fun getInvalidHandle(): Long = megaApiGateway.getInvalidHandle()

    override fun getInvalidBackupType(): Int = megaApiGateway.getInvalidBackupType()

    override suspend fun getPrimarySyncHandle(): Long? = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.getCameraUploadsHandle()
    }

    override suspend fun getSecondarySyncHandle(): Long? = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.getMediaUploadsHandle()
    }

    override suspend fun setPrimarySyncHandle(primaryHandle: Long) = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.setCameraUploadsHandle(primaryHandle)
    }

    override suspend fun setSecondarySyncHandle(secondaryHandle: Long) = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.setMediaUploadsHandle(secondaryHandle)
    }

    override suspend fun isCameraUploadsByWifi() = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.isUploadByWifi()
    }

    override suspend fun setCameraUploadsByWifi(wifiOnly: Boolean) {
        cameraUploadsSettingsPreferenceGateway.setUploadsByWifi(wifiOnly)
    }

    override suspend fun getUploadOption() = withContext(ioDispatcher) {
        uploadOptionMapper(cameraUploadsSettingsPreferenceGateway.getFileUploadOption())
    }

    override suspend fun setUploadOption(uploadOption: UploadOption) = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.setFileUploadOption(
            uploadOptionIntMapper(
                uploadOption
            )
        )
    }

    override suspend fun doPreferencesExist(): Boolean = withContext(ioDispatcher) {
        localStorageGateway.doPreferencesExist()
    }

    override suspend fun doesSyncEnabledExist(): Boolean = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.isCameraUploadsEnabled() != null
    }

    override suspend fun isCameraUploadsEnabled(): Boolean? = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.isCameraUploadsEnabled()
    }

    override suspend fun setCameraUploadsEnabled(enable: Boolean) = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.setCameraUploadsEnabled(enable)
    }

    override suspend fun getPrimaryFolderLocalPath(): String? = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.getCameraUploadsLocalPath()
    }

    override suspend fun setPrimaryFolderLocalPath(localPath: String) = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.setCameraUploadsLocalPath(localPath)
    }

    override suspend fun setSecondaryFolderLocalPath(localPath: String) =
        withContext(ioDispatcher) {
            cameraUploadsSettingsPreferenceGateway.setMediaUploadsLocalPath(localPath)
        }

    override suspend fun setSecondaryEnabled(secondaryCameraUpload: Boolean) =
        withContext(ioDispatcher) {
            cameraUploadsSettingsPreferenceGateway.setMediaUploadsEnabled(secondaryCameraUpload)
        }

    override suspend fun getSecondaryFolderLocalPath() = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.getMediaUploadsLocalPath()
    }

    override suspend fun areLocationTagsEnabled(): Boolean? = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.areLocationTagsEnabled()
    }

    override suspend fun setLocationTagsEnabled(enable: Boolean) = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.setLocationTagsEnabled(enable)
    }

    override suspend fun getUploadVideoQuality(): VideoQuality? = withContext(ioDispatcher) {
        videoQualityMapper(cameraUploadsSettingsPreferenceGateway.getUploadVideoQuality())
    }

    override suspend fun setUploadVideoQuality(videoQuality: VideoQuality) =
        withContext(ioDispatcher) {
            cameraUploadsSettingsPreferenceGateway.setUploadVideoQuality(
                videoQualityIntMapper(
                    videoQuality
                )
            )
        }

    override suspend fun areUploadFileNamesKept(): Boolean? = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.areUploadFileNamesKept()
    }

    override suspend fun setUploadFileNamesKept(keepFileNames: Boolean) =
        withContext(ioDispatcher) {
            cameraUploadsSettingsPreferenceGateway.setUploadFileNamesKept(keepFileNames)
        }

    override suspend fun isMediaUploadsEnabled() = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.isMediaUploadsEnabled()
    }

    @Deprecated(
        "Replace with data flow after refactoring of CameraUploadsPreferencesActivity ",
        replaceWith = ReplaceWith("BroadcastCameraUploadFolderIconUpdateUseCase")
    )
    override suspend fun sendUpdateFolderDestinationBroadcast(
        nodeHandle: Long,
        isSecondary: Boolean,
    ) = withContext(ioDispatcher) {
        appEventGateway.broadcastCameraUploadsFolderDestination(
            CameraUploadsFolderDestinationUpdate(
                nodeHandle = nodeHandle,
                cameraUploadFolderType = if (isSecondary) {
                    CameraUploadFolderType.Secondary
                } else {
                    CameraUploadFolderType.Primary
                }
            )
        )
    }

    override suspend fun getMediaList(
        mediaStoreFileType: MediaStoreFileType,
        selectionQuery: String?,
    ): List<CameraUploadsMedia> = withContext(ioDispatcher) {
        val queue = cameraUploadsMediaGateway.getMediaList(
            mediaStoreFileTypeUriMapper(mediaStoreFileType),
            selectionQuery
        )
        Timber.d("$mediaStoreFileType count from media store database: ${queue.size}")
        queue
    }

    override suspend fun isChargingRequiredForVideoCompression() = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.isChargingRequiredForVideoCompression()
    }

    override suspend fun setChargingRequiredForVideoCompression(chargingRequired: Boolean) =
        withContext(ioDispatcher) {
            cameraUploadsSettingsPreferenceGateway.setChargingRequiredForVideoCompression(
                chargingRequired
            )
        }

    override suspend fun getVideoCompressionSizeLimit() = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.getVideoCompressionSizeLimit()
    }

    override suspend fun setVideoCompressionSizeLimit(size: Int) = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.setVideoCompressionSizeLimit(size)
    }

    override suspend fun setupPrimaryFolder(primaryHandle: Long) = withContext(ioDispatcher) {
        suspendCancellableCoroutine { continuation ->
            val listener = OptionalMegaRequestListenerInterface(
                onRequestFinish = onSetupFolderRequestFinish(
                    continuation,
                    false,
                )
            )
            megaApiGateway.setCameraUploadsFolders(
                primaryHandle,
                getInvalidHandle(),
                listener
            )
        }
    }

    override suspend fun setupSecondaryFolder(secondaryHandle: Long) = withContext(ioDispatcher) {
        suspendCancellableCoroutine { continuation ->
            val listener = OptionalMegaRequestListenerInterface(
                onRequestFinish = onSetupFolderRequestFinish(
                    continuation,
                    true,
                )
            )
            megaApiGateway.setCameraUploadsFolders(
                getInvalidHandle(),
                secondaryHandle,
                listener
            )
        }
    }

    private fun onSetupFolderRequestFinish(
        continuation: Continuation<Long>,
        isSecondary: Boolean,
    ) = { request: MegaRequest, error: MegaError ->
        if (error.errorCode == MegaError.API_OK) {
            continuation.resumeWith(
                Result.success(
                    if (!isSecondary) request.nodeHandle else request.parentHandle
                )
            )
        } else {
            continuation.failWithError(error, "onSetupFolderRequestFinish")
        }
    }

    override suspend fun getCameraUploadsSyncHandles() = withContext(ioDispatcher) {
        val request = suspendCancellableCoroutine { continuation ->
            val listener = OptionalMegaRequestListenerInterface(
                onRequestFinish = { request: MegaRequest, error: MegaError ->
                    when (error.errorCode) {
                        MegaError.API_OK -> {
                            // camera upload handles can be retrieved
                            continuation.resumeWith(Result.success(request))
                        }

                        MegaError.API_ENOENT -> {
                            // camera upload handles do not exist
                            continuation.resumeWith(Result.success(null))
                        }

                        else -> {
                            continuation.failWithError(error, "getCameraUploadsSyncHandles")
                        }
                    }
                }
            )
            megaApiGateway.getUserAttribute(
                MegaApiJava.USER_ATTR_CAMERA_UPLOADS_FOLDER,
                listener
            )
        }
        return@withContext request?.let { megaRequest ->
            var primaryHandle = getInvalidHandle()
            var secondaryHandle = getInvalidHandle()
            cameraUploadsHandlesMapper(megaRequest.megaStringMap).let { handles ->
                handles.first?.let { primaryHandle = convertBase64ToHandle(it) }
                handles.second?.let { secondaryHandle = convertBase64ToHandle(it) }
            }
            return@let Pair(primaryHandle, secondaryHandle)
        }
    }

    override suspend fun convertBase64ToHandle(base64: String): Long = withContext(ioDispatcher) {
        megaApiGateway.base64ToHandle(base64)
    }

    override fun monitorCameraUploadsFolderDestination(): Flow<CameraUploadsFolderDestinationUpdate> =
        appEventGateway.monitorCameraUploadsFolderDestination()

    override suspend fun broadcastCameraUploadsFolderDestination(data: CameraUploadsFolderDestinationUpdate) =
        appEventGateway.broadcastCameraUploadsFolderDestination(data)

    override suspend fun renameNode(nodeHandle: Long, newName: String): Unit =
        withContext(ioDispatcher) {
            val node = megaApiGateway.getMegaNodeByHandle(nodeHandle)
            node?.let {
                suspendCancellableCoroutine { continuation ->
                    val listener =
                        continuation.getRequestListener("renameNode") { return@getRequestListener }
                    megaApiGateway.renameNode(it, newName, listener)
                }
            }
        }

    override suspend fun startCameraUploads() = withContext(ioDispatcher) {
        if (cameraUploadsWorkScheduler.startCameraUploads()) {
            recordRunTiming {
                recordScheduled(
                    kind = BackgroundWorkKind.CameraUploads,
                    firstRunDelay = Duration.ZERO,
                    interval = CAMERA_UPLOADS_INTERVAL,
                )
            }
        }
    }

    override suspend fun stopCameraUploads() = withContext(ioDispatcher) {
        cameraUploadsWorkScheduler.stopCameraUploads()
        recordRunTiming { recordCancelled(BackgroundWorkKind.CameraUploads) }
    }

    override suspend fun scheduleCameraUploads() = withContext(ioDispatcher) {
        // Each run ends with this call, but only a new request moves the due time of the next run.
        if (cameraUploadsWorkScheduler.scheduleCameraUploads()) {
            recordRunTiming {
                recordScheduled(
                    kind = BackgroundWorkKind.CameraUploads,
                    firstRunDelay = CAMERA_UPLOADS_PERIODIC_FIRST_RUN_DELAY,
                    interval = CAMERA_UPLOADS_INTERVAL,
                )
            }
        }
    }

    override suspend fun stopCameraUploadsAndBackupHeartbeat() = withContext(ioDispatcher) {
        cameraUploadsWorkScheduler.cancelCameraUploadsAndHeartbeatWorkRequest()
        recordRunTiming { recordCancelled(BackgroundWorkKind.CameraUploads) }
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
            Timber.w(e, "Camera uploads run timing was not recorded")
        }
    }

    override suspend fun listenToNewMedia(forceEnqueue: Boolean) = withContext(ioDispatcher) {
        cameraUploadsWorkScheduler.enqueueNewMediaWorkerRequest(forceEnqueue)
    }

    override suspend fun getCuBackUpId() = withContext(ioDispatcher) {
        megaLocalRoomGateway.getCuBackUpId()
    }

    override suspend fun getMuBackUpId() = withContext(ioDispatcher) {
        megaLocalRoomGateway.getMuBackUpId()
    }

    override suspend fun sendBackupHeartbeat(
        backupId: Long,
        heartbeatStatus: HeartbeatStatus,
        ups: Int,
        downs: Int,
        ts: Long,
        lastNode: Long,
    ) = withContext(ioDispatcher) {
        Timber.d("Sending BackupHeartBeat $backupId, $heartbeatStatus")
        suspendCancellableCoroutine { continuation ->
            val listener = continuation.getRequestListener("sendBackupHeartbeat") { }
            megaApiGateway.sendBackupHeartbeat(
                backupId = backupId,
                status = heartbeatStatus.value,
                progress = heartbeatStatusIntMapper(heartbeatStatus),
                ups = ups,
                downs = downs,
                ts = ts,
                lastNode = lastNode,
                listener = listener,
            )
        }
    }

    override suspend fun sendBackupHeartbeatSync(
        backupId: Long,
        progress: Int,
        ups: Int,
        downs: Int,
        timeStamp: Long,
        lastNode: Long,
    ) = withContext(ioDispatcher) {
        suspendCancellableCoroutine { continuation ->
            Timber.d("Sending backup Heartbeat for $backupId")
            val listener = continuation.getRequestListener("sendBackupHeartbeatSync") { }
            megaApiGateway.sendBackupHeartbeat(
                backupId = backupId,
                status = HeartbeatStatus.SYNCING.value,
                progress = progress,
                ups = ups,
                downs = downs,
                ts = timeStamp,
                lastNode = lastNode,
                listener = listener
            )
        }
    }

    override suspend fun getCuBackUp() = withContext(ioDispatcher) {
        megaLocalRoomGateway.getCuBackUp()
    }

    override suspend fun getMuBackUp() = withContext(ioDispatcher) {
        megaLocalRoomGateway.getMuBackUp()
    }

    override suspend fun getBackupById(id: Long) = withContext(ioDispatcher) {
        megaLocalRoomGateway.getBackupById(id)
    }

    override suspend fun updateRemoteBackupState(
        backupId: Long,
        backupState: BackupState,
    ) = withContext(ioDispatcher) {
        suspendCancellableCoroutine { continuation ->
            val listener = continuation.getRequestListener("updateRemoteBackupState") {
                // Return the Backup State, represented as getAccess() in the SDK
                backupStateMapper(it.access).apply {
                    Timber.d("Remote backup state updated for backupId: $backupId to $this")
                }
            }
            // Any values that should not be changed should be marked as null, -1 or -1L
            megaApiGateway.updateBackup(
                backupId = backupId,
                backupType = getInvalidBackupType(),
                targetNode = TARGET_NODE_NO_CHANGE,
                localFolder = null,
                backupName = null,
                state = backupStateIntMapper(backupState),
                subState = SUB_STATE_NO_CHANGE,
                listener = listener,
            )
        }
    }

    override suspend fun updateLocalBackup(backup: Backup) = withContext(ioDispatcher) {
        megaLocalRoomGateway.updateBackup(backup)
    }

    override suspend fun setCoordinates(nodeId: NodeId, latitude: Double, longitude: Double) =
        withContext(ioDispatcher) {
            suspendCancellableCoroutine { continuation ->
                val listener = continuation.getRequestListener("setCoordinates") {
                    return@getRequestListener
                }
                megaApiGateway.setCoordinates(nodeId, latitude, longitude, listener)
            }
        }

    override suspend fun getBackupFolderId(cameraUploadFolderType: CameraUploadFolderType): Long? =
        withContext(ioDispatcher) {
            if (cameraUploadFolderType == CameraUploadFolderType.Primary) {
                megaLocalRoomGateway.getCuBackUpId()
            } else {
                megaLocalRoomGateway.getMuBackUpId()
            }
        }

    override suspend fun removeBackupFolder(backupId: Long) = withContext(ioDispatcher) {
        suspendCancellableCoroutine { continuation ->
            val listener = OptionalMegaRequestListenerInterface(
                onRequestFinish = { request: MegaRequest, error: MegaError ->
                    continuation.resumeWith(
                        Result.success(
                            BackupRemovalStatus(
                                backupId = request.parentHandle,
                                isOutdated = error.errorCode != SUCCESS_RESPONSE
                            ),
                        ),
                    )
                },
            )
            megaApiGateway.removeBackup(backupId, listener)
        }
    }

    override suspend fun deleteBackupById(backupId: Long) = withContext(ioDispatcher) {
        megaLocalRoomGateway.deleteBackupById(backupId)
    }

    override suspend fun setBackupAsOutdated(backupId: Long) = withContext(ioDispatcher) {
        megaLocalRoomGateway.setBackupAsOutdated(backupId)
    }

    override fun monitorCameraUploadsStatusInfo() =
        cameraUploadsWorkScheduler.monitorCameraUploadsStatusInfo().mapNotNull { workInfoList ->
            with(workInfoList.first()) {
                cameraUploadsStatusInfoMapper(
                    progress = progress,
                    state = state,
                    stopReason = if (deviceGateway.getSdkVersionInt() >= Build.VERSION_CODES.S) stopReason
                    else WorkInfo.STOP_REASON_UNKNOWN
                )
            }
        }.catch {
            Timber.e(it)
        }.flowOn(ioDispatcher)

    override fun monitorCameraUploadsSettingsActions() =
        appEventGateway.monitorCameraUploadsSettingsActions()

    override suspend fun broadCastCameraUploadSettingsActions(action: CameraUploadsSettingsAction) =
        appEventGateway.broadCastCameraUploadSettingsActions(action)

    override fun getCameraUploadsName() = context.getString(R.string.section_photo_sync)

    override fun getMediaUploadsName() = context.getString(R.string.section_secondary_media_uploads)

    override fun getMediaSelectionQuery(parentPath: String): String =
        cameraUploadsMediaGateway.getMediaSelectionQuery(parentPath)

    override suspend fun insertOrUpdateCameraUploadsRecords(records: List<CameraUploadsRecord>) =
        withContext(ioDispatcher) {
            megaLocalRoomGateway.insertOrUpdateCameraUploadsRecords(records)
        }

    override suspend fun getAllCameraUploadsRecords() =
        withContext(ioDispatcher) {
            megaLocalRoomGateway.getAllCameraUploadsRecords()
        }

    override suspend fun getCameraUploadsRecordsBy(
        uploadStatus: List<CameraUploadsRecordUploadStatus>,
        types: List<CameraUploadsRecordType>,
        folderTypes: List<CameraUploadFolderType>,
    ) = withContext(ioDispatcher) {
        megaLocalRoomGateway
            .getCameraUploadsRecordsBy(uploadStatus, types, folderTypes)
    }

    override suspend fun setRecordUploadStatus(
        mediaId: Long,
        timestamp: Long,
        folderType: CameraUploadFolderType,
        uploadStatus: CameraUploadsRecordUploadStatus,
    ) = withContext(ioDispatcher) {
        megaLocalRoomGateway.updateCameraUploadsRecordUploadStatus(
            mediaId,
            timestamp,
            folderType,
            uploadStatus,
        )
    }

    override suspend fun setRecordGeneratedFingerprint(
        mediaId: Long,
        timestamp: Long,
        folderType: CameraUploadFolderType,
        generatedFingerprint: String,
    ) = withContext(ioDispatcher) {
        megaLocalRoomGateway.setCameraUploadsRecordGeneratedFingerprint(
            mediaId,
            timestamp,
            folderType,
            generatedFingerprint,
        )
    }

    override suspend fun clearRecords(
        folderTypes: List<CameraUploadFolderType>,
    ) = withContext(ioDispatcher) {
        megaLocalRoomGateway.deleteCameraUploadsRecords(folderTypes)
    }

    override fun monitorIsChargingRequiredToUploadContent(): Flow<Boolean?> =
        cameraUploadsSettingsPreferenceGateway.monitorIsChargingRequiredToUploadContent()
            .flowOn(ioDispatcher)

    override suspend fun isChargingRequiredToUploadContent() = withContext(ioDispatcher) {
        cameraUploadsSettingsPreferenceGateway.isChargingRequiredToUploadContent()
    }

    override suspend fun setChargingRequiredToUploadContent(chargingRequired: Boolean) =
        withContext(ioDispatcher) {
            cameraUploadsSettingsPreferenceGateway.setChargingRequiredToUploadContent(
                chargingRequired
            )
        }

    override suspend fun updateCameraUploadsInProgressTransfers(transfers: List<Transfer>) {
        withContext(ioDispatcher) {
            transfers
                .filter { it.transferType == TransferType.CU_UPLOAD }
                .associate { originalTransfer ->
                    val mappedTransfer = inProgressTransferMapper(originalTransfer)
                    mappedTransfer.uniqueId to mappedTransfer
                }
                .takeIf { it.isNotEmpty() }?.let { newInProgressTransfers ->
                    cameraUploadsInProgressTransfersFlow.update { inProgressTransfers ->
                        inProgressTransfers + newInProgressTransfers
                    }
                }
        }
    }

    override fun monitorCameraUploadsInProgressTransfers() = cameraUploadsInProgressTransfersFlow


    override suspend fun removeCameraUploadsInProgressTransfers(uniqueIds: Set<Long>) =
        withContext(ioDispatcher) {
            if (uniqueIds.isEmpty()) return@withContext
            cameraUploadsInProgressTransfersFlow.update { inProgressTransfers ->
                inProgressTransfers.filterKeys { it !in uniqueIds }
            }
        }

    override suspend fun addCameraUploadsCopyInProgressTransfer(record: CameraUploadsRecord) =
        withContext(ioDispatcher) {
            val copyTransfer = cameraUploadsCopyInProgressTransferMapper(record)
            cameraUploadsInProgressTransfersFlow.update { inProgressTransfers ->
                inProgressTransfers + (copyTransfer.uniqueId to copyTransfer)
            }
        }

    override suspend fun removeCameraUploadsCopyInProgressTransfer(record: CameraUploadsRecord) =
        removeCameraUploadsInProgressTransfers(
            setOf(cameraUploadsCopyInProgressTransferMapper(record).uniqueId)
        )

    override suspend fun clearCameraUploadsInProgressTransfers() = withContext(ioDispatcher) {
        cameraUploadsInProgressTransfersFlow.value = emptyMap()
    }

    override val monitorCameraUploadsEnabled: Flow<Boolean?> =
        cameraUploadsSettingsPreferenceGateway
            .monitorCameraUploadsEnabled
            .flowOn(ioDispatcher)

    private companion object {
        private val CAMERA_UPLOADS_INTERVAL = 60.minutes

        // The first run of a new periodic request is due after the initial delay plus the
        // interval minus the flex: 60 + (60 - 5) minutes.
        private val CAMERA_UPLOADS_PERIODIC_FIRST_RUN_DELAY = 115.minutes
        private const val SUB_STATE_NO_CHANGE = -1
        private const val TARGET_NODE_NO_CHANGE = -1L
        private const val SUCCESS_RESPONSE = 0
    }
}
