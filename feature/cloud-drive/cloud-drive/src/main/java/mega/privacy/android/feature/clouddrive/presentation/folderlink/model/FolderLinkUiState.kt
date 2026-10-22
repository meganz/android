package mega.privacy.android.feature.clouddrive.presentation.folderlink.model

import androidx.compose.runtime.Immutable
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.consumed
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.shared.resources.R as sharedR

@Immutable
data class FolderLinkUiState(
    val url: String? = null,
    val contentState: FolderLinkContentState = FolderLinkContentState.Loading,
    val items: List<NodeViewItem<TypedNode>> = emptyList(),
    val isFolderLoggedIn: Boolean = false,
    val hasCredentials: Boolean = false,
    val currentViewType: ViewType = ViewType.LIST,
    val selectedSortOrder: SortOrder = SortOrder.ORDER_DEFAULT_ASC,
    val selectedSortConfiguration: NodeSortConfiguration = NodeSortConfiguration.default,
    val sortOptions: List<NodeSortOption>,
    val navigateBackEvent: StateEvent = consumed,
    val rootNode: TypedFolderNode? = null,
    val currentFolderNode: TypedFolderNode? = null,
    val openedFileNode: TypedFileNode? = null,
    val hasMediaItems: Boolean = false,
    val isGuestBannerDismissed: Boolean = false,
    val shouldShowAdsForLink: Boolean = false,
    val isOpenedAtEntryFolder: Boolean = false,
) {
    /**
     * True when the guest banner should be shown: the user is not authenticated,
     * the folder content has loaded, and the banner has not been dismissed in this session.
     */
    val showGuestBanner: Boolean =
        !hasCredentials && contentState is FolderLinkContentState.Loaded && !isGuestBannerDismissed

    /**
     * True if current folder if the root directory of folder link. A screen opened at an entry
     * folder is never treated as root, so it doesn't flash the root branding (MEGA title,
     * folder link subtitle, close icon) while both nodes are still null during loading.
     */
    val isRootFolder = !isOpenedAtEntryFolder &&
            rootNode?.id?.longValue == currentFolderNode?.id?.longValue

    /**
     * Get title based on current folder
     */
    val title = when {
        contentState is FolderLinkContentState.Expired || contentState is FolderLinkContentState.Unavailable -> {
            LocalizedText.Literal("")
        }

        currentFolderNode?.name != null -> LocalizedText.Literal(currentFolderNode.name)
        isRootFolder -> LocalizedText.StringRes(sharedR.string.photos_empty_screen_brand_name_text)
        else -> LocalizedText.Literal("")
    }

    /**
     * Get subtitle based on current folder
     */
    val subTitle = when {
        contentState is FolderLinkContentState.Expired || contentState is FolderLinkContentState.Unavailable -> null
        isRootFolder -> LocalizedText.StringRes(sharedR.string.folder_link_subtitle)
        else -> null
    }
}
