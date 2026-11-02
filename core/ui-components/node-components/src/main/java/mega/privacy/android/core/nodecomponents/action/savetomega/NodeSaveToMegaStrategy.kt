package mega.privacy.android.core.nodecomponents.action.savetomega

import mega.privacy.android.core.nodecomponents.action.MultipleNodesActionProvider
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.sourcestrategy.NodeSourceStrategy
import mega.privacy.android.domain.entity.node.TypedNode

/**
 * Saves nodes into the account of the user, for the node sources in [supportedSourceTypes].
 *
 * The caller has checked that the user is logged in.
 */
interface NodeSaveToMegaStrategy : NodeSourceStrategy {

    /**
     * Saves [node] to MEGA.
     *
     * @param node The node to save
     * @param provider The provider of the navigation handler and the copy launchers
     */
    fun saveToMega(node: TypedNode, provider: SingleNodeActionProvider)

    /**
     * Saves [nodes] to MEGA.
     *
     * @param nodes The nodes to save
     * @param provider The provider of the navigation handler and the copy launcher
     */
    fun saveToMega(nodes: List<TypedNode>, provider: MultipleNodesActionProvider)
}
