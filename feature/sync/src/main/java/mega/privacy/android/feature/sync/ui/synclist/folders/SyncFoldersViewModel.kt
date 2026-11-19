package mega.privacy.android.feature.sync.ui.synclist.folders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import mega.privacy.android.domain.entity.backup.Backup
import mega.privacy.android.domain.entity.backup.BackupInfoType
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsStatusInfo
import mega.privacy.android.domain.exception.ResourceAlreadyExistsMegaException
import mega.privacy.android.domain.usecase.GetCompleteFolderInfoUseCase
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.GetNodePathByIdUseCase
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import mega.privacy.android.domain.usecase.account.IsStorageOverQuotaUseCase
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetCameraUploadsBackupUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetMediaUploadsBackupUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetPrimaryFolderNodeUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetPrimaryFolderPathUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetPrimarySyncHandleUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetSecondaryFolderNodeUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetSecondaryFolderPathUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetSecondarySyncHandleUseCase
import mega.privacy.android.domain.usecase.camerauploads.MonitorCameraUploadsSettingsActionsUseCase
import mega.privacy.android.domain.usecase.camerauploads.MonitorCameraUploadsStatusInfoUseCase
import mega.privacy.android.domain.usecase.environment.GetBackgroundExecutionStateUseCase
import mega.privacy.android.domain.usecase.environment.GetBatteryInfoUseCase
import mega.privacy.android.domain.usecase.environment.MonitorBatteryInfoUseCase
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.node.MoveDeconfiguredBackupNodesUseCase
import mega.privacy.android.domain.usecase.node.RemoveDeconfiguredBackupNodesUseCase
import mega.privacy.android.feature.sync.domain.entity.SyncStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncCardProgressUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.ChangeSyncLocalRootUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.MonitorSyncStalledIssuesUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.MonitorSyncsUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.PauseSyncByUserUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.PauseSyncUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.RefreshSyncUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.RemoveFolderPairUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.ResumeSyncByUserUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.ResumeSyncUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.ClearSelectedMegaFolderUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.MonitorSelectedMegaFolderUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.MonitorSyncPauseReasonUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.MonitorSyncPauseReasonUseCase.Companion.LOW_BATTERY_LEVEL
import mega.privacy.android.feature.sync.domain.usecase.sync.option.SetUserPausedSyncUseCase
import mega.privacy.android.feature.sync.ui.mapper.sync.SyncUiItemMapper
import mega.privacy.android.feature.sync.ui.model.StopBackupOption
import mega.privacy.android.feature.sync.ui.model.SyncUiItem
import mega.privacy.android.feature.sync.ui.progress.TOGGLE_SETTLE_TIMEOUT
import mega.privacy.android.feature.sync.ui.progress.TOGGLE_TAP_GUARD
import mega.privacy.android.shared.resources.R as sharedResR
import timber.log.Timber
import kotlin.time.Duration.Companion.seconds
import javax.inject.Inject

