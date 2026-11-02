package mega.privacy.android.core.nodecomponents.action.download

import mega.privacy.android.core.nodecomponents.action.MultipleNodesActionProvider
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.model.ZipFileTypedNode
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeDownloadSources
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import javax.inject.Inject

/**
 * Downloads the nodes that the sheet selected as cloud nodes. A [ZipFileTypedNode] is a local
 * file, so it is copied through its content URI instead, whichever source shows it.
 *
 * @property supportedSourceTypes The sources in the [CloudNodeDownloadSources] multibinding
 */
class CloudNodeDownloadStrategy @Inject internal constructor(
    @CloudNodeDownloadSources override val supportedSourceTypes: Set<@JvmSuppressWildcards NodeSourceType>,
) : NodeDownloadStrategy {

    override fun download(node: TypedNode, provider: SingleNodeActionProvider) {
        if (node is ZipFileTypedNode) {
            provider.viewModel.downloadZipFile(node = node, withStartMessage = false)
        } else {
            provider.viewModel.downloadNode(withStartMessage = false)
        }
    }

    override fun download(nodes: List<TypedNode>, provider: MultipleNodesActionProvider) {
        provider.viewModel.downloadNode(withStartMessage = false)
    }
}
