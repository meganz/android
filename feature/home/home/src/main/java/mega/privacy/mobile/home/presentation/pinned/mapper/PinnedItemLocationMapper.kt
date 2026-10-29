package mega.privacy.mobile.home.presentation.pinned.mapper

import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.shared.resources.R as sharedR
import javax.inject.Inject

/**
 * Maps a pinned node and its parent to the location text shown under the node name.
 */
internal class PinnedItemLocationMapper @Inject constructor() {

    /**
     * @param node The pinned node
     * @param parent The parent of [node], null when the SDK has none, as for the root of an
     * incoming share
     * @param rootNodeId The id of the Cloud drive root, null when it is not available
     */
    operator fun invoke(node: Node, parent: Node?, rootNodeId: NodeId?): LocalizedText = when {
        parent == null && node.isIncomingShare ->
            LocalizedText.StringRes(sharedR.string.general_title_incoming_shares)

        parent == null || parent.id == rootNodeId ->
            LocalizedText.StringRes(sharedR.string.general_section_cloud_drive)

        else -> LocalizedText.Literal(parent.name)
    }
}
