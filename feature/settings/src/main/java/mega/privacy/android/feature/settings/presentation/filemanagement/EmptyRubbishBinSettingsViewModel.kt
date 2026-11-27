package mega.privacy.android.feature.settings.presentation.filemanagement

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.node.CleanRubbishBinUseCase
import mega.privacy.android.feature.settings.presentation.filemanagement.model.EmptyRubbishBinSettingsUiState
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.resources.R as sharedR
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel of the Empty Rubbish bin row of the Files and media settings screen.
 *
 * @param monitorAccountDetailUseCase Monitors the storage that the Rubbish bin uses
 * @param monitorConnectivityUseCase Monitors the connection to the internet
 * @param cleanRubbishBinUseCase Empties the Rubbish bin
 * @param snackbarEventQueue Shows the result of the empty operation
 * @param applicationScope Scope of the empty operation, so that the operation and its message
 * complete when the user leaves the screen
 */
@HiltViewModel
class EmptyRubbishBinSettingsViewModel @Inject constructor(
    private val monitorAccountDetailUseCase: MonitorAccountDetailUseCase,
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    private val cleanRubbishBinUseCase: CleanRubbishBinUseCase,
    private val snackbarEventQueue: SnackbarEventQueue,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : ViewModel() {

    private val rubbishBinEmptiedChannel = Channel<Unit>(Channel.BUFFERED)

    /**
     * UI state of the row.
     */
    val uiState: StateFlow<EmptyRubbishBinSettingsUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            monitorUsedRubbishInBytes(),
            monitorConnectivityUseCase()
                .catch {
                    Timber.e(it, "Failed to monitor the connectivity")
                    // The row stays enabled because the SDK reports an error if the device is
                    // offline when the user empties the Rubbish bin.
                    emit(true)
                },
        ) { usedRubbishInBytes, isConnected ->
            EmptyRubbishBinSettingsUiState(
                usedRubbishInBytes = usedRubbishInBytes,
                isConnected = isConnected,
            )
        }.asUiStateFlow(
            viewModelScope,
            EmptyRubbishBinSettingsUiState(usedRubbishInBytes = null, isConnected = false),
        )
    }

    // The account detail updates some time after the Rubbish bin is emptied, so the row shows a
    // size of zero until then.
    private fun monitorUsedRubbishInBytes() = merge(
        monitorAccountDetailUseCase()
            .map { it.storageDetail?.usedRubbish }
            .catch {
                Timber.e(it, "Failed to monitor the account detail")
                emit(null)
            },
        rubbishBinEmptiedChannel.receiveAsFlow().map { 0L },
    )

    /**
     * Permanently removes all the items from the Rubbish bin, and shows a message with the result.
     */
    fun emptyRubbishBin() {
        applicationScope.launch {
            runCatching { cleanRubbishBinUseCase() }
                .onSuccess {
                    rubbishBinEmptiedChannel.send(Unit)
                    snackbarEventQueue.queueMessage(sharedR.string.empty_rubbish_bin_success_message)
                }
                .onFailure {
                    Timber.e(it, "Failed to empty the Rubbish bin")
                    snackbarEventQueue.queueMessage(sharedR.string.empty_rubbish_bin_error_message)
                }
        }
    }
}
