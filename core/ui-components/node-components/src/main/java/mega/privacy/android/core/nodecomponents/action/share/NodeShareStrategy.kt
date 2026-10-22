package mega.privacy.android.core.nodecomponents.action.share

import mega.privacy.android.core.nodecomponents.action.MultipleNodesActionProvider
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.sourcestrategy.NodeSourceStrategy
import mega.privacy.android.domain.entity.node.TypedNode

/**
 * Shares nodes outside the app, for the node sources in [supportedSourceTypes].
 *
 * The caller runs both functions in a non-cancellable context, so that the share can finish
 * after the node options sheet closes.
 */
interface NodeShareStrategy : NodeSourceStrategy {

    /**
     * Shares [node].
     *
     * @param node The node to share
     * @param provider The provider of the context, the coroutine scope and the message callback
     */
    suspend fun share(node: TypedNode, provider: SingleNodeActionProvider)

    /**
     * Shares [nodes].
     *
     * @param nodes The nodes to share
     * @param provider The provider of the context and the message callback
     */
    suspend fun share(nodes: List<TypedNode>, provider: MultipleNodesActionProvider)
}
