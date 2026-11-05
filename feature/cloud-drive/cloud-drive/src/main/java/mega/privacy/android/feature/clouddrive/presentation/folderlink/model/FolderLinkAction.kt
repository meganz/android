package mega.privacy.android.feature.clouddrive.presentation.folderlink.model

import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.domain.entity.node.TypedNode

sealed interface FolderLinkAction {
    data class DecryptionKeyEntered(val key: String) : FolderLinkAction
    data object DecryptionKeyDialogDismissed : FolderLinkAction
    data class ItemClicked(val node: TypedNode) : FolderLinkAction
    data object BackPressed : FolderLinkAction
    data object NavigateBackEventConsumed : FolderLinkAction
    data object OpenedFileNodeHandled : FolderLinkAction
    data object OpenDeepLinkedFileEventConsumed : FolderLinkAction
    data class SortOrderChanged(val sortConfiguration: NodeSortConfiguration) : FolderLinkAction
    data object ChangeViewTypeClicked : FolderLinkAction
    data object GuestBannerDismissed : FolderLinkAction

    /**
     * The item indices currently on screen, from the list
     *
     * @property range first..last visible item index
     */
    data class VisibleRangeChanged(val range: IntRange) : FolderLinkAction

    /**
     * The user asked for a failed page again
     */
    data object RetryLoadClicked : FolderLinkAction
}
