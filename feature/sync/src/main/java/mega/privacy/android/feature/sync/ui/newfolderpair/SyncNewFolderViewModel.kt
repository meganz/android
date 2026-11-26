package mega.privacy.android.feature.sync.ui.newfolderpair

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.SyncError
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.exception.MegaSyncException
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.repository.BackupRepository.Companion.BACKUPS_FOLDER_DEFAULT_NAME
import mega.privacy.android.domain.usecase.account.IsStorageOverQuotaUseCase
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.backup.GetDeviceIdUseCase
import mega.privacy.android.domain.usecase.backup.GetDeviceNameUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.feature.sync.domain.entity.ParsedMegaIgnore
import mega.privacy.android.feature.sync.domain.entity.RemoteFolder
import mega.privacy.android.feature.sync.domain.exception.BackupAlreadyExistsException
import mega.privacy.android.feature.sync.domain.usecase.backup.MyBackupsFolderExistsUseCase
import mega.privacy.android.feature.sync.domain.usecase.backup.SetMyBackupsFolderUseCase
import mega.privacy.android.feature.sync.domain.usecase.exclusion.PreSeedSyncExclusionsUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.SyncFolderPairUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.ClearSelectedMegaFolderUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.MonitorSelectedMegaFolderUseCase
import mega.privacy.android.feature.sync.ui.exclusion.toSetupConfiguredEvent
import mega.privacy.android.feature.sync.ui.mapper.sync.SyncRemoteFolderValidityMapper
import mega.privacy.android.feature.sync.ui.mapper.sync.SyncUriValidityMapper
import mega.privacy.android.feature.sync.ui.mapper.sync.SyncValidityResult
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.android.shared.sync.DeviceFolderUINodeErrorMessageMapper
import timber.log.Timber

