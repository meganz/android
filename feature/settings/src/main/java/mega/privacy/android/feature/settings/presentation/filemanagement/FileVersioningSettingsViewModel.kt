package mega.privacy.android.feature.settings.presentation.filemanagement

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.user.UserChanges
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.MonitorUserUpdates
import mega.privacy.android.domain.usecase.file.GetFileVersionsOption
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.setting.EnableFileVersionsOption
import mega.privacy.android.feature.settings.presentation.filemanagement.model.FileVersioningSettingsUiState
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel of the File versioning row of the Files and media settings screen.
 *
 * @param getFileVersionsOption Gets the file versioning setting of the account from the server
 * @param enableFileVersionsOption Saves the file versioning setting of the account
 * @param monitorUserUpdates Monitors the changes of the account, so that the row shows a change
 * of the setting that another client makes
 * @param monitorConnectivityUseCase Monitors the connection to the internet
 * @param applicationScope Scope of the save operation, so that the setting is saved when the user
 * leaves the screen
 */
@HiltViewModel
class FileVersioningSettingsViewModel @Inject constructor(
    private val getFileVersionsOption: GetFileVersionsOption,
    private val enableFileVersionsOption: EnableFileVersionsOption,
    private val monitorUserUpdates: MonitorUserUpdates,
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : ViewModel() {

    private val savedFileVersioningEnabledChannel = Channel<Boolean>(Channel.BUFFERED)

    /**
     * UI state of the row. It is [FileVersioningSettingsUiState.Loading] until the current value of
     * the setting is available.
     */
    val uiState: StateFlow<FileVersioningSettingsUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            merge(
                monitorFileVersioningEnabled(),
                savedFileVersioningEnabledChannel.receiveAsFlow(),
            ),
            monitorConnectivityUseCase()
                .catch {
                    Timber.e(it, "Failed to monitor the connectivity")
                    // The row stays enabled because the SDK reports an error if the device is
                    // offline when the user changes the setting.
                    emit(true)
                },
        ) { isFileVersioningEnabled, isConnected ->
            FileVersioningSettingsUiState.Data(
                isFileVersioningEnabled = isFileVersioningEnabled,
                isConnected = isConnected,
            )
        }.asUiStateFlow(viewModelScope, FileVersioningSettingsUiState.Loading)
    }

    private fun monitorFileVersioningEnabled() = monitorUserUpdates()
        .filter { it == UserChanges.DisableVersions }
        .map { }
        .catch { Timber.e(it, "Failed to monitor the user updates") }
        .onStart { emit(Unit) }
        .mapNotNull {
            runCatching { !getFileVersionsOption(forceRefresh = true) }
                .onFailure { Timber.e(it, "Failed to get the file versioning setting") }
                .getOrNull()
        }

    /**
     * Saves the file versioning setting of the account.
     *
     * @param enabled true to keep the previous versions of a file
     */
    fun setFileVersioningEnabled(enabled: Boolean) {
        applicationScope.launch {
            runCatching { enableFileVersionsOption(enabled = enabled) }
                .onSuccess { savedFileVersioningEnabledChannel.send(enabled) }
                .onFailure { Timber.e(it, "Failed to set the file versioning setting") }
        }
    }
}
