package mega.privacy.android.feature.sync.ui.model.progress

/** What the top-bar sync progress action shows; [Hidden] means the host renders nothing. */
internal sealed interface SyncProgressToolbarActionUiState {
    data object Hidden : SyncProgressToolbarActionUiState
    data class Visible(val indicator: SyncProgressIndicator) : SyncProgressToolbarActionUiState
}

/** The ring and badge of the action; percentages are floored and 0..99 until [Completed]. */
internal sealed interface SyncProgressIndicator {
    data object Indeterminate : SyncProgressIndicator
    data class InProgress(val percent: Int) : SyncProgressIndicator
    data class Blocked(val reason: SyncProgressBlockReason, val percent: Int?) : SyncProgressIndicator
    data object Completed : SyncProgressIndicator
}

/** Why a run with files left is not moving, or needs the user's attention. */
internal enum class SyncProgressBlockReason { Offline, Paused, OverQuota, Issues }