@HiltViewModel(assistedFactory = SyncNewFolderViewModel.SyncNewFolderViewModelFactory::class)
internal class SyncNewFolderViewModel @AssistedInject constructor(
    @Assisted val syncType: SyncType,
    @Assisted val remoteFolderHandle: Long?,
    @Assisted val remoteFolderName: String?,
    private val monitorSelectedMegaFolderUseCase: MonitorSelectedMegaFolderUseCase,
    private val syncFolderPairUseCase: SyncFolderPairUseCase,
    private val isStorageOverQuotaUseCase: IsStorageOverQuotaUseCase,
    private val clearSelectedMegaFolderUseCase: ClearSelectedMegaFolderUseCase,
    private val getDeviceIdUseCase: GetDeviceIdUseCase,
    private val getDeviceNameUseCase: GetDeviceNameUseCase,
    private val myBackupsFolderExistsUseCase: MyBackupsFolderExistsUseCase,
    private val setMyBackupsFolderUseCase: SetMyBackupsFolderUseCase,
    private val syncUriValidityMapper: SyncUriValidityMapper,
    private val monitorAccountDetailUseCase: MonitorAccountDetailUseCase,
    private val syncRemoteFolderValidityMapper: SyncRemoteFolderValidityMapper,
    private val preSeedSyncExclusionsUseCase: PreSeedSyncExclusionsUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val deviceFolderUINodeErrorMessageMapper: DeviceFolderUINodeErrorMessageMapper,
) : ViewModel() {

    @AssistedFactory
    interface SyncNewFolderViewModelFactory {
        fun create(
            syncType: SyncType,
            remoteFolderHandle: Long?,
            remoteFolderName: String?,
        ): SyncNewFolderViewModel
    }

    private val _state =
        MutableStateFlow(SyncNewFolderState(syncType = syncType))
    val state: StateFlow<SyncNewFolderState> = _state.asStateFlow()

    /**
     * What the last pre-seed wrote, held until the folder pair it was written for is created.
     * Cleared on every attempt and once reported, so no pair can be reported twice.
     */
    private var seededExclusions: ParsedMegaIgnore? = null

    init {
        if (syncType == SyncType.TYPE_BACKUP) {
            getDeviceName()
        }
        viewModelScope.launch {
            clearSelectedMegaFolderUseCase()
            monitorSelectedMegaFolderUseCase().collectLatest { folder ->
                _state.update { state ->
                    state.copy(selectedMegaFolder = folder)
                }
            }
        }
        if (remoteFolderHandle != null && remoteFolderName != null) {
            _state.update { state ->
                state.copy(
                    selectedMegaFolder = RemoteFolder(
                        NodeId(remoteFolderHandle),
                        remoteFolderName
                    )
                )
            }
        }

        viewModelScope.launch {
            monitorAccountDetailUseCase()
                .catch { Timber.e(it) }
                .collect {
                    checkOverQuotaStatus()
                }
        }
        viewModelScope.launch {
            val enabled = isSyncExclusionsEnabled()
            _state.update { it.copy(isExclusionsEnabled = enabled) }
        }
    }

    private fun getDeviceName() {
        viewModelScope.launch {
            runCatching {
                getDeviceIdUseCase()?.let { deviceId ->
                    val deviceName = getDeviceNameUseCase(deviceId).orEmpty()
                    _state.update { it.copy(deviceName = deviceName) }
                }
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    private fun checkOverQuotaStatus() {
        viewModelScope.launch {
            runCatching {
                isStorageOverQuotaUseCase()
            }.onSuccess { isStorageOverQuota ->
                _state.update {
                    it.copy(
                        isStorageOverQuota = isStorageOverQuota,
                    )
                }
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    fun handleAction(action: SyncNewFolderAction) {
        when (action) {
            is SyncNewFolderAction.LocalFolderSelected -> {
                viewModelScope.launch {
                    val documentFile = action.documentFile
                    when (val validityResult = syncUriValidityMapper(documentFile.uri.toString())) {
                        is SyncValidityResult.ShowSnackbar -> {
                            _state.update { state ->
                                state.copy(
                                    showSnackbar = triggered(
                                        LocalizedText.StringRes(validityResult.messageResId)
                                    )
                                )
                            }
                        }

                        is SyncValidityResult.ShowSnackbarMessage -> {
                            _state.update { state ->
                                state.copy(
                                    showSnackbar = triggered(
                                        LocalizedText.Literal(
                                            validityResult.message
                                        )
                                    )
                                )
                            }
                        }

                        is SyncValidityResult.ValidFolderSelected -> {
                            _state.update { state ->
                                val localRoot = validityResult.localFolderUri.value
                                state.copy(
                                    selectedLocalFolder = localRoot,
                                    selectedFolderName = validityResult.folderName,
                                    stagedExclusions = state.stagedExclusions
                                        ?.takeIf { localRoot == state.selectedLocalFolder },
                                )
                            }
                        }

                        SyncValidityResult.Invalid -> {
                            Timber.d("Invalid folder selected")
                            _state.update { state ->
                                state.copy(
                                    selectedLocalFolder = "",
                                    selectedFolderName = "",
                                    stagedExclusions = null,
                                )
                            }
                        }
                    }
                }
            }

            is SyncNewFolderAction.ExclusionsStaged -> {
                _state.update { state ->
                    state.copy(stagedExclusions = action.exclusions)
                }
            }

            is SyncNewFolderAction.NextClicked -> {
                viewModelScope.launch {
                    runCatching {
                        _state.update { state ->
                            state.copy(isLoading = true)
                        }

                        // NEW: Validate remote folder against Camera/Media Uploads for Sync types ONLY
                        // Backup types auto-create folders, so skip validation
                        if (state.value.syncType != SyncType.TYPE_BACKUP) {
                            state.value.selectedMegaFolder?.let { remoteFolder ->
                                val validationResult = syncRemoteFolderValidityMapper(
                                    nodeId = remoteFolder.id,
                                    remoteFolderDisplayName = remoteFolder.name,
                                )

                                when (validationResult) {
                                    is SyncValidityResult.ShowSnackbar -> {
                                        _state.update { state ->
                                            state.copy(
                                                showSnackbar = triggered(
                                                    LocalizedText.StringRes(validationResult.messageResId)
                                                ),
                                                isLoading = false
                                            )
                                        }
                                        return@launch
                                    }

                                    is SyncValidityResult.ShowSnackbarMessage -> {
                                        _state.update { state ->
                                            state.copy(
                                                showSnackbar = triggered(
                                                    LocalizedText.Literal(
                                                        validationResult.message
                                                    )
                                                ),
                                                isLoading = false
                                            )
                                        }
                                        return@launch
                                    }

                                    is SyncValidityResult.Invalid -> {
                                        _state.update { state ->
                                            state.copy(isLoading = false)
                                        }
                                        return@launch
                                    }

                                    is SyncValidityResult.ValidFolderSelected -> {
                                        // Continue with existing validation logic
                                    }
                                }
                            }
                        }

                        when {
                            isStorageOverQuotaUseCase() -> {
                                _state.update { state ->
                                    state.copy(
                                        showStorageOverQuota = true,
                                        isLoading = false
                                    )
                                }
                            }

                            else -> {
                                when (state.value.syncType) {
                                    SyncType.TYPE_BACKUP -> {
                                        if (myBackupsFolderExistsUseCase().not()) {
                                            runCatching {
                                                setMyBackupsFolderUseCase(
                                                    BACKUPS_FOLDER_DEFAULT_NAME
                                                )
                                            }.onSuccess {
                                                if (createBackup().not()) {
                                                    _state.update { state ->
                                                        state.copy(isLoading = false)
                                                    }
                                                    return@launch
                                                }
                                            }.onFailure {
                                                Timber.e(it)
                                            }
                                        } else {
                                            if (createBackup().not()) {
                                                _state.update { state ->
                                                    state.copy(isLoading = false)
                                                }
                                                return@launch
                                            }
                                        }
                                    }

                                    else -> {
                                        state.value.selectedMegaFolder?.let { remoteFolder ->
                                            val validationResult = syncRemoteFolderValidityMapper(
                                                nodeId = remoteFolder.id,
                                                remoteFolderDisplayName = remoteFolder.name,
                                            )
                                            when (validationResult) {
                                                is SyncValidityResult.ShowSnackbar -> {
                                                    _state.update { state ->
                                                        state.copy(
                                                            showSnackbar = triggered(
                                                                LocalizedText.StringRes(
                                                                    validationResult.messageResId
                                                                )
                                                            ),
                                                            isLoading = false
                                                        )
                                                    }
                                                    return@launch
                                                }

                                                is SyncValidityResult.ShowSnackbarMessage -> {
                                                    _state.update { state ->
                                                        state.copy(
                                                            showSnackbar = triggered(
                                                                LocalizedText.Literal(
                                                                    validationResult.message
                                                                )
                                                            ),
                                                            isLoading = false
                                                        )
                                                    }
                                                    return@launch
                                                }

                                                is SyncValidityResult.Invalid -> {
                                                    _state.update { state ->
                                                        state.copy(isLoading = false)
                                                    }
                                                    return@launch
                                                }

                                                is SyncValidityResult.ValidFolderSelected -> {
                                                    val localRoot =
                                                        state.value.selectedLocalFolder
                                                    if (preSeedStagedExclusions(localRoot).not()) {
                                                        return@launch
                                                    }
                                                    val created = runCatching {
                                                        syncFolderPairUseCase(
                                                            syncType = state.value.syncType,
                                                            name = remoteFolder.name,
                                                            localPath = localRoot,
                                                            remotePath = remoteFolder,
                                                        )
                                                    }.getOrElse { exception ->
                                                        showSyncFolderPairError(exception)
                                                        return@launch
                                                    }
                                                    if (created) trackExclusionsSetupConfigured()
                                                }
                                            }
                                        }
                                    }
                                }
                                openSyncListScreen()
                            }
                        }
                    }.onFailure {
                        _state.update { state ->
                            state.copy(isLoading = false)
                        }
                    }
                }
            }

            is SyncNewFolderAction.StorageOverquotaShown -> {
                _state.update { state ->
                    state.copy(showStorageOverQuota = false)
                }
            }

            SyncNewFolderAction.SyncListScreenOpened -> {
                _state.update { state ->
                    state.copy(openSyncListScreen = consumed)
                }
            }
        }
    }

    private suspend fun createBackup(): Boolean {
        val localRoot = state.value.selectedLocalFolder
        if (preSeedStagedExclusions(localRoot).not()) return false
        runCatching {
            syncFolderPairUseCase(
                syncType = state.value.syncType,
                name = null,
                localPath = localRoot,
                remotePath = RemoteFolder(NodeId(-1L), ""),
            )
        }.onSuccess { result ->
            onShowRenameAndCreateBackupDialogConsumed()
            if (result) trackExclusionsSetupConfigured()
            return result
        }.onFailure { exception ->
            if (exception is BackupAlreadyExistsException) {
                _state.update { state ->
                    state.copy(
                        showRenameAndCreateBackupDialog = _state.value.selectedFolderName
                    )
                }
            } else {
                showSyncFolderPairError(exception)
            }
        }
        return false
    }

    private fun showSyncFolderPairError(exception: Throwable) {
        Timber.e(exception)
        val syncError = (exception as? MegaSyncException)?.syncError
        val messageRes = deviceFolderUINodeErrorMessageMapper(syncError)
            ?: deviceFolderUINodeErrorMessageMapper(SyncError.UNKNOWN_ERROR)
            ?: sharedR.string.general_text_error
        _state.update { state ->
            state.copy(
                showSnackbar = triggered(LocalizedText.StringRes(messageRes)),
                isLoading = false,
            )
        }
    }

    /**
     * Writes the staged exclusions to [localRoot], reporting whether creation may go ahead. The SDK
     * seeds its predefined exclusions only into a root with no `.megaignore`, so the file has to be
     * in place first, and a pair created after a failed write would upload everything the user
     * excluded. Nothing is written while [ApiFeatures.SyncExclusions] is off.
     *
     * @param localRoot read once by the caller, so the file and the pair cannot land on two folders
     */
    private suspend fun preSeedStagedExclusions(localRoot: String): Boolean {
        seededExclusions = null
        val staged = state.value.stagedExclusions ?: return true
        if (isSyncExclusionsEnabled().not()) return true
        return preSeedSyncExclusionsUseCase(
            localRoot = UriPath(localRoot),
            staged = staged,
        ).onSuccess { written ->
            seededExclusions = written
        }.onFailure { error ->
            Timber.e(error)
            _state.update { state ->
                state.copy(
                    showSnackbar = triggered(
                        LocalizedText.StringRes(sharedR.string.general_sync_could_not_create_ignore_file)
                    ),
                    isLoading = false,
                )
            }
        }.isSuccess
    }

    /**
     * Reports the exclusions pre-seeded for a folder pair, to be called only once the pair has
     * really been created: the file is written first, and a pair that then fails leaves it
     * describing nothing.
     */
    private fun trackExclusionsSetupConfigured() {
        val written = seededExclusions ?: return
        seededExclusions = null
        Analytics.tracker.trackEvent(written.toSetupConfiguredEvent())
    }

    /**
     * An unreadable flag counts as off: exclusions must not be able to fail a sync.
     */
    private suspend fun isSyncExclusionsEnabled(): Boolean =
        runCatching { getFeatureFlagValueUseCase(ApiFeatures.SyncExclusions) }
            .onFailure { Timber.e(it) }
            .getOrDefault(false)

    /**
     * Consumes the event of showing snackbar.
     */
    fun onShowSnackbarConsumed() {
        _state.update { state -> state.copy(showSnackbar = consumed()) }
    }

    /**
     * Consumes the event of showing rename and create backup dialog.
     */
    fun onShowRenameAndCreateBackupDialogConsumed() {
        _state.update { state ->
            state.copy(
                showRenameAndCreateBackupDialog = null,
                isLoading = false
            )
        }
    }

    /**
     * Leaves for the sync list once the rename dialog has handed the backup to the SDK, reporting
     * the exclusions the first attempt pre-seeded only if [created] says the pair exists.
     */
    fun onRenameAndCreateBackupSucceeded(created: Boolean) {
        if (created) trackExclusionsSetupConfigured()
        openSyncListScreen()
    }

    /**
     * Triggers the event to open sync list screen
     */
    private fun openSyncListScreen() {
        _state.update { state ->
            state.copy(
                openSyncListScreen = triggered,
                isLoading = false
            )
        }
    }
}
