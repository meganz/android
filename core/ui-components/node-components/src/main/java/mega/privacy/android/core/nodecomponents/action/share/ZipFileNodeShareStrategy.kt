package mega.privacy.android.core.nodecomponents.action.share

import mega.privacy.android.core.nodecomponents.action.MultipleNodesActionProvider
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.model.ZipFileTypedNode
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import timber.log.Timber
import javax.inject.Inject

/**
 * Shares the files of the media player zip file source.
 *
 * A single node is shared only when it is a [ZipFileTypedNode] whose file exists. Multiple nodes
 * are shared as cloud nodes, because the multi-select share of this source always used the
 * cloud behaviour.
 */
class ZipFileNodeShareStrategy @Inject internal constructor(
    private val cloudNodeShareStrategy: CloudNodeShareStrategy,
    private val shareIntentLauncher: ShareIntentLauncher,
) : NodeShareStrategy {

    override val supportedSourceTypes: Set<NodeSourceType> =
        setOf(NodeSourceType.MEDIA_PLAYER_ZIP_FILE)

    override suspend fun share(node: TypedNode, provider: SingleNodeActionProvider) {
        if (node is ZipFileTypedNode) {
            if (node.file.exists()) {
                shareIntentLauncher.shareFile(node, node.file, provider)
            } else {
                Timber.w("handleZipFile: file does not exist for node: ${node.name}")
            }
        }
    }

    override suspend fun share(nodes: List<TypedNode>, provider: MultipleNodesActionProvider) {
        cloudNodeShareStrategy.share(nodes, provider)
    }
}
