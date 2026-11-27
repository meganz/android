package mega.privacy.android.domain.usecase.sync

import mega.privacy.android.domain.entity.node.NodeId

/**
 * Returns the remote folder that the user selected last in the sync folder picker, and clears the
 * selection so that a later reader cannot use it again.
 */
interface ConsumeSelectedSyncFolderUseCase {

    /**
     * @return The selected folder, or null when the user did not select a folder.
     */
    suspend operator fun invoke(): NodeId?
}
