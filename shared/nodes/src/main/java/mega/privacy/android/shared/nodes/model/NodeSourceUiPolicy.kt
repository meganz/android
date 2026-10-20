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
 */
data class NodeSourceUiPolicy(
    val type: NodeSourceType,
    val sortOptions: List<NodeSortOption>,
    val folderSortOptions: List<NodeSortOption>,
    val legacyViewType: Int?,
    @StringRes val searchPlaceholder: Int?,
)
