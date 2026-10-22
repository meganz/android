package mega.privacy.android.feature.clouddrive.presentation.rubbishbin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.usecase.node.CleanRubbishBinUseCase
import mega.privacy.android.feature.clouddrive.presentation.rubbishbin.model.RubbishBinActionUiState
import mega.privacy.android.shared.resources.R as sharedR
import timber.log.Timber
import javax.inject.Inject

/**
 * The actions of the paged rubbish bin screen that act on the rubbish bin itself rather than on
 * its nodes; today, emptying it. The rows follow through the node updates of the folder browser,
 * so this only reports the outcome.
 */
@HiltViewModel
class RubbishBinActionViewModel @Inject constructor(
    private val cleanRubbishBinUseCase: CleanRubbishBinUseCase,
) : ViewModel() {

    val uiState: StateFlow<RubbishBinActionUiState>
        field = MutableStateFlow(RubbishBinActionUiState())

    fun clearRubbishBin() {
        viewModelScope.launch {
            runCatching {
                cleanRubbishBinUseCase()
            }.onFailure { throwable ->
                Timber.e(throwable)
                showMessage(LocalizedText.StringRes(sharedR.string.empty_rubbish_bin_error_message))
            }.onSuccess {
                showMessage(LocalizedText.StringRes(sharedR.string.empty_rubbish_bin_success_message))
            }
        }
    }

    fun onMessageShown() {
        uiState.update { it.copy(messageEvent = consumed()) }
    }

    private fun showMessage(message: LocalizedText) {
        uiState.update { it.copy(messageEvent = triggered(message)) }
    }
}
