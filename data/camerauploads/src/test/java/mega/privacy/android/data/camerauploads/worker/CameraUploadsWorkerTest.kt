package mega.privacy.android.data.camerauploads.worker

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.DefaultWorkerFactory
import androidx.work.ForegroundInfo
import androidx.work.ListenableWorker
import androidx.work.SystemClock
import androidx.work.WorkInfo.Companion.STOP_REASON_TIMEOUT
import androidx.work.WorkerParameters
import androidx.work.impl.WorkDatabase
import androidx.work.impl.utils.WorkForegroundUpdater
import androidx.work.impl.utils.WorkProgressUpdater
import androidx.work.impl.utils.taskexecutor.WorkManagerTaskExecutor
import androidx.work.workDataOf
import com.google.common.truth.Truth.assertThat
import com.google.common.util.concurrent.Futures
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.yield
import mega.privacy.android.data.R
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.ARE_UPLOADS_PAUSED
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.CHECK_FILE_UPLOAD
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.COMPRESSION_ERROR
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.COMPRESSION_PROGRESS
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.COMPRESSION_SUCCESS
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.CONFLICT_BACKUP_NAME
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.CONFLICT_FOLDER_NAME
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.CONFLICT_IS_LOCAL
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.CURRENT_FILE_INDEX
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.CURRENT_PROGRESS
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.FINISHED
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.FINISHED_REASON
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.FOLDER_CONFLICT_WITH_SYNC_OR_BACKUP
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.FOLDER_TYPE
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.FOLDER_UNAVAILABLE
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.OUT_OF_SPACE
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.PROGRESS
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.START
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.STATUS_INFO
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.TOTAL_COUNT
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.TOTAL_TO_UPLOAD
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.TOTAL_UPLOADED
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.TOTAL_UPLOADED_BYTES
import mega.privacy.android.data.constant.CameraUploadsWorkerStatusConstant.TOTAL_UPLOAD_BYTES
import mega.privacy.android.data.featuretoggle.DataFeatures
import mega.privacy.android.data.wrapper.CameraUploadsNotificationManagerWrapper
import mega.privacy.android.domain.entity.BackupState
import mega.privacy.android.domain.entity.BatteryInfo
import mega.privacy.android.domain.entity.CameraUploadsRecordType
import mega.privacy.android.domain.entity.VideoQuality
import mega.privacy.android.domain.entity.account.EnableCameraUploadsStatus
import mega.privacy.android.domain.entity.camerauploads.CameraUploadFolderType
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsFinishedReason
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsRecord
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsSettingsAction
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsTransferProgress
import mega.privacy.android.domain.entity.camerauploads.HeartbeatStatus
import mega.privacy.android.domain.entity.node.FolderUsageResult
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.entity.transfer.Transfer
import mega.privacy.android.domain.entity.transfer.TransferEvent
import mega.privacy.android.domain.entity.transfer.TransferType
import mega.privacy.android.domain.exception.NotEnoughStorageException
import mega.privacy.android.domain.exception.QuotaExceededMegaException
import mega.privacy.android.domain.monitoring.CrashReporter
import mega.privacy.android.domain.repository.FileSystemRepository
import mega.privacy.android.domain.repository.TimeSystemRepository
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLateness
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkNetworkConstraint
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunConditions
import mega.privacy.android.domain.entity.environment.AppStandbyBucket
import mega.privacy.android.domain.entity.environment.BackgroundExecutionState
import mega.privacy.android.domain.entity.environment.ProcessExitReason
import mega.privacy.android.domain.usecase.RootNodeExistsUseCase
import mega.privacy.android.domain.usecase.account.IsStorageOverQuotaUseCase
import mega.privacy.android.domain.usecase.backgroundwork.AddBackgroundWorkLatenessEventUseCase
import mega.privacy.android.domain.usecase.backgroundwork.RecordBackgroundWorkRunEndUseCase
import mega.privacy.android.domain.usecase.backgroundwork.RecordBackgroundWorkRunStartUseCase
import mega.privacy.android.domain.usecase.backup.InitializeBackupsUseCase
import mega.privacy.android.domain.usecase.backup.GetSyncOrBackupFolderUsageUseCase
import mega.privacy.android.domain.usecase.camerauploads.AddCameraUploadsCopyInProgressTransferUseCase
import mega.privacy.android.domain.usecase.camerauploads.AreCameraUploadsFoldersInRubbishBinUseCase
import mega.privacy.android.domain.usecase.camerauploads.BroadcastCameraUploadsSettingsActionUseCase
import mega.privacy.android.domain.usecase.camerauploads.CheckEnableCameraUploadsStatusUseCase
import mega.privacy.android.domain.usecase.camerauploads.CheckOrCreateCameraUploadsNodeUseCase
import mega.privacy.android.domain.usecase.camerauploads.CountCameraUploadsLongLatenessUseCase
import mega.privacy.android.domain.usecase.camerauploads.ClearCameraUploadsInProgressTransfersUseCase
import mega.privacy.android.domain.usecase.camerauploads.CreateCameraUploadsTemporaryRootDirectoryUseCase
import mega.privacy.android.domain.usecase.camerauploads.DeleteCameraUploadsTemporaryRootDirectoryUseCase
import mega.privacy.android.domain.usecase.camerauploads.DisableCameraUploadsUseCase
import mega.privacy.android.domain.usecase.camerauploads.DisableMediaUploadsSettingsUseCase
import mega.privacy.android.domain.usecase.camerauploads.DoesCameraUploadsRecordExistsInTargetNodeUseCase
import mega.privacy.android.domain.usecase.camerauploads.EstablishCameraUploadsSyncHandlesUseCase
import mega.privacy.android.domain.usecase.camerauploads.ExtractGpsCoordinatesUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetPendingCameraUploadsRecordsUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetPrimaryFolderPathUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetSecondaryFolderPathUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetUploadFileSizeDifferenceUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetUploadFolderHandleUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetUploadVideoQualityUseCase
import mega.privacy.android.domain.usecase.camerauploads.HandleCUTransferEventsUseCase
import mega.privacy.android.domain.usecase.camerauploads.HandleLocalIpChangeUseCase
import mega.privacy.android.domain.usecase.camerauploads.HasLocalFolderConflictWithSyncUseCase
import mega.privacy.android.domain.usecase.camerauploads.IsCameraUploadsEnabledUseCase
import mega.privacy.android.domain.usecase.camerauploads.IsChargingRequiredUseCase
import mega.privacy.android.domain.usecase.camerauploads.IsMediaUploadsEnabledUseCase
import mega.privacy.android.domain.usecase.camerauploads.IsPrimaryFolderPathValidUseCase
import mega.privacy.android.domain.usecase.camerauploads.IsSecondaryFolderSetUseCase
import mega.privacy.android.domain.usecase.camerauploads.IsWifiNotSatisfiedUseCase
import mega.privacy.android.domain.usecase.camerauploads.MonitorIsChargingRequiredToUploadContentUseCase
import mega.privacy.android.domain.usecase.camerauploads.ProcessCameraUploadsMediaUseCase
import mega.privacy.android.domain.usecase.camerauploads.RemoveCameraUploadsCopyInProgressTransferUseCase
import mega.privacy.android.domain.usecase.camerauploads.RenameCameraUploadsRecordsUseCase
import mega.privacy.android.domain.usecase.camerauploads.SendBackupHeartBeatSyncUseCase
import mega.privacy.android.domain.usecase.camerauploads.SetPrimaryFolderLocalPathUseCase
import mega.privacy.android.domain.usecase.camerauploads.SetSecondaryFolderLocalPathUseCase
import mega.privacy.android.domain.usecase.camerauploads.UpdateCameraUploadsBackupHeartbeatStatusUseCase
import mega.privacy.android.domain.usecase.camerauploads.UpdateCameraUploadsBackupStatesUseCase
import mega.privacy.android.domain.usecase.camerauploads.UploadCameraUploadsRecordsUseCase
import mega.privacy.android.domain.usecase.environment.GetBackgroundExecutionStateUseCase
import mega.privacy.android.domain.usecase.environment.GetBatteryInfoUseCase
import mega.privacy.android.domain.usecase.environment.GetLastProcessExitReasonUseCase
import mega.privacy.android.domain.usecase.environment.MonitorBatteryInfoUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.login.BackgroundFastLoginUseCase
import mega.privacy.android.domain.usecase.network.IsConnectedToInternetUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.node.GetNodeByHandleUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.permisison.HasMediaPermissionUseCase
import mega.privacy.android.domain.usecase.transfers.CancelTransferByTagUseCase
import mega.privacy.android.domain.usecase.transfers.GetTransferByTagUseCase
import mega.privacy.android.domain.usecase.transfers.MonitorTransferEventsUseCase
import mega.privacy.android.domain.usecase.transfers.overquota.BroadcastStorageOverQuotaUseCase
import mega.privacy.android.domain.usecase.transfers.overquota.MonitorStorageOverQuotaUseCase
import mega.privacy.android.domain.usecase.transfers.paused.MonitorPausedTransfersUseCase
import mega.privacy.android.domain.usecase.workers.ScheduleCameraUploadUseCase
import org.junit.After
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import org.junit.jupiter.api.TestInstance
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever
import kotlin.time.Duration.Companion.hours
import org.robolectric.annotation.Config
import java.util.UUID
import java.util.concurrent.Executor

