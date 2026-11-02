package mega.privacy.android.core.nodecomponents.action.download

import mega.privacy.android.core.nodecomponents.action.MultipleNodesActionProvider
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.sourcestrategy.NodeSourceStrategy
import mega.privacy.android.domain.entity.node.TypedNode

/**
 * Downloads nodes to the device, for the node sources in [supportedSourceTypes].
 */
interface NodeDownloadStrategy : NodeSourceStrategy {

    /**
     * Downloads [node].
     *
     * @param node The node to download
     * @param provider The provider of the ViewModel that starts the transfer
     */
    fun download(node: TypedNode, provider: SingleNodeActionProvider)

    /**
     * Downloads [nodes].
     *
     * @param nodes The nodes to download
     * @param provider The provider of the ViewModel that starts the transfer
     */
    fun download(nodes: List<TypedNode>, provider: MultipleNodesActionProvider)
}
