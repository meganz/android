package mega.privacy.android.core.nodecomponents.action.info

import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.sourcestrategy.NodeSourceStrategy
import mega.privacy.android.domain.entity.node.TypedNode

/**
 * Opens the info screen of a node, for the node sources in [supportedSourceTypes].
 */
interface NodeInfoOpener : NodeSourceStrategy {

    /**
     * Opens the info screen of [node].
     *
     * @param node The node to show the info of
     * @param provider The provider of the navigation dependencies
     */
    fun open(node: TypedNode, provider: SingleNodeActionProvider)
}
