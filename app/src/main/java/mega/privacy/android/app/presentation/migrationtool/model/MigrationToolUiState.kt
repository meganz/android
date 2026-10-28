package mega.privacy.android.app.presentation.migrationtool.model

import androidx.compose.runtime.Stable

/**
 * UI state of the migration tool launcher
 */
@Stable
sealed interface MigrationToolUiState {

    /**
     * The session transfer URL is not available yet
     */
    data object Loading : MigrationToolUiState

    /**
     * The migration tool can be opened
     *
     * @property url Session transfer URL. It is a credential, so [toString] does not include it.
     */
    data class Ready(val url: String) : MigrationToolUiState {
        override fun toString() = "Ready"
    }

    /**
     * The session transfer URL could not be created
     */
    data object Failed : MigrationToolUiState
}