@HiltViewModel
internal class SyncFoldersViewModel @Inject constructor(
    private val syncUiItemMapper: SyncUiItemMapper,
    private val removeFolderPairUseCase: RemoveFolderPairUseCase,
    private val monitorSyncsUseCase: MonitorSyncsUseCase,
    private val resumeSyncUseCase: ResumeSyncUseCase,
    private val pauseSyncUseCase: PauseSyncUseCase,
    private val monitorStalledIssuesUseCase: MonitorSyncStalledIssuesUseCase,
    private val setUserPausedSyncsUseCase: SetUserPausedSyncUseCase,
    private val refreshSyncUseCase: RefreshSyncUseCase,
    private val getBatteryInfoUseCase: GetBatteryInfoUseCase,
    private val monitorBatteryInfoUseCase: MonitorBatteryInfoUseCase,
    private val getNodeByIdUseCase: GetNodeByIdUseCase,
    private val getNodePathByIdUseCase: GetNodePathByIdUseCase,
    private val getCompleteFolderInfoUseCase: GetCompleteFolderInfoUseCase,
    private val isStorageOverQuotaUseCase: IsStorageOverQuotaUseCase,
    private val monitorAccountDetailUseCase: MonitorAccountDetailUseCase,
    private val getRootNodeUseCase: GetRootNodeUseCase,
    private val moveDeconfiguredBackupNodesUseCase: MoveDeconfiguredBackupNodesUseCase,
    private val removeDeconfiguredBackupNodesUseCase: RemoveDeconfiguredBackupNodesUseCase,
    private val getCameraUploadsBackupUseCase: GetCameraUploadsBackupUseCase,
    private val getMediaUploadsBackupUseCase: GetMediaUploadsBackupUseCase,
    private val monitorCameraUploadsSettingsActionsUseCase: MonitorCameraUploadsSettingsActionsUseCase,
    private val monitorCameraUploadsStatusInfoUseCase: MonitorCameraUploadsStatusInfoUseCase,
    private val getPrimaryFolderNodeUseCase: GetPrimaryFolderNodeUseCase,
    private val getPrimaryFolderPathUseCase: GetPrimaryFolderPathUseCase,
    private val getSecondaryFolderNodeUseCase: GetSecondaryFolderNodeUseCase,
    private val getSecondaryFolderPathUseCase: GetSecondaryFolderPathUseCase,
    private val monitorNodeUpdatesUseCase: MonitorNodeUpdatesUseCase,
    private val getPrimarySyncHandleUseCase: GetPrimarySyncHandleUseCase,
    private val getSecondarySyncHandleUseCase: GetSecondarySyncHandleUseCase,
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val changeSyncLocalRootUseCase: ChangeSyncLocalRootUseCase,
    private val monitorSelectedMegaFolderUseCase: MonitorSelectedMegaFolderUseCase,
    private val clearSelectedMegaFolderUseCase: ClearSelectedMegaFolderUseCase,
    private val monitorSyncPauseReasonUseCase: MonitorSyncPauseReasonUseCase,
    private val monitorSyncCardProgressUseCase: MonitorSyncCardProgressUseCase,
    private val pauseSyncByUserUseCase: PauseSyncByUserUseCase,
    private val resumeSyncByUserUseCase: ResumeSyncByUserUseCase,
    private val getBackgroundExecutionStateUseCase: GetBackgroundExecutionStateUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SyncFoldersUiState(persistentListOf()))
    val uiState: StateFlow<SyncFoldersUiState> = _uiState.asStateFlow()

    private var loadSyncsJob: Job? = null
    private var backgroundExecutionStateJob: Job? = null
    private val pauseJobs = mutableMapOf<Long, Job>()

    init {
        viewModelScope.launch {
            runCatching {
                _uiState.update { state -> state.copy(isLoading = true) }
                refreshSyncUseCase()
            }.onSuccess {
                loadSyncs()
            }.onFailure {
                _uiState.update { state -> state.copy(isLoading = false) }
                Timber.e(it)
            }
        }

        getAndMonitorBatteryInfo()

        viewModelScope.launch {
            monitorSyncPauseReasonUseCase()
                .distinctUntilChanged()
                .catch { Timber.e(it) }
                .collect { reason ->
                    _uiState.update { state -> state.copy(syncPauseReason = reason) }
                }
        }

        viewModelScope.launch {
            monitorSyncCardProgressUseCase()
                .catch { Timber.e(it) }
                .collect { cardProgress ->
                    _uiState.update { state ->
                        state.copy(cardProgress = cardProgress.toImmutableMap())
                    }
                }
        }

        viewModelScope.launch {
            monitorAccountDetailUseCase()
                .catch { Timber.e(it) }
                .collect {
                    checkOverQuotaStatus()
                    onSyncRefresh()
                }
        }

        viewModelScope.launch {
            monitorCameraUploadsSettingsActionsUseCase()
                .catch { Timber.e(it) }
                .collect { loadSyncs() }
        }

        viewModelScope.launch {
            monitorNodeUpdatesUseCase()
                .catch { Timber.e(it) }
                .collect { updatedNodes ->
                    val handles =
                        setOf(getPrimarySyncHandleUseCase(), getSecondarySyncHandleUseCase())
                    updatedNodes.changes.keys.find {
                        handles.contains(it.id.longValue)
                    }?.run { loadSyncs() }
                }
        }

        viewModelScope.launch {
            monitorConnectivityUseCase()
                .catch { Timber.e(it) }
                .collect {
                    onSyncRefresh()
                }
        }

        viewModelScope.launch {
            val value = runCatching { getFeatureFlagValueUseCase(ApiFeatures.SyncExclusions) }
                .onFailure { Timber.e(it) }
                .getOrDefault(false)
            _uiState.update { state -> state.copy(isExclusionsEnabled = value) }
        }

        viewModelScope.launch {
            val value = runCatching { getFeatureFlagValueUseCase(ApiFeatures.SyncProgress) }
                .onFailure { Timber.e(it) }
                .getOrDefault(false)
            _uiState.update { state -> state.copy(isSyncProgressEnabled = value) }
        }

        viewModelScope.launch {
            monitorSelectedMegaFolderUseCase().catch {
                Timber.e(it)
            }.distinctUntilChanged().collect {
                if (it != null) {
                    Timber.d("Selected mega folder: ${it.id}")
                    // Hide stop-backup dialog before closing the mega picker so returning from the
                    // picker does not briefly flash the confirmation dialog.
                    _uiState.update { state ->
                        state.copy(showConfirmRemoveSyncFolderDialog = false)
                    }
                    handleAction(
                        SyncFoldersAction.OnRemoveBackupFolderDialogConfirmed(
                            StopBackupOption.MOVE,
                            it
                        )
                    )
                }
            }
        }
    }

    private fun loadSyncs() {
        loadSyncsJob?.cancel()
        loadSyncsJob = combine(
            flow = processSyncsFlow(),
            flow2 = processCameraUploadsFlow()
        ) { syncs, cameraUploadsBackup ->
            _uiState.update {
                it.copy(
                    syncUiItems = (cameraUploadsBackup + syncs.first).toImmutableList(),
                    isRefreshing = false,
                    isLoading = false,
                    stalledIssueCount = syncs.second
                )
            }
        }.catch { Timber.e(it) }.launchIn(viewModelScope)
    }

    private fun processSyncsFlow() = combine(
        monitorSyncsUseCase()
            .map(syncUiItemMapper::invoke)
            .distinctUntilChanged(),
        monitorStalledIssuesUseCase()
            .onStart { emit(emptyList()) }
            .distinctUntilChanged()
    ) { syncs, stalledIssues ->
        val syncUiItems = syncs.map { sync ->
            val folderInfo = getCompleteFolderInfoUseCase(sync.megaStorageNodeId)
            val hasStalledIssue = stalledIssues.any { it.syncId == sync.id }
            sync.copy(
                hasStalledIssues = hasStalledIssue,
                expanded = _uiState.value.syncUiItems.firstOrNull { it.id == sync.id }?.expanded == true,
                numberOfFiles = folderInfo?.numOfFiles ?: 0,
                numberOfFolders = folderInfo?.numOfFolders ?: 0,
                totalSizeInBytes = folderInfo?.totalSizeInBytes ?: 0L,
                creationTime = folderInfo?.creationTime ?: 0L,
            )
        }
        syncUiItems to stalledIssues.size
    }.catch {
        Timber.e(it)
    }


    private fun processCameraUploadsFlow() = monitorCameraUploadsStatusInfoUseCase()
        .onStart { emit(CameraUploadsStatusInfo.Unknown) }
        .distinctUntilChanged()
        .map { cuStatusInfo ->
            buildList {
                getCameraUploadsOrMediaUploadsSyncUiItem(
                    cameraUploadsOrMediaUploadsBackup = getCameraUploadsBackupUseCase(),
                    cuStatusInfo = cuStatusInfo,
                )?.let { add(it) }
                getCameraUploadsOrMediaUploadsSyncUiItem(
                    cameraUploadsOrMediaUploadsBackup = getMediaUploadsBackupUseCase(),
                    cuStatusInfo = cuStatusInfo,
                )?.let { add(it) }
            }
        }.catch { Timber.e(it) }

    private suspend fun getCameraUploadsOrMediaUploadsSyncUiItem(
        cameraUploadsOrMediaUploadsBackup: Backup?,
        cuStatusInfo: CameraUploadsStatusInfo,
    ): SyncUiItem? {
        return cameraUploadsOrMediaUploadsBackup?.let { backup ->
            runCatching {
                val node = when (backup.backupInfoType) {
                    BackupInfoType.CAMERA_UPLOADS -> getPrimaryFolderNodeUseCase()
                    BackupInfoType.MEDIA_UPLOADS -> getSecondaryFolderNodeUseCase()
                    else -> getNodeByIdUseCase(backup.targetNode)
                } ?: return null
                val localPath = when (backup.backupInfoType) {
                    BackupInfoType.CAMERA_UPLOADS -> getPrimaryFolderPathUseCase()
                    BackupInfoType.MEDIA_UPLOADS -> getSecondaryFolderPathUseCase()
                    else -> backup.localFolder
                }

                val megaStoragePath = getNodePathByIdUseCase(node.id)
                val folderInfo = getCompleteFolderInfoUseCase(node.id)
                val expanded =
                    _uiState.value.syncUiItems.firstOrNull { it.id == backup.backupId }?.expanded == true

                syncUiItemMapper(cuBackup = backup, cuStatusInfo = cuStatusInfo).copy(
                    hasStalledIssues = false,
                    expanded = expanded,
                    numberOfFiles = folderInfo?.numOfFiles ?: 0,
                    numberOfFolders = folderInfo?.numOfFolders ?: 0,
                    totalSizeInBytes = folderInfo?.totalSizeInBytes ?: 0L,
                    creationTime = folderInfo?.creationTime ?: 0L,
                    deviceStoragePath = localPath,
                    megaStoragePath = megaStoragePath,
                    megaStorageNodeId = node.id
                )
            }.getOrNull()
        }
    }

    private fun checkOverQuotaStatus() {
        viewModelScope.launch {
            runCatching {
                isStorageOverQuotaUseCase()
            }.onSuccess { isStorageOverQuota ->
                _uiState.update {
                    it.copy(
                        isStorageOverQuota = isStorageOverQuota,
                    )
                }
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    private fun getAndMonitorBatteryInfo() {
        viewModelScope.launch {
            monitorBatteryInfoUseCase()
                .onStart { emit(getBatteryInfoUseCase()) }
                .catch { Timber.e(it) }
                .collect { batteryInfo ->
                    _uiState.update { state ->
                        state.copy(isLowBatteryLevel = batteryInfo.level < LOW_BATTERY_LEVEL && !batteryInfo.isCharging)
                    }
                }
        }
    }

    fun handleAction(action: SyncFoldersAction) {
        when (action) {
            is SyncFoldersAction.CardExpanded -> {
                val syncUiItem = action.syncUiItem
                val expanded = action.expanded

                _uiState.update { state ->
                    state.copy(syncUiItems = _uiState.value.syncUiItems.map {
                        if (it.id == syncUiItem.id) {
                            it.copy(expanded = expanded)
                        } else {
                            it
                        }
                    }.toImmutableList())
                }
            }

            is SyncFoldersAction.RemoveFolderClicked -> {
                Timber.d("Remove folder clicked: ${action.syncUiItem}")
                _uiState.update { state ->
                    state.copy(
                        showConfirmRemoveSyncFolderDialog = true,
                        syncUiItemToRemove = action.syncUiItem
                    )
                }
            }

            is SyncFoldersAction.OnRemoveSyncFolderDialogConfirmed -> {
                viewModelScope.launch {
                    uiState.value.syncUiItemToRemove?.let { syncUiItemToRemove ->
                        runCatching {
                            removeFolderPairUseCase(syncUiItemToRemove.id)
                        }.onSuccess {
                            _uiState.update { state -> state.copy(snackbarMessage = sharedResR.string.sync_snackbar_message_confirm_sync_stopped) }
                        }.onFailure {
                            Timber.e(it)
                        }
                    }
                }
                dismissConfirmRemoveSyncFolderDialog()
            }

            is SyncFoldersAction.OnRemoveBackupFolderDialogConfirmed -> {
                viewModelScope.launch {
                    Timber.d("Sync Ui Item to remove: ${uiState.value.syncUiItemToRemove?.id}")
                    uiState.value.syncUiItemToRemove?.let { syncUiItemToRemove ->
                        syncUiItemToRemove.apply {
                            runCatching {
                                when (action.stopBackupOption) {
                                    StopBackupOption.MOVE -> {
                                        val destinationFolderId =
                                            action.selectedFolder?.id ?: getRootNodeUseCase()?.id
                                        val destinationFolderName = action.selectedFolder?.name
                                            ?: getRootNodeUseCase()?.name
                                        destinationFolderId?.let { folderId ->
                                            Timber.d("Moving deconfigured backup nodes to folder with id: $folderId")
                                            moveDeconfiguredBackupNodesUseCase(
                                                deconfiguredBackupRoot = megaStorageNodeId,
                                                backupDestination = folderId,
                                            )
                                            removeFolderPairUseCase(syncUiItemToRemove.id)
                                            clearSelectedMegaFolderUseCase()
                                            _uiState.update { state ->
                                                state.copy(
                                                    snackbarMessage = sharedResR.string.sync_snackbar_message_confirm_backup_moved,
                                                    showConfirmRemoveSyncFolderDialog = false,
                                                    syncUiItemToRemove = null,
                                                    movedFolderName = destinationFolderName ?: ""
                                                )
                                            }
                                        }
                                    }

                                    StopBackupOption.DELETE -> {
                                        removeDeconfiguredBackupNodesUseCase(
                                            deconfiguredBackupRoot = megaStorageNodeId,
                                        )
                                        removeFolderPairUseCase(syncUiItemToRemove.id)
                                        clearSelectedMegaFolderUseCase()
                                        _uiState.update { state ->
                                            state.copy(
                                                snackbarMessage = sharedResR.string.sync_snackbar_message_confirm_backup_deleted,
                                                showConfirmRemoveSyncFolderDialog = false,
                                                syncUiItemToRemove = null
                                            )
                                        }
                                    }
                                }
                            }.onFailure {
                                if (it is ResourceAlreadyExistsMegaException) {
                                    _uiState.update { state ->
                                        state.copy(
                                            snackbarMessage = sharedResR.string.create_new_folder_dialog_error_existing_folder,
                                            showConfirmRemoveSyncFolderDialog = false,
                                            syncUiItemToRemove = null
                                        )
                                    }
                                } else {
                                    removeFolderPairUseCase(syncUiItemToRemove.id)
                                    clearSelectedMegaFolderUseCase()
                                    _uiState.update { state ->
                                        state.copy(
                                            snackbarMessage = sharedResR.string.sync_snackbar_message_confirm_backup_stopped,
                                            showConfirmRemoveSyncFolderDialog = false,
                                            syncUiItemToRemove = null
                                        )
                                    }
                                    Timber.e(it)
                                }
                            }
                        }
                    }
                }
            }

            is SyncFoldersAction.OnRemoveFolderDialogDismissed -> {
                dismissConfirmRemoveSyncFolderDialog()
            }

            is SyncFoldersAction.OnStopBackupMoveDestinationSelectionStarted -> {
                // Hide the dialog without clearing syncUiItemToRemove, which is still needed to
                // complete the move once a destination is selected. See AND-22622.
                _uiState.update { it.copy(showConfirmRemoveSyncFolderDialog = false) }
            }

            is SyncFoldersAction.PauseRunClicked -> {
                // Read before the launch, so that the tap acts on the action that the card
                // label showed and not on a later map.
                val pauseAction =
                    _uiState.value.visibleCardProgress.progressOf(action.syncUiItem)?.pauseAction
                if (pauseAction != null) {
                    pauseOrResumeByUser(action.syncUiItem.id, pauseAction)
                } else {
                    viewModelScope.launch {
                        runCatching {
                            pauseOrResumeBySyncStatus(action.syncUiItem)
                        }.onFailure {
                            Timber.e(it)
                        }
                    }
                }
            }

            is SyncFoldersAction.SnackBarShown -> {
                _uiState.update { state ->
                    state.copy(snackbarMessage = null, movedFolderName = null)
                }
            }

            is SyncFoldersAction.LocalFolderSelected -> {
                viewModelScope.launch {
                    runCatching {
                        changeSyncLocalRootUseCase(
                            folderPairId = action.syncUiItem.id,
                            newLocalPath = action.uri.toString(),
                        )
                        resumeSyncUseCase(action.syncUiItem.id)
                    }.onFailure {
                        Timber.e(it)
                    }
                }
            }

        }
    }

    /**
     * Shows the opposite action on the card at once, because the SDK reports no result for a sync
     * pause and the card progress is throttled. A tap for a sync whose request runs or settles, or
     * within [TOGGLE_TAP_GUARD] of the previous tap, is ignored.
     */
    private fun pauseOrResumeByUser(syncId: Long, shown: SyncPauseAction) {
        if (pauseJobs[syncId]?.isActive == true) return
        val target = shown.opposite()
        pauseJobs[syncId] = viewModelScope.launch {
            // The child keeps the job active, because the request and the settle can end in a few ms.
            launch { delay(TOGGLE_TAP_GUARD) }
            setPauseTarget(syncId, target)
            try {
                runCatching {
                    when (shown) {
                        SyncPauseAction.Pause -> pauseSyncByUserUseCase(syncId)
                        SyncPauseAction.Resume -> resumeSyncByUserUseCase(syncId)
                    }
                }.onSuccess { isWritten ->
                    if (isWritten) awaitCardPauseAction(syncId, target)
                }.onFailure {
                    Timber.e(it)
                }
            } finally {
                setPauseTarget(syncId, null)
            }
        }
    }

    /** Waits for the card progress; the request alone does not prove that the sync changed state. */
    private suspend fun awaitCardPauseAction(syncId: Long, target: SyncPauseAction) {
        val settled = withTimeoutOrNull(TOGGLE_SETTLE_TIMEOUT) {
            _uiState.first { it.cardProgress[syncId]?.pauseAction == target }
        }
        if (settled == null) Timber.w("The card pause action did not settle within %s", TOGGLE_SETTLE_TIMEOUT)
    }

    private fun setPauseTarget(syncId: Long, target: SyncPauseAction?) {
        _uiState.update { state ->
            val targets = if (target == null) {
                state.pauseTargets - syncId
            } else {
                state.pauseTargets + (syncId to target)
            }
            state.copy(pauseTargets = targets.toImmutableMap())
        }
    }

    private fun SyncPauseAction.opposite(): SyncPauseAction = when (this) {
        SyncPauseAction.Pause -> SyncPauseAction.Resume
        SyncPauseAction.Resume -> SyncPauseAction.Pause
    }

    private suspend fun pauseOrResumeBySyncStatus(syncUiItem: SyncUiItem) {
        if (syncUiItem.status in arrayOf(
                SyncStatus.SYNCING,
                SyncStatus.SYNCED,
            )
        ) {
            pauseSyncUseCase(syncUiItem.id)
            setUserPausedSyncsUseCase(syncUiItem.id, true)
        } else {
            resumeSyncUseCase(syncUiItem.id)
            setUserPausedSyncsUseCase(syncUiItem.id, false)
        }
    }

    private fun dismissConfirmRemoveSyncFolderDialog() {
        _uiState.update {
            it.copy(
                showConfirmRemoveSyncFolderDialog = false,
                syncUiItemToRemove = null
            )
        }
    }

    fun onSyncRefresh() {
        viewModelScope.launch {
            refreshSyncUseCase()
        }
    }

    /**
     * Reads the background execution state for the battery optimisation banner. Call it on every
     * resume, because the user can change the battery setting outside the app. An exempt app hides
     * the banner at once; a hidden banner shows only after [BATTERY_BANNER_DELAY], so that the
     * banners with a higher priority show first.
     */
    fun checkBackgroundExecutionState() {
        backgroundExecutionStateJob?.cancel()
        backgroundExecutionStateJob = viewModelScope.launch {
            val state = runCatching { getBackgroundExecutionStateUseCase() }
                .onFailure { Timber.e(it, "Failed to get the background execution state") }
                .getOrNull() ?: return@launch
            if (state.isIgnoringBatteryOptimizations) {
                _uiState.update {
                    it.copy(
                        isBatteryOptimisationBannerShown = false,
                        isBackgroundRestricted = state.isBackgroundRestricted,
                    )
                }
                return@launch
            }
            if (!_uiState.value.isBatteryOptimisationBannerShown) delay(BATTERY_BANNER_DELAY)
            _uiState.update {
                it.copy(
                    isBatteryOptimisationBannerShown = true,
                    isBackgroundRestricted = state.isBackgroundRestricted,
                )
            }
        }
    }

    companion object {
        internal val BATTERY_BANNER_DELAY = 2.seconds
    }
}
