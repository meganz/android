package mega.privacy.android.shared.nodes.model

import androidx.annotation.StringRes
import mega.privacy.android.domain.entity.node.NodeSourceType

/**
 * The presentation behaviour of a [NodeSourceType]. The module that owns a source contributes one
 * policy for it.
 *
 * @property type The source that this policy applies to
 * @property sortOptions The sort options that the sort menu of the source shows, in display order
 * @property folderSortOptions The sort options inside a folder of this source, in display order
 * @property legacyViewType The [NodeSourceTypeInt] value of the legacy adapter of the source, or
 * null if the source has no legacy adapter
 * @property searchPlaceholder The placeholder of the search bar when the search starts at the root
 * of the source, or null if the source has no placeholder
 * @property allowsUpload True if the user can add content to a folder of the source that they can
 * write to; false where the product forbids it, such as the rubbish bin
 * @property offersMediaDiscovery True if a folder of the source can open in Media Discovery, so its
 * media count is worth asking for
 * @property showsContactVerificationBanner True if a folder of the source shows the banner that
 * asks to verify the contact who shares it
 * @property offersImportFromAnotherCloud True if the root of the source offers the migration tool,
 * which imports files from another cloud service into the Cloud Drive
 * @property optionsSheetExpandsPartially True if the node options sheet of the source opens
 * partially expanded. It must be false when the options are shorter than half the screen, because
 * the sheet then has no partially expanded state to open in and the app crashes.
 */
data class NodeSourceUiPolicy(
    val type: NodeSourceType,
    val sortOptions: List<NodeSortOption>,
    val folderSortOptions: List<NodeSortOption>,
    val legacyViewType: Int?,
    @StringRes val searchPlaceholder: Int?,
    val allowsUpload: Boolean,
    val offersMediaDiscovery: Boolean,
    val showsContactVerificationBanner: Boolean,
    val offersImportFromAnotherCloud: Boolean,
    val optionsSheetExpandsPartially: Boolean = true,
)
