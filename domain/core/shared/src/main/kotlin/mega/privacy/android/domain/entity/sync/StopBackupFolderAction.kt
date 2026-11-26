package mega.privacy.android.domain.entity.sync

import mega.privacy.android.domain.entity.node.NodeId

/**
 * What to do with the remote folder of a backup when the backup is stopped.
 */
sealed interface StopBackupFolderAction {

    /**
     * Move the folder into [destination].
     */
    data class MoveTo(val destination: NodeId) : StopBackupFolderAction

    /**
     * Delete the folder permanently. The folder does not go to the Rubbish bin.
     */
    data object Delete : StopBackupFolderAction
}
