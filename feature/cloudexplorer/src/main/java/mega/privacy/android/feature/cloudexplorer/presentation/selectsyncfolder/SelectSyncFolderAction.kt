package mega.privacy.android.feature.cloudexplorer.presentation.selectsyncfolder

internal sealed interface SelectSyncFolderAction {

    /**
     * The user tapped the select action on the current folder (also re-sent after a permission
     * dialog has been handled, to continue the flow).
     */
    data object CurrentFolderSelected : SelectSyncFolderAction

    /**
     * The disable battery optimisation dialog has been handled (allowed or dismissed), so the
     * flow can continue without showing it again.
     */
    data object DisableBatteryOptimizationsHandled : SelectSyncFolderAction

    /** Event-consumed callbacks, resetting each one-shot event back to consumed. */
    data object DisableBatteryOptimizationsEventConsumed : SelectSyncFolderAction
    data object WarningEventConsumed : SelectSyncFolderAction
    data object FolderConfirmedEventConsumed : SelectSyncFolderAction
}
