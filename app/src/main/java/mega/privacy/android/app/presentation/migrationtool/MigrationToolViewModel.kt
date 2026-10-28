package mega.privacy.android.app.presentation.migrationtool

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import mega.privacy.android.app.presentation.migrationtool.model.MigrationToolUiState
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.usecase.migrationtool.GetMigrationToolUrlUseCase
import timber.log.Timber
import javax.inject.Inject

/**
 * Creates the session transfer URL that opens the mobile-web migration tool
 */
@HiltViewModel
class MigrationToolViewModel @Inject constructor(
    private val getMigrationToolUrlUseCase: GetMigrationToolUrlUseCase,
) : ViewModel() {

    /**
     * UI state
     */
    val uiState: StateFlow<MigrationToolUiState> by lazy(LazyThreadSafetyMode.NONE) {
        flow {
            val state = runCatching { getMigrationToolUrlUseCase() }
                .fold(
                    onSuccess = { MigrationToolUiState.Ready(it) },
                    onFailure = {
                        Timber.e(it, "Failed to create the migration tool URL")
                        MigrationToolUiState.Failed
                    },
                )
            emit(state)
        }.asUiStateFlow(viewModelScope, MigrationToolUiState.Loading)
    }
}
