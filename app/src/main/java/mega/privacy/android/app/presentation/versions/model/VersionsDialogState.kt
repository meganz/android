package mega.privacy.android.app.presentation.versions.model

import mega.privacy.android.domain.entity.node.NodeId

/**
 * The dialog that the versions screen shows
 */
sealed interface VersionsDialogState {

    /**
     * No dialog is shown
     */
    data object None : VersionsDialogState

    /**
     * Asks the user to confirm the deletion of versions
     *
     * @property ids The versions to delete
     */
    data class DeleteVersions(val ids: List<NodeId>) : VersionsDialogState

    /**
     * Tells the user that the access permission is not enough to revert the version, and asks
     * whether to create a new file from it
     *
     * @property id The version to revert
     */
    data class RevertPermission(val id: NodeId) : VersionsDialogState

    /**
     * Asks the user to confirm the deletion of the version history
     */
    data object DeleteHistory : VersionsDialogState
}