/**
 * Test class of [CameraUploadsWorker]
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@ExperimentalCoroutinesApi
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
internal class CameraUploadsWorkerTest {

    private lateinit var underTest: CameraUploadsWorker

    private lateinit var context: Context
    private lateinit var executor: Executor
    private lateinit var workExecutor: WorkManagerTaskExecutor
    private lateinit var workDatabase: WorkDatabase

    private val isStorageOverQuotaUseCase: IsStorageOverQuotaUseCase = mock()
    private val ioDispatcher = UnconfinedTestDispatcher()
    private val getPrimaryFolderPathUseCase: GetPrimaryFolderPathUseCase = mock()
    private val isPrimaryFolderPathValidUseCase: IsPrimaryFolderPathValidUseCase = mock()
    private val isSecondaryFolderSetUseCase: IsSecondaryFolderSetUseCase = mock()
    private val isMediaUploadsEnabledUseCase: IsMediaUploadsEnabledUseCase = mock()
    private val isCameraUploadsEnabledUseCase: IsCameraUploadsEnabledUseCase = mock()
    private val isWifiNotSatisfiedUseCase: IsWifiNotSatisfiedUseCase = mock()
    private val setPrimaryFolderLocalPathUseCase: SetPrimaryFolderLocalPathUseCase = mock()
    private val setSecondaryFolderLocalPathUseCase: SetSecondaryFolderLocalPathUseCase = mock()
    private val isChargingRequiredUseCase: IsChargingRequiredUseCase = mock()
    private val getUploadFolderHandleUseCase: GetUploadFolderHandleUseCase = mock()
    private val monitorPausedTransfersUseCase: MonitorPausedTransfersUseCase = mock()
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase = mock()
    private val monitorBatteryInfoUseCase: MonitorBatteryInfoUseCase = mock()
    private val monitorIsChargingRequiredToUploadContentUseCase: MonitorIsChargingRequiredToUploadContentUseCase =
        mock()
    private val backgroundFastLoginUseCase: BackgroundFastLoginUseCase = mock()
    private val monitorNodeUpdatesUseCase: MonitorNodeUpdatesUseCase = mock()
    private val handleLocalIpChangeUseCase: HandleLocalIpChangeUseCase = mock()
    private val cancelTransferByTagUseCase: CancelTransferByTagUseCase = mock()
    private val getTransferByTagUseCase: GetTransferByTagUseCase = mock()
    private val checkOrCreateCameraUploadsNodeUseCase: CheckOrCreateCameraUploadsNodeUseCase =
        mock()
    private val establishCameraUploadsSyncHandlesUseCase: EstablishCameraUploadsSyncHandlesUseCase =
        mock()
    private val disableMediaUploadSettingsUseCase: DisableMediaUploadsSettingsUseCase = mock()
    private val createCameraUploadsTemporaryRootDirectoryUseCase: CreateCameraUploadsTemporaryRootDirectoryUseCase =
        mock()
    private val deleteCameraUploadsTemporaryRootDirectoryUseCase: DeleteCameraUploadsTemporaryRootDirectoryUseCase =
        mock()
    private val scheduleCameraUploadUseCase: ScheduleCameraUploadUseCase = mock()

    private val updateCameraUploadsBackupStatesUseCase: UpdateCameraUploadsBackupStatesUseCase =
        mock()
    private val sendBackupHeartBeatSyncUseCase: SendBackupHeartBeatSyncUseCase = mock()
    private val updateCameraUploadsBackupHeartbeatStatusUseCase: UpdateCameraUploadsBackupHeartbeatStatusUseCase =
        mock()
    private val monitorStorageOverQuotaUseCase: MonitorStorageOverQuotaUseCase = mock()
    private val broadcastStorageOverQuotaUseCase: BroadcastStorageOverQuotaUseCase = mock()
    private val cameraUploadsNotificationManagerWrapper: CameraUploadsNotificationManagerWrapper =
        mock()
    private val hasMediaPermissionUseCase: HasMediaPermissionUseCase = mock()
    private val isRootNodeExistsUseCase: RootNodeExistsUseCase = mock()
    private val broadcastCameraUploadsSettingsActionUseCase: BroadcastCameraUploadsSettingsActionUseCase =
        mock()
    private var isConnectedToInternetUseCase: IsConnectedToInternetUseCase = mock()
    private val processCameraUploadsMediaUseCase: ProcessCameraUploadsMediaUseCase = mock()
    private val getPendingCameraUploadsRecordsUseCase: GetPendingCameraUploadsRecordsUseCase =
        mock()
    private val renameCameraUploadsRecordsUseCase: RenameCameraUploadsRecordsUseCase = mock()
    private val doesCameraUploadsRecordExistsInTargetNodeUseCase: DoesCameraUploadsRecordExistsInTargetNodeUseCase =
        mock()
    private val extractGpsCoordinatesUseCase: ExtractGpsCoordinatesUseCase = mock()
    private val uploadCameraUploadsRecordsUseCase: UploadCameraUploadsRecordsUseCase = mock()
    private val fileSystemRepository: FileSystemRepository = mock()
    private val timeSystemRepository: TimeSystemRepository = mock()
    private val initializeBackupsUseCase: InitializeBackupsUseCase = mock()
    private val areCameraUploadsFoldersInRubbishBinUseCase: AreCameraUploadsFoldersInRubbishBinUseCase =
        mock()
    private val getUploadVideoQualityUseCase: GetUploadVideoQualityUseCase = mock()
    private val disableCameraUploadsUseCase: DisableCameraUploadsUseCase = mock()
    private val getUploadFileSizeDifferenceUseCase: GetUploadFileSizeDifferenceUseCase = mock()
    private val loginMutex: Mutex = mock()
    private val crashReporter: CrashReporter = mock()
    private val monitorTransferEventsUseCase: MonitorTransferEventsUseCase = mock()
    private val handleCUTransferEventsUseCase: HandleCUTransferEventsUseCase = mock()
    private val addCameraUploadsCopyInProgressTransferUseCase: AddCameraUploadsCopyInProgressTransferUseCase =
        mock()
    private val removeCameraUploadsCopyInProgressTransferUseCase: RemoveCameraUploadsCopyInProgressTransferUseCase =
        mock()
    private val clearCameraUploadsInProgressTransfersUseCase: ClearCameraUploadsInProgressTransfersUseCase =
        mock()
    private val checkEnableCameraUploadsStatusUseCase =
        mock<CheckEnableCameraUploadsStatusUseCase>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val hasLocalFolderConflictWithSyncUseCase: HasLocalFolderConflictWithSyncUseCase =
        mock()
    private val getSyncOrBackupFolderUsageUseCase: GetSyncOrBackupFolderUsageUseCase =
        mock()
    private val getSecondaryFolderPathUseCase: GetSecondaryFolderPathUseCase = mock()
    private val getNodeByHandleUseCase: GetNodeByHandleUseCase = mock()
    private val recordBackgroundWorkRunStartUseCase: RecordBackgroundWorkRunStartUseCase = mock()
    private val recordBackgroundWorkRunEndUseCase: RecordBackgroundWorkRunEndUseCase = mock()
    private val countCameraUploadsLongLatenessUseCase: CountCameraUploadsLongLatenessUseCase =
        mock()
    private val getBackgroundExecutionStateUseCase: GetBackgroundExecutionStateUseCase = mock()
    private val getLastProcessExitReasonUseCase: GetLastProcessExitReasonUseCase = mock()
    private val getBatteryInfoUseCase: GetBatteryInfoUseCase = mock()
    private val addBackgroundWorkLatenessEventUseCase: AddBackgroundWorkLatenessEventUseCase =
        mock()

    private val foregroundInfo = ForegroundInfo(1, mock())
    private val primaryNodeHandle = 1111L
    private val secondaryNodeHandle = -1L
    private val primaryLocalPath = "primaryPath"
    private val tempPath = "tempPath"
    private val runLateness = BackgroundWorkLateness(
        dueAt = 1_000L,
        lateness = 9.hours,
        reference = 0L,
        isPreviousRunUnfinished = false,
        skipReasons = emptySet(),
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(ioDispatcher)
        context = ApplicationProvider.getApplicationContext()
        // WorkManager completes `setForeground` and `setProgress` on this executor, and the
        // `UnconfinedTestDispatcher` then resumes the worker on the executor thread. A direct
        // executor keeps every worker coroutine on the test thread, so the monitor jobs always run
        // before `processJob`. Otherwise `processJob` can start the media scan before the
        // connectivity monitor stops the worker.
        executor = Executor(Runnable::run)
        workExecutor = WorkManagerTaskExecutor(executor)
        workDatabase = WorkDatabase.create(
            context,
            workExecutor.serialTaskExecutor,
            clock = SystemClock(),
            useTestDatabase = true
        )
        underTest = createWorker()
    }

    private fun createWorker(tags: List<String> = emptyList(), runAttemptCount: Int = 1) =
        Mockito.spy(
            CameraUploadsWorker(
                context = context,
                workerParams = WorkerParameters(
                    UUID.randomUUID(),
                    workDataOf(),
                    tags,
                    WorkerParameters.RuntimeExtras(),
                    runAttemptCount,
                    1,
                    executor,
                    Dispatchers.Unconfined,
                    workExecutor,
                    DefaultWorkerFactory,
                    WorkProgressUpdater(workDatabase, workExecutor),
                    WorkForegroundUpdater(
                        workDatabase,
                        { _, _ -> }, workExecutor
                    )
                ),
                isStorageOverQuotaUseCase = isStorageOverQuotaUseCase,
                getPrimaryFolderPathUseCase = getPrimaryFolderPathUseCase,
                isPrimaryFolderPathValidUseCase = isPrimaryFolderPathValidUseCase,
                isSecondaryFolderSetUseCase = isSecondaryFolderSetUseCase,
                isMediaUploadsEnabledUseCase = isMediaUploadsEnabledUseCase,
                isCameraUploadsEnabledUseCase = isCameraUploadsEnabledUseCase,
                isWifiNotSatisfiedUseCase = isWifiNotSatisfiedUseCase,
                setPrimaryFolderLocalPathUseCase = setPrimaryFolderLocalPathUseCase,
                setSecondaryFolderLocalPathUseCase = setSecondaryFolderLocalPathUseCase,
                isChargingRequiredUseCase = isChargingRequiredUseCase,
                getUploadFolderHandleUseCase = getUploadFolderHandleUseCase,
                ioDispatcher = ioDispatcher,
                monitorPausedTransfersUseCase = monitorPausedTransfersUseCase,
                monitorConnectivityUseCase = monitorConnectivityUseCase,
                monitorBatteryInfoUseCase = monitorBatteryInfoUseCase,
                monitorIsChargingRequiredToUploadContentUseCase = monitorIsChargingRequiredToUploadContentUseCase,
                backgroundFastLoginUseCase = backgroundFastLoginUseCase,
                monitorNodeUpdatesUseCase = monitorNodeUpdatesUseCase,
                handleLocalIpChangeUseCase = handleLocalIpChangeUseCase,
                cancelTransferByTagUseCase = cancelTransferByTagUseCase,
                getTransferByTagUseCase = getTransferByTagUseCase,
                checkOrCreateCameraUploadsNodeUseCase = checkOrCreateCameraUploadsNodeUseCase,
                establishCameraUploadsSyncHandlesUseCase = establishCameraUploadsSyncHandlesUseCase,
                disableMediaUploadSettingsUseCase = disableMediaUploadSettingsUseCase,
                createCameraUploadsTemporaryRootDirectoryUseCase = createCameraUploadsTemporaryRootDirectoryUseCase,
                deleteCameraUploadsTemporaryRootDirectoryUseCase = deleteCameraUploadsTemporaryRootDirectoryUseCase,
                scheduleCameraUploadUseCase = scheduleCameraUploadUseCase,
                updateCameraUploadsBackupStatesUseCase = updateCameraUploadsBackupStatesUseCase,
                sendBackupHeartBeatSyncUseCase = sendBackupHeartBeatSyncUseCase,
                updateCameraUploadsBackupHeartbeatStatusUseCase = updateCameraUploadsBackupHeartbeatStatusUseCase,
                monitorStorageOverQuotaUseCase = monitorStorageOverQuotaUseCase,
                broadcastStorageOverQuotaUseCase = broadcastStorageOverQuotaUseCase,
                hasMediaPermissionUseCase = hasMediaPermissionUseCase,
                cameraUploadsNotificationManagerWrapper = cameraUploadsNotificationManagerWrapper,
                isRootNodeExistsUseCase = isRootNodeExistsUseCase,
                broadcastCameraUploadsSettingsActionUseCase = broadcastCameraUploadsSettingsActionUseCase,
                isConnectedToInternetUseCase = isConnectedToInternetUseCase,
                loginMutex = loginMutex,
                processCameraUploadsMediaUseCase = processCameraUploadsMediaUseCase,
                getPendingCameraUploadsRecordsUseCase = getPendingCameraUploadsRecordsUseCase,
                renameCameraUploadsRecordsUseCase = renameCameraUploadsRecordsUseCase,
                uploadCameraUploadsRecordsUseCase = uploadCameraUploadsRecordsUseCase,
                doesCameraUploadsRecordExistsInTargetNodeUseCase = doesCameraUploadsRecordExistsInTargetNodeUseCase,
                extractGpsCoordinatesUseCase = extractGpsCoordinatesUseCase,
                timeSystemRepository = timeSystemRepository,
                initializeBackupsUseCase = initializeBackupsUseCase,
                areCameraUploadsFoldersInRubbishBinUseCase = areCameraUploadsFoldersInRubbishBinUseCase,
                getUploadVideoQualityUseCase = getUploadVideoQualityUseCase,
                disableCameraUploadsUseCase = disableCameraUploadsUseCase,
                crashReporter = crashReporter,
                monitorTransferEventsUseCase = monitorTransferEventsUseCase,
                handleCUTransferEventsUseCase = handleCUTransferEventsUseCase,
                addCameraUploadsCopyInProgressTransferUseCase = addCameraUploadsCopyInProgressTransferUseCase,
                removeCameraUploadsCopyInProgressTransferUseCase = removeCameraUploadsCopyInProgressTransferUseCase,
                clearCameraUploadsInProgressTransfersUseCase = clearCameraUploadsInProgressTransfersUseCase,
                checkEnableCameraUploadsStatusUseCase = checkEnableCameraUploadsStatusUseCase,
                getUploadFileSizeDifferenceUseCase = getUploadFileSizeDifferenceUseCase,
                getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
                hasLocalFolderConflictWithSyncUseCase = hasLocalFolderConflictWithSyncUseCase,
                getSyncOrBackupFolderUsageUseCase = getSyncOrBackupFolderUsageUseCase,
                getSecondaryFolderPathUseCase = getSecondaryFolderPathUseCase,
                getNodeByHandleUseCase = getNodeByHandleUseCase,
                recordBackgroundWorkRunStartUseCase = recordBackgroundWorkRunStartUseCase,
                recordBackgroundWorkRunEndUseCase = recordBackgroundWorkRunEndUseCase,
                countCameraUploadsLongLatenessUseCase = countCameraUploadsLongLatenessUseCase,
                getBackgroundExecutionStateUseCase = getBackgroundExecutionStateUseCase,
                getLastProcessExitReasonUseCase = getLastProcessExitReasonUseCase,
                getBatteryInfoUseCase = getBatteryInfoUseCase,
                addBackgroundWorkLatenessEventUseCase = addBackgroundWorkLatenessEventUseCase,
            )
        )

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /**
     * Minimal conditions for the CU to complete successfully without any uploads
     */
    private fun setupDefaultCheckConditionMocks() = runBlocking {
        whenever(cameraUploadsNotificationManagerWrapper.getForegroundInfo())
            .thenReturn(foregroundInfo)
        whenever(isConnectedToInternetUseCase()).thenReturn(true)

        // mock monitor events
        whenever(monitorConnectivityUseCase()).thenReturn(emptyFlow())
        whenever(monitorBatteryInfoUseCase()).thenReturn(emptyFlow())
        whenever(monitorIsChargingRequiredToUploadContentUseCase()).thenReturn(emptyFlow())
        whenever(monitorPausedTransfersUseCase()).thenReturn(emptyFlow())
        whenever(monitorTransferEventsUseCase()).thenReturn(emptyFlow())
        whenever(monitorStorageOverQuotaUseCase()).thenReturn(emptyFlow())
        whenever(monitorNodeUpdatesUseCase()).thenReturn(emptyFlow())

        // mock check preconditions
        whenever(hasMediaPermissionUseCase()).thenReturn(true)
        whenever(loginMutex.isLocked).thenReturn(false)
        whenever(isStorageOverQuotaUseCase()).thenReturn(false)
        whenever(isCameraUploadsEnabledUseCase()).thenReturn(true)
        whenever(isWifiNotSatisfiedUseCase()).thenReturn(false)
        whenever(getPrimaryFolderPathUseCase()).thenReturn(primaryLocalPath)
        whenever(isPrimaryFolderPathValidUseCase(primaryLocalPath)).thenReturn(true)
        whenever(getUploadFolderHandleUseCase(CameraUploadFolderType.Primary))
            .thenReturn(primaryNodeHandle)
        whenever(isMediaUploadsEnabledUseCase()).thenReturn(false)


        // mock upload process
        whenever(createCameraUploadsTemporaryRootDirectoryUseCase()).thenReturn(tempPath)
        whenever(getUploadFolderHandleUseCase(CameraUploadFolderType.Primary))
            .thenReturn(primaryNodeHandle)
        whenever(getUploadFolderHandleUseCase(CameraUploadFolderType.Secondary))
            .thenReturn(secondaryNodeHandle)
        whenever(getPendingCameraUploadsRecordsUseCase()).thenReturn(emptyList())
        whenever(checkEnableCameraUploadsStatusUseCase()).thenReturn(
            EnableCameraUploadsStatus.CAN_ENABLE_CAMERA_UPLOADS
        )
        whenever(getUploadFileSizeDifferenceUseCase(any())).thenReturn(null)

        // mock folder conflict checks
        whenever(hasLocalFolderConflictWithSyncUseCase(any())).thenReturn(false)
        whenever(getSyncOrBackupFolderUsageUseCase(any()))
            .thenReturn(FolderUsageResult.NotUsed)

        whenever(recordBackgroundWorkRunStartUseCase(any(), any(), any())).thenReturn(runLateness)
        whenever(getBackgroundExecutionStateUseCase()).thenReturn(
            BackgroundExecutionState(
                isIgnoringBatteryOptimizations = false,
                isBackgroundRestricted = false,
                standbyBucket = AppStandbyBucket.Rare,
                isPowerSaveMode = false,
                isDeviceIdleMode = false,
            )
        )
        whenever(getLastProcessExitReasonUseCase()).thenReturn(ProcessExitReason.Other)
        whenever(getBatteryInfoUseCase()).thenReturn(BatteryInfo(level = 80, isCharging = true))
    }

    /**
     * Minimal conditions for the CU to complete successfully without a list of files to upload
     *
     * @param list list of [CameraUploadsRecord] to upload
     */
    private fun setupDefaultProcessingFilesConditionMocks(list: List<CameraUploadsRecord>) =
        runBlocking {
            whenever(getUploadVideoQualityUseCase()).thenReturn(VideoQuality.ORIGINAL)
            whenever(getPendingCameraUploadsRecordsUseCase()).thenReturn(list)
            whenever(
                renameCameraUploadsRecordsUseCase(
                    list,
                    NodeId(primaryNodeHandle),
                    NodeId(secondaryNodeHandle),
                )
            ).thenReturn(list)
            whenever(
                doesCameraUploadsRecordExistsInTargetNodeUseCase(
                    list,
                    NodeId(primaryNodeHandle),
                    NodeId(secondaryNodeHandle),
                )
            ).thenReturn(list)
            whenever(extractGpsCoordinatesUseCase(list)).thenReturn(list)
        }

    @Test
    fun `test that crashReporter is invoked when the worker starts doing work`() =
        runTest {
            setupDefaultCheckConditionMocks()

            underTest.doWork()

            verify(crashReporter, times(3)).log(any())
        }

    @Test
    fun `test that the run start is recorded for a periodic run`() = runTest {
        underTest = createWorker(tags = listOf("CAMERA_UPLOAD_TAG"), runAttemptCount = 0)
        setupDefaultCheckConditionMocks()

        underTest.doWork()

        verify(recordBackgroundWorkRunStartUseCase).invoke(
            kind = BackgroundWorkKind.CameraUploads,
            isPeriodic = true,
            runAttemptCount = 0,
        )
    }

    @Test
    fun `test that the run start is recorded for a one-time run`() = runTest {
        setupDefaultCheckConditionMocks()

        underTest.doWork()

        verify(recordBackgroundWorkRunStartUseCase).invoke(
            kind = BackgroundWorkKind.CameraUploads,
            isPeriodic = false,
            runAttemptCount = 1,
        )
    }

    @Test
    fun `test that the run log line is written when the worker starts`() = runTest {
        setupDefaultCheckConditionMocks()

        underTest.doWork()

        verify(crashReporter).log(
            argThat {
                startsWith("BG run kind=CU lateness=9h0m") &&
                        contains(" periodic=false attempt=1 ") &&
                        contains(" bucket=Rare ") &&
                        endsWith(" charging=true")
            }
        )
    }

    @Test
    fun `test that the worker uploads without counting when the run start cannot be recorded`() =
        runTest {
            setupDefaultCheckConditionMocks()
            val list = listOf<CameraUploadsRecord>(mock())
            setupDefaultProcessingFilesConditionMocks(list)
            whenever(recordBackgroundWorkRunStartUseCase(any(), any(), any()))
                .thenThrow(RuntimeException())

            underTest.doWork()

            verify(uploadCameraUploadsRecordsUseCase).invoke(any(), any(), any(), any())
            verify(recordBackgroundWorkRunEndUseCase).invoke(BackgroundWorkKind.CameraUploads)
            verifyNoInteractions(countCameraUploadsLongLatenessUseCase)
        }

    @Test
    fun `test that the count runs after the scan`() = runTest {
        setupDefaultCheckConditionMocks()
        val list = listOf<CameraUploadsRecord>(mock())
        setupDefaultProcessingFilesConditionMocks(list)

        underTest.doWork()

        val inOrder = inOrder(extractGpsCoordinatesUseCase, countCameraUploadsLongLatenessUseCase)
        inOrder.verify(extractGpsCoordinatesUseCase).invoke(list)
        inOrder.verify(countCameraUploadsLongLatenessUseCase).invoke(runLateness, list)
    }

    @Test
    fun `test that the count does not run when there is nothing to upload`() = runTest {
        setupDefaultCheckConditionMocks()

        underTest.doWork()

        verifyNoInteractions(countCameraUploadsLongLatenessUseCase)
    }

    @Test
    fun `test that the lateness event is stored with the count result after the scan`() =
        runTest {
            setupDefaultCheckConditionMocks()
            val list = listOf<CameraUploadsRecord>(mock())
            setupDefaultProcessingFilesConditionMocks(list)
            whenever(countCameraUploadsLongLatenessUseCase(any(), any())).thenReturn(true)

            underTest.doWork()

            val conditions = argumentCaptor<BackgroundWorkRunConditions>()
            val inOrder = inOrder(
                countCameraUploadsLongLatenessUseCase,
                addBackgroundWorkLatenessEventUseCase,
            )
            inOrder.verify(countCameraUploadsLongLatenessUseCase).invoke(runLateness, list)
            inOrder.verify(addBackgroundWorkLatenessEventUseCase).invoke(
                kind = eq(BackgroundWorkKind.CameraUploads),
                lateness = eq(runLateness),
                conditions = conditions.capture(),
                isCounted = eq(true),
            )
            verifyNoMoreInteractions(addBackgroundWorkLatenessEventUseCase)
            assertThat(conditions.firstValue.networkConstraint)
                .isEqualTo(BackgroundWorkNetworkConstraint.None)
            assertThat(conditions.firstValue.isCharging).isTrue()
            assertThat(conditions.firstValue.executionState.standbyBucket)
                .isEqualTo(AppStandbyBucket.Rare)
        }

    @Test
    fun `test that the lateness event is stored as not counted when there is nothing to upload`() =
        runTest {
            setupDefaultCheckConditionMocks()

            underTest.doWork()

            verify(addBackgroundWorkLatenessEventUseCase).invoke(
                kind = eq(BackgroundWorkKind.CameraUploads),
                lateness = eq(runLateness),
                conditions = any(),
                isCounted = eq(false),
            )
            verifyNoMoreInteractions(addBackgroundWorkLatenessEventUseCase)
        }

    @Test
    fun `test that the lateness event is stored as not counted when the work throws`() = runTest {
        setupDefaultCheckConditionMocks()
        whenever(isCameraUploadsEnabledUseCase()).thenThrow(RuntimeException())

        underTest.doWork()

        verify(addBackgroundWorkLatenessEventUseCase).invoke(
            kind = eq(BackgroundWorkKind.CameraUploads),
            lateness = eq(runLateness),
            conditions = any(),
            isCounted = eq(false),
        )
    }

    @Test
    fun `test that the run end is recorded before the lateness event when the run stops before the scan`() =
        runTest {
            setupDefaultCheckConditionMocks()

            underTest.doWork()

            val inOrder = inOrder(
                recordBackgroundWorkRunEndUseCase,
                addBackgroundWorkLatenessEventUseCase,
            )
            inOrder.verify(recordBackgroundWorkRunEndUseCase).invoke(BackgroundWorkKind.CameraUploads)
            inOrder.verify(addBackgroundWorkLatenessEventUseCase).invoke(any(), any(), any(), any())
        }

    @Test
    fun `test that the lateness event is stored once when the work is cancelled`() = runTest {
        setupDefaultCheckConditionMocks()
        val record = mock<CameraUploadsRecord> {
            on { filePath }.thenReturn("test/path")
            on { type }.thenReturn(CameraUploadsRecordType.TYPE_PHOTO)
            on { tempFilePath }.thenReturn("temp/path")
            on { folderType }.thenReturn(CameraUploadFolderType.Primary)
            on { fileSize }.thenReturn(1024L)
            on { mediaId }.thenReturn(1L)
        }
        setupDefaultProcessingFilesConditionMocks(listOf(record))
        whenever(fileSystemRepository.doesFileExist(record.filePath)).thenReturn(true)
        whenever(uploadCameraUploadsRecordsUseCase.invoke(any(), any(), any(), any()))
            .thenReturn(flow { awaitCancellation() })
        whenever(countCameraUploadsLongLatenessUseCase(any(), any())).thenReturn(true)
        val workerJob = launch { underTest.doWork() }
        advanceTimeBy(500)

        workerJob.cancelAndJoin()

        verify(addBackgroundWorkLatenessEventUseCase).invoke(
            kind = eq(BackgroundWorkKind.CameraUploads),
            lateness = eq(runLateness),
            conditions = any(),
            isCounted = eq(true),
        )
        verifyNoMoreInteractions(addBackgroundWorkLatenessEventUseCase)
    }

    @Test
    fun `test that no lateness event is stored when the run start cannot be recorded`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(recordBackgroundWorkRunStartUseCase(any(), any(), any()))
                .thenThrow(RuntimeException())

            underTest.doWork()

            verifyNoInteractions(addBackgroundWorkLatenessEventUseCase)
        }

    @Test
    fun `test that the worker uploads when the lateness event cannot be stored`() = runTest {
        setupDefaultCheckConditionMocks()
        val list = listOf<CameraUploadsRecord>(mock())
        setupDefaultProcessingFilesConditionMocks(list)
        whenever(addBackgroundWorkLatenessEventUseCase(any(), any(), any(), any()))
            .thenThrow(RuntimeException())

        underTest.doWork()

        verify(uploadCameraUploadsRecordsUseCase).invoke(any(), any(), any(), any())
        verify(addBackgroundWorkLatenessEventUseCase).invoke(any(), any(), any(), any())
    }

    @Test
    fun `test that the run end is recorded when the work completes`() = runTest {
        setupDefaultCheckConditionMocks()

        val result = underTest.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.success())
        val inOrder = inOrder(scheduleCameraUploadUseCase, recordBackgroundWorkRunEndUseCase)
        inOrder.verify(scheduleCameraUploadUseCase).invoke()
        inOrder.verify(recordBackgroundWorkRunEndUseCase).invoke(BackgroundWorkKind.CameraUploads)
    }

    @Test
    fun `test that the run end is recorded when the work is rescheduled`() = runTest {
        setupDefaultCheckConditionMocks()
        whenever(monitorConnectivityUseCase()).thenReturn(flowOf(false))

        val result = underTest.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        verify(scheduleCameraUploadUseCase).invoke()
        verify(recordBackgroundWorkRunEndUseCase).invoke(BackgroundWorkKind.CameraUploads)
    }

    @Test
    fun `test that the run end is recorded when a one-time run stops`() = runTest {
        setupDefaultCheckConditionMocks()
        whenever(hasLocalFolderConflictWithSyncUseCase(primaryLocalPath)).thenReturn(true)

        underTest.doWork()

        verify(scheduleCameraUploadUseCase, never()).invoke()
        verify(recordBackgroundWorkRunEndUseCase).invoke(BackgroundWorkKind.CameraUploads)
    }

    @Test
    fun `test that the run end is recorded when the work throws`() = runTest {
        setupDefaultCheckConditionMocks()
        whenever(isCameraUploadsEnabledUseCase()).thenThrow(RuntimeException())

        val result = underTest.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        verify(recordBackgroundWorkRunEndUseCase).invoke(BackgroundWorkKind.CameraUploads)
    }

    @Test
    fun `test that the run end is recorded when the work is cancelled`() = runTest {
        setupDefaultCheckConditionMocks()
        val record = mock<CameraUploadsRecord> {
            on { filePath }.thenReturn("test/path")
            on { type }.thenReturn(CameraUploadsRecordType.TYPE_PHOTO)
            on { tempFilePath }.thenReturn("temp/path")
            on { folderType }.thenReturn(CameraUploadFolderType.Primary)
            on { fileSize }.thenReturn(1024L)
            on { mediaId }.thenReturn(1L)
        }
        setupDefaultProcessingFilesConditionMocks(listOf(record))
        whenever(fileSystemRepository.doesFileExist(record.filePath)).thenReturn(true)
        whenever(uploadCameraUploadsRecordsUseCase.invoke(any(), any(), any(), any()))
            .thenReturn(flow { awaitCancellation() })
        // The store write suspends, so the end is recorded only in a non-cancellable context.
        var isRunEndRecorded = false
        whenever(recordBackgroundWorkRunEndUseCase(any())) doSuspendableAnswer {
            yield()
            isRunEndRecorded = true
        }
        val workerJob = launch { underTest.doWork() }
        advanceTimeBy(500)

        workerJob.cancelAndJoin()

        assertThat(isRunEndRecorded).isTrue()
    }

    @Test
    fun `test that the initial notification is displayed when the worker runs`() = runTest {
        setupDefaultCheckConditionMocks()

        underTest.doWork()

        verify(underTest).setForegroundAsync(foregroundInfo)
    }

    @Test
    fun `test that the worker calls handleLocalIpChangeUseCase`() = runTest {
        setupDefaultCheckConditionMocks()

        underTest.doWork()

        verify(handleLocalIpChangeUseCase).invoke(false)
    }

    @Test
    fun `test that the worker cancel all error notifications after preconditions passed`() =
        runTest {
            setupDefaultCheckConditionMocks()

            underTest.doWork()

            verify(underTest).setProgress(workDataOf(STATUS_INFO to START))
        }

    @Test
    fun `test that the check files to upload notification is displayed after preconditions passed`() =
        runTest {
            setupDefaultCheckConditionMocks()

            underTest.doWork()

            verify(underTest).setProgress(workDataOf(STATUS_INFO to CHECK_FILE_UPLOAD))
        }

    @Test
    fun `test that all processing of the files before upload are done`() =
        runTest {
            setupDefaultCheckConditionMocks()
            val list = listOf<CameraUploadsRecord>(mock())
            setupDefaultProcessingFilesConditionMocks(list)

            underTest.doWork()

            val inOrder = inOrder(
                processCameraUploadsMediaUseCase,
                getPendingCameraUploadsRecordsUseCase,
                doesCameraUploadsRecordExistsInTargetNodeUseCase,
                renameCameraUploadsRecordsUseCase,
                extractGpsCoordinatesUseCase,
            )

            inOrder.verify(processCameraUploadsMediaUseCase).invoke(tempPath)
            inOrder.verify(getPendingCameraUploadsRecordsUseCase).invoke()
            inOrder.verify(doesCameraUploadsRecordExistsInTargetNodeUseCase)
                .invoke(list, NodeId(primaryNodeHandle), NodeId(secondaryNodeHandle))
            inOrder.verify(renameCameraUploadsRecordsUseCase)
                .invoke(list, NodeId(primaryNodeHandle), NodeId(secondaryNodeHandle))
            inOrder.verify(extractGpsCoordinatesUseCase).invoke(list)
        }

    @Test
    fun `test that the processing of the files to upload are not done if the list to upload is empty`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(getPendingCameraUploadsRecordsUseCase()).thenReturn(emptyList())

            underTest.doWork()

            val inOrder = inOrder(
                processCameraUploadsMediaUseCase,
                getPendingCameraUploadsRecordsUseCase,
                renameCameraUploadsRecordsUseCase,
                doesCameraUploadsRecordExistsInTargetNodeUseCase,
                extractGpsCoordinatesUseCase,
            )

            inOrder.verify(processCameraUploadsMediaUseCase).invoke(tempPath)
            inOrder.verify(getPendingCameraUploadsRecordsUseCase).invoke()
            inOrder.verify(renameCameraUploadsRecordsUseCase, never())
                .invoke(any(), eq(NodeId(primaryNodeHandle)), eq(NodeId(secondaryNodeHandle)))
            inOrder.verify(doesCameraUploadsRecordExistsInTargetNodeUseCase, never())
                .invoke(any(), eq(NodeId(primaryNodeHandle)), eq(NodeId(secondaryNodeHandle)))
            inOrder.verify(extractGpsCoordinatesUseCase, never()).invoke(any())
        }

    @Test
    fun `test that the initial backup state is sent with value ACTIVE if the transfers are not paused when uploads starts`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(monitorPausedTransfersUseCase()).thenReturn(flowOf(false))
            whenever(isConnectedToInternetUseCase()).thenReturn(false)
            val list = listOf<CameraUploadsRecord>(mock())
            setupDefaultProcessingFilesConditionMocks(list)

            underTest.doWork()

            verify(monitorPausedTransfersUseCase, atLeastOnce()).invoke()
            verify(updateCameraUploadsBackupStatesUseCase)
                .invoke(backupState = BackupState.ACTIVE, force = true)
        }

    @Test
    fun `test that the initial backup state is sent with value PAUSE_UPLOADS if the transfers are paused when uploads starts`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(monitorPausedTransfersUseCase()).thenReturn(flowOf(true))
            whenever(isConnectedToInternetUseCase()).thenReturn(false)
            val list = listOf<CameraUploadsRecord>(mock())
            setupDefaultProcessingFilesConditionMocks(list)

            underTest.doWork()

            verify(monitorPausedTransfersUseCase, atLeastOnce()).invoke()
            verify(updateCameraUploadsBackupStatesUseCase)
                .invoke(backupState = BackupState.PAUSE_UPLOADS, force = true)
        }

    @Test
    fun `test that the backup state is sent with value ACTIVE when there is nothing to upload`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(monitorPausedTransfersUseCase()).thenReturn(flowOf(false))
            whenever(isConnectedToInternetUseCase()).thenReturn(false)
            whenever(getPendingCameraUploadsRecordsUseCase()).thenReturn(emptyList())

            underTest.doWork()

            verify(updateCameraUploadsBackupStatesUseCase)
                .invoke(backupState = BackupState.ACTIVE, force = true)
        }

    @Test
    fun `test that the backup state is sent with value PAUSE_UPLOADS when there is nothing to upload and the transfers are paused`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(monitorPausedTransfersUseCase()).thenReturn(flowOf(true))
            whenever(isConnectedToInternetUseCase()).thenReturn(false)
            whenever(getPendingCameraUploadsRecordsUseCase()).thenReturn(emptyList())

            underTest.doWork()

            verify(updateCameraUploadsBackupStatesUseCase)
                .invoke(backupState = BackupState.PAUSE_UPLOADS, force = true)
        }

    @Test
    fun `test that the backup state is sent with value ACTIVE when the worker completes with success`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(getPendingCameraUploadsRecordsUseCase()).thenReturn(emptyList())

            underTest.doWork()

            verify(updateCameraUploadsBackupStatesUseCase)
                .invoke(backupState = BackupState.ACTIVE, force = true)
        }

    @Test
    fun `test that the backup state is sent with value PAUSE_UPLOADS when the worker completes with success and the transfers are paused`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(monitorPausedTransfersUseCase()).thenReturn(emptyFlow(), flowOf(true))
            whenever(getPendingCameraUploadsRecordsUseCase()).thenReturn(emptyList())

            underTest.doWork()

            verify(updateCameraUploadsBackupStatesUseCase)
                .invoke(backupState = BackupState.PAUSE_UPLOADS, force = true)
        }

    @Test
    fun `test that the backup heartbeat is sent regularly when uploads occurs`() = runTest {
        setupDefaultCheckConditionMocks()
        whenever(monitorPausedTransfersUseCase()).thenReturn(flowOf(true))
        val list = listOf<CameraUploadsRecord>(mock())
        setupDefaultProcessingFilesConditionMocks(list)

        underTest.doWork()

        verify(sendBackupHeartBeatSyncUseCase).invoke(any())
    }

    @Test
    fun `test that the uploads occurs after the processing of the files to upload`() = runTest {
        setupDefaultCheckConditionMocks()
        val list = listOf<CameraUploadsRecord>(mock())
        setupDefaultProcessingFilesConditionMocks(list)

        underTest.doWork()

        verify(uploadCameraUploadsRecordsUseCase)
            .invoke(list, NodeId(primaryNodeHandle), NodeId(secondaryNodeHandle), tempPath)
    }

    @Test
    fun `test that the state is updated and emitted properly when an event ToUpload, UploadInProgress TransferUpdate, and Uploaded are received`() =
        runTest {
            setupDefaultCheckConditionMocks()
            val size = 2L // in MB
            val record = mock<CameraUploadsRecord> {
                on { folderType }.thenReturn(CameraUploadFolderType.Primary)
                on { fileSize }.thenReturn(size * 1024 * 1024)
            }
            val list = listOf(record)
            setupDefaultProcessingFilesConditionMocks(list)
            whenever(fileSystemRepository.doesFileExist(record.filePath)).thenReturn(true)

            val toUploadEvent = CameraUploadsTransferProgress.ToUpload(
                record = record,
                transferEvent = TransferEvent.TransferStartEvent(transfer = mock()),
            )
            val transferUpdateEvent = CameraUploadsTransferProgress.UploadInProgress.TransferUpdate(
                record = record,
                transferEvent = TransferEvent.TransferUpdateEvent(transfer = mock {
                    on { isFinished }.thenReturn(false)
                    on { transferredBytes }.thenReturn(size / 2 * 1024 * 1024)
                }),
            )
            val uploadedEvent = CameraUploadsTransferProgress.Uploaded(
                record = record,
                transferEvent =
                    TransferEvent.TransferFinishEvent(
                        transfer = mock {
                            on { isFinished }.thenReturn(true)
                            on { transferredBytes }.thenReturn(size * 1024 * 1024)
                        },
                        error = null
                    ),
                nodeId = mock(),
            )
            val flow = flow {
                emit(toUploadEvent)
                emit(transferUpdateEvent)
                emit(uploadedEvent)
            }
            whenever(
                uploadCameraUploadsRecordsUseCase(
                    list,
                    NodeId(primaryNodeHandle),
                    NodeId(secondaryNodeHandle),
                    tempPath
                )
            ).thenReturn(flow)
            val currentTime = 10000L
            whenever(timeSystemRepository.getCurrentTimeInMillis()).thenReturn(
                currentTime,
                currentTime + 1000,
                currentTime + 2000,
            )

            val afterToUploadEventData = workDataOf(
                STATUS_INFO to PROGRESS,
                TOTAL_UPLOADED to 0,
                TOTAL_TO_UPLOAD to 1,
                TOTAL_UPLOADED_BYTES to 0L,
                TOTAL_UPLOAD_BYTES to size * 1024 * 1024,
                CURRENT_PROGRESS to 0f,
                ARE_UPLOADS_PAUSED to false,
            )
            val afterTransferUpdateEventData = workDataOf(
                STATUS_INFO to PROGRESS,
                TOTAL_UPLOADED to 0,
                TOTAL_TO_UPLOAD to 1,
                TOTAL_UPLOADED_BYTES to size / 2 * 1024 * 1024,
                TOTAL_UPLOAD_BYTES to size * 1024 * 1024,
                CURRENT_PROGRESS to 0.5f,
                ARE_UPLOADS_PAUSED to false,
            )
            val afterUploadedEventData = workDataOf(
                STATUS_INFO to PROGRESS,
                TOTAL_UPLOADED to 1,
                TOTAL_TO_UPLOAD to 1,
                TOTAL_UPLOADED_BYTES to size * 1024 * 1024,
                TOTAL_UPLOAD_BYTES to size * 1024 * 1024,
                CURRENT_PROGRESS to 1f,
                ARE_UPLOADS_PAUSED to false,
            )
            underTest.doWork()
            verify(underTest).setProgress(afterToUploadEventData)
            verify(underTest).setProgress(afterTransferUpdateEventData)
            verify(underTest).setProgress(afterUploadedEventData)
        }

    @Test
    fun `test that the worker is broadcasting quota exceeded event when an event UploadInProgress TransferTemporaryError is received with error QuotaExceededMegaException`() =
        runTest {
            setupDefaultCheckConditionMocks()
            val size = 2L // in MB
            val record = mock<CameraUploadsRecord> {
                on { folderType }.thenReturn(CameraUploadFolderType.Primary)
                on { fileSize }.thenReturn(size * 1024 * 1024)
            }
            val list = listOf(record)
            setupDefaultProcessingFilesConditionMocks(list)
            whenever(fileSystemRepository.doesFileExist(record.filePath)).thenReturn(true)

            val transferTemporaryErrorEvent =
                CameraUploadsTransferProgress.UploadInProgress.TransferTemporaryError(
                    record = record,
                    transferEvent =
                        TransferEvent.TransferTemporaryErrorEvent(
                            transfer = mock {},
                            error = mock<QuotaExceededMegaException>()
                        ),
                )
            val flow = flow {
                emit(transferTemporaryErrorEvent)
            }
            whenever(
                uploadCameraUploadsRecordsUseCase(
                    list,
                    NodeId(primaryNodeHandle),
                    NodeId(secondaryNodeHandle),
                    tempPath
                )
            ).thenReturn(flow)

            underTest.doWork()
            verify(broadcastStorageOverQuotaUseCase).invoke()
        }

    @Test
    fun `test that the worker is broadcasting quota exceeded event when an event Uploaded is received with error QuotaExceededMegaException`() =
        runTest {
            setupDefaultCheckConditionMocks()
            val size = 2L // in MB
            val record = mock<CameraUploadsRecord> {
                on { folderType }.thenReturn(CameraUploadFolderType.Primary)
                on { fileSize }.thenReturn(size * 1024 * 1024)
            }
            val list = listOf(record)
            setupDefaultProcessingFilesConditionMocks(list)
            whenever(fileSystemRepository.doesFileExist(record.filePath)).thenReturn(true)

            val uploadedEvent = CameraUploadsTransferProgress.Uploaded(
                record = record,
                transferEvent =
                    TransferEvent.TransferFinishEvent(
                        transfer = mock {
                            on { isFinished }.thenReturn(true)
                            on { transferredBytes }.thenReturn(size * 1024 * 1024)
                        },
                        error = mock<QuotaExceededMegaException>()
                    ),
                nodeId = mock(),
            )
            val flow = flow {
                emit(uploadedEvent)
            }
            whenever(
                uploadCameraUploadsRecordsUseCase(
                    list,
                    NodeId(primaryNodeHandle),
                    NodeId(secondaryNodeHandle),
                    tempPath
                )
            ).thenReturn(flow)

            underTest.doWork()
            verify(broadcastStorageOverQuotaUseCase).invoke()
        }

    @Test
    fun `test that the state is updated and emitted properly when an event ToCopy and Copied is received`() =
        runTest {
            setupDefaultCheckConditionMocks()
            val size = 2L // in MB
            val record = mock<CameraUploadsRecord> {
                on { folderType }.thenReturn(CameraUploadFolderType.Primary)
                on { fileSize }.thenReturn(size * 1024 * 1024)
            }
            val list = listOf(record)
            setupDefaultProcessingFilesConditionMocks(list)
            whenever(fileSystemRepository.doesFileExist(record.filePath)).thenReturn(true)

            val toCopyEvent = CameraUploadsTransferProgress.ToCopy(
                record = record,
                nodeId = mock()
            )
            val copiedEvent = CameraUploadsTransferProgress.Copied(
                record = record,
                nodeId = mock(),
            )
            val flow = flow {
                emit(toCopyEvent)
                emit(copiedEvent)
            }
            whenever(
                uploadCameraUploadsRecordsUseCase(
                    list,
                    NodeId(primaryNodeHandle),
                    NodeId(secondaryNodeHandle),
                    tempPath
                )
            ).thenReturn(flow)
            val currentTime = 10000L
            whenever(timeSystemRepository.getCurrentTimeInMillis()).thenReturn(
                currentTime,
                currentTime + 1000
            )

            val afterToCopyEventData = workDataOf(
                STATUS_INFO to PROGRESS,
                TOTAL_UPLOADED to 0,
                TOTAL_TO_UPLOAD to 1,
                TOTAL_UPLOADED_BYTES to 0L,
                TOTAL_UPLOAD_BYTES to size * 1024 * 1024,
                CURRENT_PROGRESS to 0f,
                ARE_UPLOADS_PAUSED to false,
            )
            val afterCopiedEventData = workDataOf(
                STATUS_INFO to PROGRESS,
                TOTAL_UPLOADED to 1,
                TOTAL_TO_UPLOAD to 1,
                TOTAL_UPLOADED_BYTES to size * 1024 * 1024,
                TOTAL_UPLOAD_BYTES to size * 1024 * 1024,
                CURRENT_PROGRESS to 1f,
                ARE_UPLOADS_PAUSED to false,
            )
            underTest.doWork()
            verify(underTest).setProgress(afterToCopyEventData)
            verify(underTest).setProgress(afterCopiedEventData)
            verify(addCameraUploadsCopyInProgressTransferUseCase).invoke(record)
            verify(removeCameraUploadsCopyInProgressTransferUseCase).invoke(record)
        }

    @Test
    fun `test that the ToCopy event is still processed when tracking the copy in progress transfer fails`() =
        runTest {
            val record = setupCopyEventsScenario()
            whenever(addCameraUploadsCopyInProgressTransferUseCase(record))
                .thenThrow(RuntimeException("add failed"))

            underTest.doWork()

            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to PROGRESS,
                    TOTAL_UPLOADED to 0,
                    TOTAL_TO_UPLOAD to 1,
                    TOTAL_UPLOADED_BYTES to 0L,
                    TOTAL_UPLOAD_BYTES to COPY_FILE_SIZE,
                    CURRENT_PROGRESS to 0f,
                    ARE_UPLOADS_PAUSED to false,
                )
            )
            verify(removeCameraUploadsCopyInProgressTransferUseCase).invoke(record)
        }

    @Test
    fun `test that the Copied event is still processed when untracking the copy in progress transfer fails`() =
        runTest {
            val record = setupCopyEventsScenario()
            whenever(removeCameraUploadsCopyInProgressTransferUseCase(record))
                .thenThrow(RuntimeException("remove failed"))

            underTest.doWork()

            verify(addCameraUploadsCopyInProgressTransferUseCase).invoke(record)
            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to PROGRESS,
                    TOTAL_UPLOADED to 1,
                    TOTAL_TO_UPLOAD to 1,
                    TOTAL_UPLOADED_BYTES to COPY_FILE_SIZE,
                    TOTAL_UPLOAD_BYTES to COPY_FILE_SIZE,
                    CURRENT_PROGRESS to 1f,
                    ARE_UPLOADS_PAUSED to false,
                )
            )
        }

    /**
     * Prepares a single record that is processed through the copy path, emitting a ToCopy
     * event followed by a Copied event
     *
     * @return the record being copied
     */
    private suspend fun setupCopyEventsScenario(): CameraUploadsRecord {
        setupDefaultCheckConditionMocks()
        val record = mock<CameraUploadsRecord> {
            on { folderType }.thenReturn(CameraUploadFolderType.Primary)
            on { fileSize }.thenReturn(COPY_FILE_SIZE)
        }
        val list = listOf(record)
        setupDefaultProcessingFilesConditionMocks(list)
        whenever(fileSystemRepository.doesFileExist(record.filePath)).thenReturn(true)
        val flow = flow {
            emit(CameraUploadsTransferProgress.ToCopy(record = record, nodeId = mock()))
            emit(CameraUploadsTransferProgress.Copied(record = record, nodeId = mock()))
        }
        whenever(
            uploadCameraUploadsRecordsUseCase(
                list,
                NodeId(primaryNodeHandle),
                NodeId(secondaryNodeHandle),
                tempPath
            )
        ).thenReturn(flow)
        val currentTime = 10000L
        whenever(timeSystemRepository.getCurrentTimeInMillis()).thenReturn(
            currentTime,
            currentTime + 1000
        )
        return record
    }

    @Test
    fun `test that the compression progress is emitted properly when an event Compressing Progress and Compressing Successful is received`() =
        runTest {
            setupDefaultCheckConditionMocks()
            val size = 2L // in MB
            val record = mock<CameraUploadsRecord> {
                on { folderType }.thenReturn(CameraUploadFolderType.Primary)
                on { type }.thenReturn(CameraUploadsRecordType.TYPE_VIDEO)
                on { fileSize }.thenReturn(size * 1024 * 1024)
            }
            val list = listOf(record)
            setupDefaultProcessingFilesConditionMocks(list)
            whenever(fileSystemRepository.doesFileExist(record.filePath)).thenReturn(true)

            val progress = 0.5f
            val progress2 = progress + 0.2f
            val compressionProgressEvent = CameraUploadsTransferProgress.Compressing.Progress(
                record = record,
                progress = progress,
            )
            val compressionProgressEvent2 = CameraUploadsTransferProgress.Compressing.Progress(
                record = record,
                progress = progress2,
            )
            val compressionSuccessfulEvent = CameraUploadsTransferProgress.Compressing.Successful(
                record = record,
            )
            val flow = flow {
                emit(compressionProgressEvent)
                emit(compressionProgressEvent2)
                emit(compressionSuccessfulEvent)
            }
            whenever(
                uploadCameraUploadsRecordsUseCase(
                    list,
                    NodeId(primaryNodeHandle),
                    NodeId(secondaryNodeHandle),
                    tempPath
                )
            ).thenReturn(flow)
            val afterCompressionProgressEventData = workDataOf(
                STATUS_INFO to COMPRESSION_PROGRESS,
                CURRENT_PROGRESS to progress,
                CURRENT_FILE_INDEX to 1,
                TOTAL_COUNT to 1,
            )
            val afterCompressionProgressEventData2 = workDataOf(
                STATUS_INFO to COMPRESSION_PROGRESS,
                CURRENT_PROGRESS to progress2,
                CURRENT_FILE_INDEX to 1,
                TOTAL_COUNT to 1,
            )
            underTest.doWork()
            verify(underTest).setProgress(afterCompressionProgressEventData)
            verify(underTest).setProgress(afterCompressionProgressEventData2)
            verify(underTest).setProgress(workDataOf(STATUS_INFO to COMPRESSION_SUCCESS))
        }

    @Test
    fun `test that the worker returns failure and an error notification is displayed when an event Compressing InsufficientStorage is received`() =
        runTest {
            setupDefaultCheckConditionMocks()
            val size = 2L // in MB
            val record = mock<CameraUploadsRecord> {
                on { folderType }.thenReturn(CameraUploadFolderType.Primary)
                on { type }.thenReturn(CameraUploadsRecordType.TYPE_VIDEO)
                on { fileSize }.thenReturn(size * 1024 * 1024)
            }
            val list = listOf(record)
            setupDefaultProcessingFilesConditionMocks(list)
            whenever(fileSystemRepository.doesFileExist(record.filePath)).thenReturn(true)

            val insufficientStorageEvent =
                CameraUploadsTransferProgress.Compressing.InsufficientStorage(
                    record = record,
                )
            val flow = flow {
                emit(insufficientStorageEvent)
            }
            whenever(
                uploadCameraUploadsRecordsUseCase(
                    list,
                    NodeId(primaryNodeHandle),
                    NodeId(secondaryNodeHandle),
                    tempPath
                )
            ).thenReturn(flow)
            val afterInsufficientStorageEventData = workDataOf(
                STATUS_INFO to OUT_OF_SPACE,
            )
            val result = underTest.doWork()
            verify(underTest).setProgress(afterInsufficientStorageEventData)
            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FINISHED,
                    FINISHED_REASON to CameraUploadsFinishedReason.INSUFFICIENT_LOCAL_STORAGE_SPACE.name
                )
            )
            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        }

    @Test
    fun `test that an error notification is displayed when an event Compressing Cancel is received`() =
        runTest {
            setupDefaultCheckConditionMocks()
            val size = 2L // in MB
            val record = mock<CameraUploadsRecord> {
                on { folderType }.thenReturn(CameraUploadFolderType.Primary)
                on { type }.thenReturn(CameraUploadsRecordType.TYPE_VIDEO)
                on { fileSize }.thenReturn(size * 1024 * 1024)
            }
            val list = listOf(record)
            setupDefaultProcessingFilesConditionMocks(list)
            whenever(fileSystemRepository.doesFileExist(record.filePath)).thenReturn(true)

            val cancelEvent =
                CameraUploadsTransferProgress.Compressing.Cancel(
                    record = record,
                )
            val flow = flow {
                emit(cancelEvent)
            }
            whenever(
                uploadCameraUploadsRecordsUseCase(
                    list,
                    NodeId(primaryNodeHandle),
                    NodeId(secondaryNodeHandle),
                    tempPath
                )
            ).thenReturn(flow)
            val afterInsufficientStorageEventData = workDataOf(
                STATUS_INFO to COMPRESSION_ERROR,
            )
            underTest.doWork()
            verify(underTest).setProgress(afterInsufficientStorageEventData)
        }

    @Test
    fun `test that the worker returns failure and an error notification is displayed when an event Error is received with error NotEnoughStorageException`() =
        runTest {
            setupDefaultCheckConditionMocks()
            val size = 2L // in MB
            val record = mock<CameraUploadsRecord> {
                on { folderType }.thenReturn(CameraUploadFolderType.Primary)
                on { fileSize }.thenReturn(size * 1024 * 1024)
            }
            val list = listOf(record)
            setupDefaultProcessingFilesConditionMocks(list)
            whenever(fileSystemRepository.doesFileExist(record.filePath)).thenReturn(true)

            val errorEvent = CameraUploadsTransferProgress.Error(
                record = record,
                error = mock<NotEnoughStorageException>(),
            )
            val flow = flow {
                emit(errorEvent)
            }
            whenever(
                uploadCameraUploadsRecordsUseCase(
                    list,
                    NodeId(primaryNodeHandle),
                    NodeId(secondaryNodeHandle),
                    tempPath
                )
            ).thenReturn(flow)

            val afterErrorEventData = workDataOf(
                STATUS_INFO to CameraUploadsWorkerStatusConstant.NOT_ENOUGH_STORAGE,
            )
            val result = underTest.doWork()
            verify(underTest).setProgress(afterErrorEventData)
            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FINISHED,
                    FINISHED_REASON to CameraUploadsFinishedReason.INSUFFICIENT_LOCAL_STORAGE_SPACE.name
                )
            )
            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        }

    @Test
    fun `test that video files are not filtered out if video quality is original`() =
        runTest {
            setupDefaultCheckConditionMocks()
            val photoRecord = mock<CameraUploadsRecord> {
                on { type }.thenReturn(CameraUploadsRecordType.TYPE_PHOTO)
            }
            val videoRecord = mock<CameraUploadsRecord> {
                on { type }.thenReturn(CameraUploadsRecordType.TYPE_VIDEO)
            }
            val expected = listOf(photoRecord, videoRecord)
            whenever(getPendingCameraUploadsRecordsUseCase()).thenReturn(expected)
            whenever(getUploadVideoQualityUseCase()).thenReturn(VideoQuality.ORIGINAL)

            underTest.doWork()

            verify(doesCameraUploadsRecordExistsInTargetNodeUseCase)
                .invoke(expected, NodeId(primaryNodeHandle), NodeId(secondaryNodeHandle))
        }

    @Test
    fun `test that video files are filtered out and error notification is shown if video quality is not original and video compression requirement are not met and device not charging`() =
        runTest {
            setupDefaultCheckConditionMocks()
            val size = 2L // in MB
            val photoRecord = mock<CameraUploadsRecord> {
                on { type }.thenReturn(CameraUploadsRecordType.TYPE_PHOTO)
                on { filePath }.thenReturn("photoRecordPath")
                on { fileSize }.thenReturn(size * 1024 * 1024)
            }
            val videoRecord = mock<CameraUploadsRecord> {
                on { type }.thenReturn(CameraUploadsRecordType.TYPE_VIDEO)
                on { filePath }.thenReturn("videoRecordPath")
                on { fileSize }.thenReturn(size * 1024 * 1024)
            }

            val list = listOf(photoRecord, videoRecord)
            whenever(getPendingCameraUploadsRecordsUseCase()).thenReturn(list)
            whenever(getUploadVideoQualityUseCase()).thenReturn(VideoQuality.LOW)
            whenever(isChargingRequiredUseCase(size)).thenReturn(true)
            whenever(monitorBatteryInfoUseCase()).thenReturn(
                flowOf(BatteryInfo(100, false))
            )
            whenever(monitorIsChargingRequiredToUploadContentUseCase()).thenReturn(flowOf(false))

            underTest.doWork()

            val expected = list.filter { it.type == CameraUploadsRecordType.TYPE_PHOTO }
            verify(underTest).setProgress(workDataOf(STATUS_INFO to COMPRESSION_ERROR))
            verify(doesCameraUploadsRecordExistsInTargetNodeUseCase)
                .invoke(expected, NodeId(primaryNodeHandle), NodeId(secondaryNodeHandle))
        }

    @Test
    fun `test that video files are not filtered out if video quality is not original and video compression requirement are not met and device charging`() =
        runTest {
            setupDefaultCheckConditionMocks()
            val size = 2L // in MB
            val photoRecord = mock<CameraUploadsRecord> {
                on { type }.thenReturn(CameraUploadsRecordType.TYPE_PHOTO)
                on { filePath }.thenReturn("photoRecordPath")
                on { fileSize }.thenReturn(size * 1024 * 1024)
            }
            val videoRecord = mock<CameraUploadsRecord> {
                on { type }.thenReturn(CameraUploadsRecordType.TYPE_VIDEO)
                on { filePath }.thenReturn("videoRecordPath")
                on { fileSize }.thenReturn(size * 1024 * 1024)
            }

            val expected = listOf(photoRecord, videoRecord)
            whenever(getPendingCameraUploadsRecordsUseCase()).thenReturn(expected)
            whenever(getUploadVideoQualityUseCase()).thenReturn(VideoQuality.LOW)
            whenever(isChargingRequiredUseCase(size)).thenReturn(true)
            whenever(monitorBatteryInfoUseCase()).thenReturn(
                flowOf(BatteryInfo(100, true))
            )
            whenever(monitorIsChargingRequiredToUploadContentUseCase()).thenReturn(flowOf(false))

            underTest.doWork()

            verify(doesCameraUploadsRecordExistsInTargetNodeUseCase)
                .invoke(expected, NodeId(primaryNodeHandle), NodeId(secondaryNodeHandle))
        }

    @Test
    fun `test that if the list of files to upload is empty, then no upload is triggered`() =
        runTest {
            setupDefaultCheckConditionMocks()
            val list = emptyList<CameraUploadsRecord>()
            setupDefaultProcessingFilesConditionMocks(list)

            underTest.doWork()

            verify(sendBackupHeartBeatSyncUseCase, never()).invoke(any())
            verify(uploadCameraUploadsRecordsUseCase, never()).invoke(
                any(),
                eq(NodeId(primaryNodeHandle)),
                eq(NodeId(secondaryNodeHandle)),
                eq(tempPath)
            )
        }

    @Test
    fun `test that the worker returns failure when camera uploads is not enabled`() = runTest {
        setupDefaultCheckConditionMocks()
        whenever(isCameraUploadsEnabledUseCase()).thenReturn(false)

        val result = underTest.doWork()

        verify(underTest).setProgress(
            workDataOf(
                STATUS_INFO to FINISHED,
                FINISHED_REASON to CameraUploadsFinishedReason.DISABLED.name
            )
        )
        assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        verify(underTest, never()).setProgress(workDataOf(STATUS_INFO to CHECK_FILE_UPLOAD))
    }

    @Test
    fun `test that the worker returns failure when required permissions are not granted`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(hasMediaPermissionUseCase()).thenReturn(false)

            val result = underTest.doWork()

            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FINISHED,
                    FINISHED_REASON to CameraUploadsFinishedReason.MEDIA_PERMISSION_NOT_GRANTED.name
                )
            )
            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
            verify(underTest, never()).setProgress(workDataOf(STATUS_INFO to CHECK_FILE_UPLOAD))
        }

    @Test
    fun `test that the worker returns failure when login is not successful`() = runTest {
        setupDefaultCheckConditionMocks()
        whenever(backgroundFastLoginUseCase()).thenThrow(RuntimeException())

        val result = underTest.doWork()

        verify(underTest).setProgress(
            workDataOf(
                STATUS_INFO to FINISHED,
                FINISHED_REASON to CameraUploadsFinishedReason.LOGIN_FAILED.name
            )
        )
        assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        verify(underTest, never()).setProgress(workDataOf(STATUS_INFO to CHECK_FILE_UPLOAD))
    }

    @Test
    fun `test that the worker returns failure, reset primary local folder paths and show an error notification when local primary folder path is not valid`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(isPrimaryFolderPathValidUseCase(any())).thenReturn(false)

            val result = underTest.doWork()

            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FINISHED,
                    FINISHED_REASON to CameraUploadsFinishedReason.LOCAL_PRIMARY_FOLDER_NOT_VALID.name
                )
            )
            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
            verify(setPrimaryFolderLocalPathUseCase).invoke("")
            verify(broadcastCameraUploadsSettingsActionUseCase).invoke(CameraUploadsSettingsAction.DisableCameraUploads)
            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FOLDER_UNAVAILABLE,
                    FOLDER_TYPE to CameraUploadFolderType.Primary.ordinal
                )
            )
            verify(underTest, never()).setProgress(workDataOf(STATUS_INFO to CHECK_FILE_UPLOAD))
        }

    @Test
    fun `test that the worker disable media uploads, reset secondary local folder path and show an error notification when media uploads enabled and local secondary folder path is not valid`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(isMediaUploadsEnabledUseCase()).thenReturn(true)
            whenever(isSecondaryFolderSetUseCase()).thenReturn(false)

            underTest.doWork()

            verify(disableMediaUploadSettingsUseCase).invoke()
            verify(setSecondaryFolderLocalPathUseCase).invoke("")
            verify(broadcastCameraUploadsSettingsActionUseCase).invoke(CameraUploadsSettingsAction.DisableMediaUploads)
            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FOLDER_UNAVAILABLE,
                    FOLDER_TYPE to CameraUploadFolderType.Secondary.ordinal
                )
            )
        }

    @Test
    fun `test that the worker returns failure when upload nodes are not retrieved`() = runTest {
        setupDefaultCheckConditionMocks()
        whenever(establishCameraUploadsSyncHandlesUseCase()).thenThrow(RuntimeException())

        val result = underTest.doWork()

        verify(underTest).setProgress(
            workDataOf(
                STATUS_INFO to FINISHED,
                FINISHED_REASON to CameraUploadsFinishedReason.ERROR_DURING_PROCESS.name
            )
        )
        assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        verify(underTest, never()).setProgress(workDataOf(STATUS_INFO to CHECK_FILE_UPLOAD))
    }

    @Test
    fun `test that the worker returns failure when primary upload node is not retrieved and fails to be created`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(
                checkOrCreateCameraUploadsNodeUseCase(
                    context.getString(R.string.section_photo_sync),
                    CameraUploadFolderType.Primary
                )
            ).thenThrow(RuntimeException())

            val result = underTest.doWork()

            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FINISHED,
                    FINISHED_REASON to CameraUploadsFinishedReason.ERROR_DURING_PROCESS.name
                )
            )
            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
            verify(underTest, never()).setProgress(workDataOf(STATUS_INFO to CHECK_FILE_UPLOAD))
        }

    @Test
    fun `test that the worker returns failure when secondary upload node is not retrieved and fails to be created`() =
        runTest {
            val validSecondaryHandle = 2222L
            setupDefaultCheckConditionMocks()
            whenever(isMediaUploadsEnabledUseCase()).thenReturn(true)
            whenever(isSecondaryFolderSetUseCase()).thenReturn(true)
            whenever(getSecondaryFolderPathUseCase()).thenReturn("secondaryPath")
            whenever(getUploadFolderHandleUseCase(CameraUploadFolderType.Secondary))
                .thenReturn(validSecondaryHandle)
            whenever(
                checkOrCreateCameraUploadsNodeUseCase(
                    context.getString(R.string.section_secondary_media_uploads),
                    CameraUploadFolderType.Secondary
                )
            ).thenThrow(RuntimeException())

            val result = underTest.doWork()

            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FINISHED,
                    FINISHED_REASON to CameraUploadsFinishedReason.ERROR_DURING_PROCESS.name
                )
            )
            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
            verify(underTest, never()).setProgress(workDataOf(STATUS_INFO to CHECK_FILE_UPLOAD))
        }

    @Test
    fun `test that the worker returns failure is backup not initialized`() = runTest {
        setupDefaultCheckConditionMocks()
        whenever(initializeBackupsUseCase()).thenThrow(RuntimeException())

        val result = underTest.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        verify(underTest, never()).setProgress(workDataOf(STATUS_INFO to CHECK_FILE_UPLOAD))
    }

    @Test
    fun `test that the worker returns failure when it fails to create the temporary folder`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(createCameraUploadsTemporaryRootDirectoryUseCase()).thenThrow(RuntimeException())

            val result = underTest.doWork()

            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FINISHED,
                    FINISHED_REASON to CameraUploadsFinishedReason.ERROR_DURING_PROCESS.name
                )
            )
            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
            verify(underTest, never()).setProgress(workDataOf(STATUS_INFO to CHECK_FILE_UPLOAD))
        }

    @Test
    fun `test that the check upload notification is displayed when the worker runs`() = runTest {
        setupDefaultCheckConditionMocks()

        underTest.doWork()

        verify(underTest).setProgress(workDataOf(STATUS_INFO to CHECK_FILE_UPLOAD))
    }

    @Test
    fun `test that worker monitor external events when started`() = runTest {
        setupDefaultCheckConditionMocks()

        underTest.doWork()

        verify(monitorConnectivityUseCase).invoke()
        verify(monitorBatteryInfoUseCase).invoke()
        verify(monitorIsChargingRequiredToUploadContentUseCase).invoke()
        verify(monitorStorageOverQuotaUseCase).invoke()
        verify(monitorNodeUpdatesUseCase).invoke()
    }

    @Test
    fun `test that worker returns failure when connection changed and wifi requirement is not satisfied`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(monitorConnectivityUseCase()).thenReturn(flowOf(true))
            whenever(isWifiNotSatisfiedUseCase()).thenReturn(true)
            whenever(
                getFeatureFlagValueUseCase(DataFeatures.CameraUploadsNotification)
            ).thenReturn(true)

            val afterErrorEventData = workDataOf(
                STATUS_INFO to CameraUploadsWorkerStatusConstant.NO_WIFI_CONNECTION,
            )

            val result = underTest.doWork()

            verify(underTest).setProgress(afterErrorEventData)
            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FINISHED,
                    FINISHED_REASON to CameraUploadsFinishedReason.NETWORK_CONNECTION_REQUIREMENT_NOT_MET.name
                )
            )
            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        }

    @Test
    fun `test that worker is rescheduled when connection changed and wifi requirement is not satisfied`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(monitorConnectivityUseCase()).thenReturn(flowOf(true))
            whenever(isWifiNotSatisfiedUseCase()).thenReturn(true)

            underTest.doWork()

            verify(scheduleCameraUploadUseCase).invoke()
        }

    @Test
    fun `test that doWork does not scan or upload files when wifi requirement is not satisfied`() =
        runTest {
            setupDefaultCheckConditionMocks()
            setupDefaultProcessingFilesConditionMocks(listOf(mock()))
            whenever(monitorConnectivityUseCase()).thenReturn(flowOf(true))
            whenever(isWifiNotSatisfiedUseCase()).thenReturn(true)

            underTest.doWork()

            verify(processCameraUploadsMediaUseCase, never()).invoke(any())
            verifyNoInteractions(uploadCameraUploadsRecordsUseCase)
        }

    @Test
    fun `test that doWork does not scan or upload files when charging requirement is not satisfied`() =
        runTest {
            setupDefaultCheckConditionMocks()
            setupDefaultProcessingFilesConditionMocks(listOf(mock()))
            whenever(monitorBatteryInfoUseCase()).thenReturn(flowOf(BatteryInfo(100, false)))
            whenever(monitorIsChargingRequiredToUploadContentUseCase()).thenReturn(flowOf(true))

            underTest.doWork()

            verify(processCameraUploadsMediaUseCase, never()).invoke(any())
            verifyNoInteractions(uploadCameraUploadsRecordsUseCase)
        }

    @Test
    fun `test that worker returns failure when connection is lost`() = runTest {
        setupDefaultCheckConditionMocks()
        whenever(monitorConnectivityUseCase()).thenReturn(flowOf(false))
        whenever(isWifiNotSatisfiedUseCase()).thenReturn(false)
        whenever(
            getFeatureFlagValueUseCase(DataFeatures.CameraUploadsNotification)
        ).thenReturn(true)
        val afterErrorEventData = workDataOf(
            STATUS_INFO to CameraUploadsWorkerStatusConstant.NO_NETWORK_CONNECTION,
        )

        val result = underTest.doWork()

        verify(underTest).setProgress(afterErrorEventData)
        verify(underTest).setProgress(
            workDataOf(
                STATUS_INFO to FINISHED,
                FINISHED_REASON to CameraUploadsFinishedReason.NETWORK_CONNECTION_REQUIREMENT_NOT_MET.name
            )
        )
        assertThat(result).isEqualTo(ListenableWorker.Result.failure())
    }

    @Test
    fun `test that worker is rescheduled when when connection is lost`() = runTest {
        setupDefaultCheckConditionMocks()
        whenever(monitorConnectivityUseCase()).thenReturn(flowOf(false))

        underTest.doWork()

        verify(scheduleCameraUploadUseCase).invoke()
    }

    @Test
    fun `test that only camera uploads transfer events are being handled`() = runTest {
        setupDefaultCheckConditionMocks()
        val cameraUploadsTransferEvent = TransferEvent.TransferStartEvent(
            mock<Transfer> { on { transferType }.thenReturn(TransferType.CU_UPLOAD) }
        )
        val chatTransferEvent = TransferEvent.TransferStartEvent(
            mock<Transfer> { on { transferType }.thenReturn(TransferType.CHAT_UPLOAD) }
        )
        val generalUploadTransferEvent = TransferEvent.TransferStartEvent(
            mock<Transfer> { on { transferType }.thenReturn(TransferType.GENERAL_UPLOAD) }
        )
        whenever(monitorTransferEventsUseCase()).thenReturn(
            flowOf(cameraUploadsTransferEvent, chatTransferEvent, generalUploadTransferEvent)
        )

        underTest.doWork()

        verify(handleCUTransferEventsUseCase).invoke(events = listOf(cameraUploadsTransferEvent).toTypedArray())
    }

    @Test
    fun `test that no camera uploads transfer events are not handled`() = runTest {
        setupDefaultCheckConditionMocks()
        val chatTransferEvent = TransferEvent.TransferStartEvent(
            mock<Transfer> { on { transferType }.thenReturn(TransferType.CHAT_UPLOAD) }
        )
        val generalUploadTransferEvent = TransferEvent.TransferStartEvent(
            mock<Transfer> { on { transferType }.thenReturn(TransferType.GENERAL_UPLOAD) }
        )
        whenever(monitorTransferEventsUseCase()).thenReturn(
            flowOf(chatTransferEvent, generalUploadTransferEvent)
        )

        underTest.doWork()

        verifyNoInteractions(handleCUTransferEventsUseCase)
    }

    @Ignore("This Test is flaky as it sometimes fails in the Gitlab pipeline. Check the test implementation again")
    @Test
    fun `test that the worker returns failure when the battery level is too low and is not charging`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(monitorBatteryInfoUseCase()).thenReturn(flowOf(BatteryInfo(10, false)))
            whenever(monitorIsChargingRequiredToUploadContentUseCase()).thenReturn(flowOf(false))

            val result = underTest.doWork()

            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FINISHED,
                    FINISHED_REASON to CameraUploadsFinishedReason.BATTERY_LEVEL_TOO_LOW.name
                )
            )
            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        }

    @Ignore("This Test is flaky as it sometimes fails in the Gitlab pipeline. Check the test implementation again")
    @Test
    fun `test that the worker is rescheduled when the battery level is too low and is not charging`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(monitorBatteryInfoUseCase()).thenReturn(flowOf(BatteryInfo(10, false)))
            whenever(monitorIsChargingRequiredToUploadContentUseCase()).thenReturn(flowOf(false))

            underTest.doWork()

            verify(scheduleCameraUploadUseCase).invoke()
        }

    @Ignore("This Test is flaky as it sometimes fails in the Gitlab pipeline. Check the test implementation again")
    @Test
    fun `test that the worker returns failure when the charging requirement is not satisfied`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(monitorBatteryInfoUseCase()).thenReturn(flowOf(BatteryInfo(100, false)))
            whenever(monitorIsChargingRequiredToUploadContentUseCase()).thenReturn(flowOf(true))

            val result = underTest.doWork()

            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FINISHED,
                    FINISHED_REASON to CameraUploadsFinishedReason.DEVICE_CHARGING_REQUIREMENT_NOT_MET.name,
                )
            )
            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        }

    @Test
    fun `test that the worker is rescheduled when the charging requirement is not satisfied`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(monitorBatteryInfoUseCase()).thenReturn(flowOf(BatteryInfo(100, false)))
            whenever(monitorIsChargingRequiredToUploadContentUseCase()).thenReturn(flowOf(true))

            underTest.doWork()

            verify(scheduleCameraUploadUseCase).invoke()
        }

    @Test
    fun `test that worker returns retry when parent node deleted`() =
        runTest {
            setupDefaultCheckConditionMocks()
            val nodeUpdate = NodeUpdate(
                mapOf(
                    mock<Node> {
                        on { id }.thenReturn(NodeId(primaryNodeHandle))
                    } to listOf(NodeChanges.Attributes)
                )
            )
            whenever(monitorNodeUpdatesUseCase()).thenReturn(flowOf(nodeUpdate))
            whenever(
                areCameraUploadsFoldersInRubbishBinUseCase(
                    primaryNodeHandle,
                    secondaryNodeHandle,
                    nodeUpdate
                )
            ).thenReturn(true)

            val result = underTest.doWork()

            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FINISHED,
                    FINISHED_REASON to CameraUploadsFinishedReason.TARGET_NODES_DELETED.name
                )
            )
            assertThat(result).isEqualTo(ListenableWorker.Result.retry())
        }

    @Test
    fun `test that worker returns failure when quota is not enough`() = runTest {
        setupDefaultCheckConditionMocks()
        whenever(isStorageOverQuotaUseCase.invoke()).thenReturn(true)

        val result = underTest.doWork()

        verify(underTest).setProgress(
            workDataOf(
                STATUS_INFO to FINISHED,
                FINISHED_REASON to CameraUploadsFinishedReason.ACCOUNT_STORAGE_OVER_QUOTA.name
            )
        )
        assertThat(result).isEqualTo(ListenableWorker.Result.failure())
    }

    @Test
    fun `test that worker returns success when the camera uploads status is SHOW_REGULAR_BUSINESS_ACCOUNT_PROMPT`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(checkEnableCameraUploadsStatusUseCase.invoke()).thenReturn(
                EnableCameraUploadsStatus.SHOW_REGULAR_BUSINESS_ACCOUNT_PROMPT
            )

            val result = underTest.doWork()
            assertThat(result).isEqualTo(ListenableWorker.Result.success())
        }

    @Test
    fun `test that worker returns failure when the camera uploads status is SHOW_SUSPENDED_BUSINESS_ACCOUNT_PROMPT`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(checkEnableCameraUploadsStatusUseCase.invoke()).thenReturn(
                EnableCameraUploadsStatus.SHOW_SUSPENDED_BUSINESS_ACCOUNT_PROMPT
            )

            val result = underTest.doWork()

            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FINISHED,
                    FINISHED_REASON to CameraUploadsFinishedReason.BUSINESS_ACCOUNT_EXPIRED.name
                )
            )
            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        }

    @Test
    fun `test that worker returns failure when the camera uploads status is SHOW_SUSPENDED_PRO_FLEXI_BUSINESS_ACCOUNT_PROMPT`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(checkEnableCameraUploadsStatusUseCase.invoke()).thenReturn(
                EnableCameraUploadsStatus.SHOW_SUSPENDED_PRO_FLEXI_BUSINESS_ACCOUNT_PROMPT
            )

            val result = underTest.doWork()

            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FINISHED,
                    FINISHED_REASON to CameraUploadsFinishedReason.BUSINESS_ACCOUNT_EXPIRED.name
                )
            )
            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        }

    @Test
    fun `test that worker returns failure when the camera uploads status is SHOW_SUSPENDED_MASTER_BUSINESS_ACCOUNT_PROMPT`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(checkEnableCameraUploadsStatusUseCase.invoke()).thenReturn(
                EnableCameraUploadsStatus.SHOW_SUSPENDED_MASTER_BUSINESS_ACCOUNT_PROMPT
            )

            val result = underTest.doWork()

            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FINISHED,
                    FINISHED_REASON to CameraUploadsFinishedReason.BUSINESS_ACCOUNT_EXPIRED.name
                )
            )
            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        }

    @Test
    fun `test that worker is rescheduled when quota is not enough`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(isStorageOverQuotaUseCase.invoke()).thenReturn(true)

            underTest.doWork()

            verify(scheduleCameraUploadUseCase).invoke()
        }

    @Test
    fun `test that worker returns failure primary local folder path is not valid`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(isPrimaryFolderPathValidUseCase(primaryLocalPath)).thenReturn(false)

            val result = underTest.doWork()

            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        }

    @Test
    fun `test that worker is disabled when primary folder path is not valid`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(isPrimaryFolderPathValidUseCase(primaryLocalPath)).thenReturn(false)

            underTest.doWork()

            verify(disableCameraUploadsUseCase).invoke()
        }

    @Test
    fun `test that the worker is disabled when required permissions are not granted`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(hasMediaPermissionUseCase()).thenReturn(false)

            underTest.doWork()

            verify(disableCameraUploadsUseCase).invoke()
        }

    @Test
    fun `test that the CU is scheduled when the worker complete with success`() =
        runTest {
            setupDefaultCheckConditionMocks()

            val result = underTest.doWork()

            verify(scheduleCameraUploadUseCase).invoke()
            assertThat(result).isEqualTo(ListenableWorker.Result.success())
        }

    @Test
    fun `test that the temporary folder is deleted when the worker complete with success`() =
        runTest {
            setupDefaultCheckConditionMocks()

            val result = underTest.doWork()

            verify(deleteCameraUploadsTemporaryRootDirectoryUseCase).invoke()
            assertThat(result).isEqualTo(ListenableWorker.Result.success())
        }

    @Test
    fun `test that all transfers are cancelled when the worker complete with failure`() =
        runTest {
            setupDefaultCheckConditionMocks()
            val fakeFlow = MutableStateFlow(true)
            val size = 2L // in MB
            val record = mock<CameraUploadsRecord> {
                on { folderType }.thenReturn(CameraUploadFolderType.Primary)
                on { fileSize }.thenReturn(size * 1024 * 1024)
            }
            val list = listOf(record)
            setupDefaultProcessingFilesConditionMocks(list)
            whenever(fileSystemRepository.doesFileExist(record.filePath)).thenReturn(true)

            val uploadTag = 100
            val transfer = mock<Transfer> {
                on { tag }.thenReturn(uploadTag)
                on { isFinished }.thenReturn(false)
            }
            val toUploadEvent = CameraUploadsTransferProgress.ToUpload(
                record = record,
                transferEvent = TransferEvent.TransferStartEvent(transfer = transfer),
            )
            val flow = channelFlow {
                send(toUploadEvent)
                fakeFlow.emit(false)
            }
            whenever(monitorConnectivityUseCase()).thenReturn(fakeFlow)
            whenever(getTransferByTagUseCase(uploadTag)).thenReturn(transfer)
            whenever(
                uploadCameraUploadsRecordsUseCase(
                    list,
                    NodeId(primaryNodeHandle),
                    NodeId(secondaryNodeHandle),
                    tempPath
                )
            ).thenReturn(flow)

            underTest.doWork()

            verify(cancelTransferByTagUseCase).invoke(uploadTag)
            verify(clearCameraUploadsInProgressTransfersUseCase).invoke()
        }

    @Test
    fun `test that no child jobs are running when the worker complete`() =
        runTest {
            setupDefaultCheckConditionMocks()

            val result = underTest.doWork()

            assertThat(result).isEqualTo(ListenableWorker.Result.success())
        }

    @Test
    fun `test that the interrupted backup is sent when the worker complete with failure`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(isPrimaryFolderPathValidUseCase(primaryLocalPath)).thenReturn(false)
            whenever(isConnectedToInternetUseCase()).thenReturn(true)

            val result = underTest.doWork()

            verify(updateCameraUploadsBackupStatesUseCase)
                .invoke(backupState = BackupState.TEMPORARILY_DISABLED, force = true)
            verify(updateCameraUploadsBackupHeartbeatStatusUseCase)
                .invoke(eq(HeartbeatStatus.INACTIVE), any())
            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        }

    @Test
    fun `test that the up-to-date backup state is sent when the worker complete with success`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(isConnectedToInternetUseCase()).thenReturn(true)

            val result = underTest.doWork()

            verify(updateCameraUploadsBackupHeartbeatStatusUseCase)
                .invoke(eq(HeartbeatStatus.UP_TO_DATE), any())
            assertThat(result).isEqualTo(ListenableWorker.Result.success())
        }

    @Test
    fun `test that the interrupted backup is not sent when the worker complete with failure and no internet connection`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(isPrimaryFolderPathValidUseCase(primaryLocalPath)).thenReturn(false)
            whenever(isConnectedToInternetUseCase()).thenReturn(false)

            val result = underTest.doWork()

            verify(updateCameraUploadsBackupStatesUseCase, never())
                .invoke(eq(BackupState.TEMPORARILY_DISABLED), any())
            verify(updateCameraUploadsBackupHeartbeatStatusUseCase, never())
                .invoke(eq(HeartbeatStatus.INACTIVE), any())
            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        }

    @Test
    fun `test that the up-to-date backup state is not sent when the worker complete with success and no internet connection`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(isConnectedToInternetUseCase()).thenReturn(false)

            val result = underTest.doWork()

            verify(updateCameraUploadsBackupStatesUseCase, never()).invoke(any(), any())
            verify(updateCameraUploadsBackupHeartbeatStatusUseCase, never())
                .invoke(eq(HeartbeatStatus.UP_TO_DATE), any())
            assertThat(result).isEqualTo(ListenableWorker.Result.success())
        }

    @Test
    fun `test that cleanup operations are not executed even when worker is cancelled`() =
        runTest {
            setupDefaultCheckConditionMocks()

            // Setup upload scenario with a blocking flow to allow cancellation
            val record = mock<CameraUploadsRecord> {
                on { filePath }.thenReturn("test/path")
                on { type }.thenReturn(CameraUploadsRecordType.TYPE_PHOTO)
                on { tempFilePath }.thenReturn("temp/path")
                on { folderType }.thenReturn(CameraUploadFolderType.Primary)
                on { fileSize }.thenReturn(1024L)
                on { mediaId }.thenReturn(1L)
            }
            val list = listOf(record)
            setupDefaultProcessingFilesConditionMocks(list)
            whenever(fileSystemRepository.doesFileExist(record.filePath)).thenReturn(true)
            val uploadFlow = flow<CameraUploadsTransferProgress> {
                emit(
                    CameraUploadsTransferProgress.ToUpload(
                        record,
                        TransferEvent.TransferStartEvent(mock())
                    )
                )
                awaitCancellation()
            }
            whenever(uploadCameraUploadsRecordsUseCase.invoke(any(), any(), any(), any()))
                .thenReturn(uploadFlow)
            val workerJob = launch {
                underTest.doWork()
            }
            advanceTimeBy(500)
            workerJob.cancelAndJoin()
            verifyNoInteractions(
                deleteCameraUploadsTemporaryRootDirectoryUseCase,
                scheduleCameraUploadUseCase
            )
            verify(clearCameraUploadsInProgressTransfersUseCase).invoke()
        }

    @Test
    fun `test that the worker returns failure when local folder conflicts with sync or backup`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(hasLocalFolderConflictWithSyncUseCase(primaryLocalPath)).thenReturn(true)

            val result = underTest.doWork()

            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FINISHED,
                    FINISHED_REASON to CameraUploadsFinishedReason.FOLDER_CONFLICT_WITH_SYNC_OR_BACKUP.name
                )
            )
            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FOLDER_CONFLICT_WITH_SYNC_OR_BACKUP,
                    CONFLICT_BACKUP_NAME to "",
                    CONFLICT_FOLDER_NAME to "primaryPath",
                    CONFLICT_IS_LOCAL to true,
                )
            )
            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        }

    @Test
    fun `test that the worker returns failure when remote folder conflicts with sync or backup`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(getSyncOrBackupFolderUsageUseCase(any()))
                .thenReturn(FolderUsageResult.UsedBySyncOrBackup())

            val result = underTest.doWork()

            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FINISHED,
                    FINISHED_REASON to CameraUploadsFinishedReason.FOLDER_CONFLICT_WITH_SYNC_OR_BACKUP.name
                )
            )
            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FOLDER_CONFLICT_WITH_SYNC_OR_BACKUP,
                    CONFLICT_BACKUP_NAME to "",
                    CONFLICT_FOLDER_NAME to "",
                    CONFLICT_IS_LOCAL to false,
                )
            )
            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        }

    @Test
    fun `test that camera uploads is not disabled when folder conflict is detected`() = runTest {
        setupDefaultCheckConditionMocks()
        whenever(hasLocalFolderConflictWithSyncUseCase(primaryLocalPath)).thenReturn(true)

        underTest.doWork()

        verify(disableCameraUploadsUseCase, never()).invoke()
    }

    @Test
    fun `test that camera uploads is not rescheduled when folder conflict is detected`() = runTest {
        setupDefaultCheckConditionMocks()
        whenever(hasLocalFolderConflictWithSyncUseCase(primaryLocalPath)).thenReturn(true)

        underTest.doWork()

        verify(scheduleCameraUploadUseCase, never()).invoke()
    }

    @Test
    fun `test that the worker checks secondary folder for conflicts when media uploads is enabled`() =
        runTest {
            val validSecondaryHandle = 2222L
            setupDefaultCheckConditionMocks()
            whenever(isMediaUploadsEnabledUseCase()).thenReturn(true)
            whenever(isSecondaryFolderSetUseCase()).thenReturn(true)
            whenever(getSecondaryFolderPathUseCase()).thenReturn("secondaryPath")
            whenever(getUploadFolderHandleUseCase(CameraUploadFolderType.Secondary))
                .thenReturn(validSecondaryHandle)

            underTest.doWork()

            verify(hasLocalFolderConflictWithSyncUseCase).invoke(primaryLocalPath)
            verify(hasLocalFolderConflictWithSyncUseCase).invoke("secondaryPath")
            verify(getSyncOrBackupFolderUsageUseCase, times(2)).invoke(any())
        }

    @Test
    fun `test that the worker returns failure when secondary local folder conflicts with sync or backup`() =
        runTest {
            setupDefaultCheckConditionMocks()
            whenever(isMediaUploadsEnabledUseCase()).thenReturn(true)
            whenever(isSecondaryFolderSetUseCase()).thenReturn(true)
            whenever(getSecondaryFolderPathUseCase()).thenReturn("secondaryPath")
            whenever(getUploadFolderHandleUseCase(CameraUploadFolderType.Secondary))
                .thenReturn(secondaryNodeHandle)
            whenever(hasLocalFolderConflictWithSyncUseCase("secondaryPath")).thenReturn(true)

            val result = underTest.doWork()

            verify(underTest).setProgress(
                workDataOf(
                    STATUS_INFO to FINISHED,
                    FINISHED_REASON to CameraUploadsFinishedReason.FOLDER_CONFLICT_WITH_SYNC_OR_BACKUP.name
                )
            )
            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
        }

    @Test
    fun `test that cleanup operations are executed when the worker is cancelled after a foreground service timeout`() =
        runTest {
            setupDefaultCheckConditionMocks()
            doReturn(STOP_REASON_TIMEOUT).whenever(underTest).stopReason
            val record = mock<CameraUploadsRecord> {
                on { filePath }.thenReturn("test/path")
                on { type }.thenReturn(CameraUploadsRecordType.TYPE_PHOTO)
                on { tempFilePath }.thenReturn("temp/path")
                on { folderType }.thenReturn(CameraUploadFolderType.Primary)
                on { fileSize }.thenReturn(1024L)
                on { mediaId }.thenReturn(1L)
            }
            setupDefaultProcessingFilesConditionMocks(listOf(record))
            whenever(fileSystemRepository.doesFileExist(record.filePath)).thenReturn(true)
            val uploadFlow = flow<CameraUploadsTransferProgress> {
                emit(
                    CameraUploadsTransferProgress.ToUpload(
                        record,
                        TransferEvent.TransferStartEvent(mock())
                    )
                )
                awaitCancellation()
            }
            whenever(uploadCameraUploadsRecordsUseCase.invoke(any(), any(), any(), any()))
                .thenReturn(uploadFlow)
            val workerJob = launch { underTest.doWork() }
            advanceTimeBy(500)

            workerJob.cancelAndJoin()

            verify(deleteCameraUploadsTemporaryRootDirectoryUseCase).invoke()
        }

    @Test
    fun `test that the worker returns retry when finalization exceeds the timeout after a foreground service timeout`() =
        runTest {
            setupDefaultCheckConditionMocks()
            doReturn(STOP_REASON_TIMEOUT).whenever(underTest).stopReason
            // WorkManager resolves these on a real background executor. While the worker awaits
            // them the test scheduler is idle and free to advance virtual time past the 5s
            // finalization timeout before finalization is even entered.
            doReturn(Futures.immediateFuture<Void?>(null))
                .whenever(underTest).setForegroundAsync(any())
            doReturn(Futures.immediateFuture<Void?>(null))
                .whenever(underTest).setProgressAsync(any())
            var finalizationCancelled = false
            whenever(deleteCameraUploadsTemporaryRootDirectoryUseCase()) doSuspendableAnswer {
                try {
                    awaitCancellation()
                } catch (e: CancellationException) {
                    finalizationCancelled = true
                    throw e
                }
            }

            val result = underTest.doWork()

            assertThat(finalizationCancelled).isTrue()
            assertThat(result).isEqualTo(ListenableWorker.Result.retry())
        }

    private companion object {
        const val COPY_FILE_SIZE = 2L * 1024 * 1024
    }
}
