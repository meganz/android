package mega.privacy.android.app.presentation.versions.model

import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.shares.AccessPermission

/**
 * UI state of the versions screen
 *
 * @property isLoading True until the first load of the versions finishes
 * @property versions The versions of the file, current version first
 * @property selectedIds The selected previous versions. The current version is never selected.
 * @property previousVersionsCount Number of previous versions, the current version excluded
 * @property totalSize Sum of the sizes of all versions, the current version included, in bytes
 * @property accessPermission Access permission of the user on the file, or null when it is unknown
 * @property isNodeInBackups True when the file is in Backups
 * @property isNodeInRubbishBin True when the file is in the Rubbish Bin
 * @property optionsSheet The version that the options bottom sheet shows, or null when it is closed
 * @property optionsVisibility The options that the options bottom sheet shows for [optionsSheet]
 * @property dialog The dialog that is open
 * @property openFileEvent Opens the version in the viewer of the action
 * @property downloadEvent Downloads the versions with the given ids
 * @property messageEvent Shows a message
 * @property finishEvent Closes the screen
 * @property deleteHistoryResultEvent Closes the screen with a result that asks the caller to delete
 * the version history of the file with the given id
 */
data class VersionsFileUiState(
    val isLoading: Boolean = true,
    val versions: List<VersionItemUiModel> = emptyList(),
    val selectedIds: Set<NodeId> = emptySet(),
    val previousVersionsCount: Int = 0,
    val totalSize: Long = 0L,
    val accessPermission: AccessPermission? = null,
    val isNodeInBackups: Boolean = false,
    val isNodeInRubbishBin: Boolean = false,
    val optionsSheet: VersionItemUiModel? = null,
    val optionsVisibility: VersionOptionsVisibility = VersionOptionsVisibility(
        showDownload = true,
        showRevert = false,
        showDelete = false,
    ),
    val dialog: VersionsDialogState = VersionsDialogState.None,
    val openFileEvent: StateEventWithContent<VersionFileOpenAction> = consumed(),
    val downloadEvent: StateEventWithContent<List<NodeId>> = consumed(),
    val messageEvent: StateEventWithContent<VersionsMessage> = consumed(),
    val finishEvent: StateEvent = consumed,
    val deleteHistoryResultEvent: StateEventWithContent<NodeId> = consumed(),
) {
    /**
     * True when the user has full access or owns the node
     */
    val hasFullAccess: Boolean =
        accessPermission == AccessPermission.FULL || accessPermission == AccessPermission.OWNER

    /**
     * True when at least one version is selected
     */
    val isInSelectionMode: Boolean = selectedIds.isNotEmpty()

    /**
     * True when the top bar shows the Select action
     */
    val showSelect: Boolean = !isNodeInBackups && hasFullAccess

    /**
     * True when the top bar shows the Delete version history action
     */
    val showDeleteHistory: Boolean = isNodeInBackups || hasFullAccess

    /**
     * True when the selection top bar shows Select all, because not all previous versions are
     * selected
     */
    val showSelectAll: Boolean = isInSelectionMode &&
            versions.drop(1).any { it.id !in selectedIds }

    /**
     * True when the selection top bar shows Download, because exactly one version is selected
     */
    val showDownload: Boolean = selectedIds.size == 1

    /**
     * True when the selection top bar shows Revert
     */
    val showRevert: Boolean = selectedIds.size == 1 && !isNodeInBackups

    /**
     * True when the selection top bar shows Delete
     */
    val showDelete: Boolean = isInSelectionMode
}
