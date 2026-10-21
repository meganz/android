package mega.privacy.android.core.nodecomponents.action.info

import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.navigation.destination.OfflineInfoNavKey
import javax.inject.Inject

/**
 * Opens the offline info screen of a node in offline storage.
 */
class OfflineNodeInfoOpener @Inject constructor() : NodeInfoOpener {

    override val supportedSourceTypes: Set<NodeSourceType> = setOf(NodeSourceType.OFFLINE)

    override fun open(node: TypedNode, provider: SingleNodeActionProvider) {
        provider.navigationHandler?.navigate(OfflineInfoNavKey(handle = node.id.longValue.toString()))
    }
}
