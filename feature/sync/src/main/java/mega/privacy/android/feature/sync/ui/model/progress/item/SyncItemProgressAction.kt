package mega.privacy.android.feature.sync.ui.model.progress.item

/** The user actions of the progress screen of one sync, and the consumption of its one-shot events. */
internal sealed interface SyncItemProgressAction {

    /** Shows [tab]; the three bodies are always in the state. */
    data class SelectTab(val tab: SyncItemProgressTab) : SyncItemProgressAction

    /** Pauses or resumes the sync, as the pause action of the state shows. */
    data object TogglePause : SyncItemProgressAction

    /** Clears every completed row of the sync. */
    data object ClearCompleted : SyncItemProgressAction

    /** Clears the completed row [tag]. */
    data class ClearCompletedRow(val tag: Int) : SyncItemProgressAction

    /** Clears the resolved issue [id]. */
    data class ClearSolvedIssue(val id: Int) : SyncItemProgressAction

    /** Turns off the app-wide "sync only on Wi-Fi" setting, for every sync. */
    data object AllowMobileData : SyncItemProgressAction

    /** Opens the stalled issue [issueId] of the sync. */
    data class OpenIssue(val issueId: String) : SyncItemProgressAction

    /** Opens the settings of the sync. */
    data object OpenSettings : SyncItemProgressAction

    /** Opens the upgrade screen from the storage banner. */
    data object OpenUpgrade : SyncItemProgressAction

    /** The screen has handled the open issue event. */
    data object OpenIssueEventConsumed : SyncItemProgressAction

    /** The screen has handled the open settings event. */
    data object OpenSettingsEventConsumed : SyncItemProgressAction

    /** The screen has handled the open upgrade event. */
    data object OpenUpgradeEventConsumed : SyncItemProgressAction

    /** The screen has handled the closed event. */
    data object ClosedEventConsumed : SyncItemProgressAction
}
