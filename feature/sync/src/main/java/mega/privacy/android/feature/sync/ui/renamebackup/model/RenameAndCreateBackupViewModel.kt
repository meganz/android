package mega.privacy.android.feature.sync.ui.renamebackup.model

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.SyncError
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.exception.MegaSyncException
import mega.privacy.android.domain.usecase.node.CheckForValidNameUseCase.Companion.isInvalidDotName
import mega.privacy.android.domain.usecase.node.CheckForValidNameUseCase.Companion.isInvalidDoubleDotName
import mega.privacy.android.feature.sync.domain.entity.RemoteFolder
import mega.privacy.android.feature.sync.domain.exception.BackupAlreadyExistsException
import mega.privacy.android.feature.sync.domain.usecase.sync.SyncFolderPairUseCase
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.android.shared.sync.DeviceFolderUINodeErrorMessageMapper
import timber.log.Timber
import javax.inject.Inject

/**
 * [ViewModel] containing all functionalities for [RenameAndCreateBackupDialog]
 */
@HiltViewModel
internal class RenameAndCreateBackupViewModel @Inject constructor(
    private val syncFolderPairUseCase: SyncFolderPairUseCase,
    private val deviceFolderUINodeErrorMessageMapper: DeviceFolderUINodeErrorMessageMapper,
) : ViewModel() {

    private val _state = MutableStateFlow(RenameAndCreateBackupState())

    /**
     * The State of [RenameAndCreateBackupDialog]
     */
    val state: StateFlow<RenameAndCreateBackupState> = _state.asStateFlow()

    private var renameAndCreateBackupJob: Job? = null

    /**
     * Renames and Creates the Backup
     *
     * @param newBackupName The new name for the Backup
     * @param localPath Path of the local folder to back up from the device
     */
    fun renameAndCreateBackup(
        newBackupName: String,
        localPath: String,
    ) {
        if (renameAndCreateBackupJob?.isActive == true) {
            return
        }
        renameAndCreateBackupJob = viewModelScope.launch {
            runCatching {
                val trimmedName = newBackupName.trim()
                when {
                    trimmedName.isBlank() -> {
                        _state.update { it.copy(errorMessage = sharedR.string.sync_rename_and_create_backup_dialog_error_message_empty_backup_name) }
                    }

                    trimmedName.isInvalidDotName() -> {
                        _state.update { it.copy(errorMessage = sharedR.string.general_invalid_dot_name_warning) }
                    }

                    trimmedName.isInvalidDoubleDotName() -> {
                        _state.update { it.copy(errorMessage = sharedR.string.general_invalid_double_dot_name_warning) }
                    }

                    INVALID_CHARACTER_REGEX.toRegex().containsMatchIn(trimmedName) -> {
                        _state.update { it.copy(errorMessage = sharedR.string.general_invalid_characters_defined) }
                    }

                    else -> {
                        val created = syncFolderPairUseCase(
                            syncType = SyncType.TYPE_BACKUP,
                            name = trimmedName,
                            localPath = localPath,
                            remotePath = RemoteFolder(NodeId(-1L), ""),
                        )
                        _state.update {
                            it.copy(
                                errorMessage = null,
                                successEvent = triggered(created)
                            )
                        }
                    }
                }
            }.onFailure { exception ->
                if (exception is BackupAlreadyExistsException) {
                    _state.update {
                        it.copy(
                            errorMessage = sharedR.string.sync_rename_and_create_backup_dialog_error_message_name_already_exists
                        )
                    }
                } else {
                    Timber.e(exception)
                    val syncError = (exception as? MegaSyncException)?.syncError
                    val messageRes = deviceFolderUINodeErrorMessageMapper(syncError)
                        ?: deviceFolderUINodeErrorMessageMapper(SyncError.UNKNOWN_ERROR)
                        ?: sharedR.string.general_text_error
                    _state.update { it.copy(errorMessage = messageRes) }
                }
            }
        }
    }

    /**
     * Clears the Error Message from the Dialog
     */
    fun clearErrorMessage() = _state.update { it.copy(errorMessage = null) }

    /**
     * Notifies [RenameAndCreateBackupState.successEvent] that it has been consumed
     */
    fun resetSuccessfulEvent() = _state.update { it.copy(successEvent = consumed()) }

    companion object {
        private const val INVALID_CHARACTER_REGEX = "[\\\\*/:<>?\"|]"
    }
}
