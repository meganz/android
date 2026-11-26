package mega.privacy.android.domain.entity.sync

/**
 * The outcome of stopping a backup and moving or deleting its folder.
 */
sealed interface StopBackupResult {

    /**
     * The folder was moved to the destination and the backup was stopped.
     */
    data object Moved : StopBackupResult

    /**
     * The folder was deleted permanently and the backup was stopped.
     */
    data object Deleted : StopBackupResult

    /**
     * The destination already has a folder with the same name. The backup and the folder are unchanged.
     */
    data object DestinationHasSameName : StopBackupResult

    /**
     * The backup was stopped, but the move or the delete of the folder failed.
     */
    data object Stopped : StopBackupResult
}
