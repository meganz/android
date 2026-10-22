package mega.privacy.android.core.nodecomponents.action.share

import kotlinx.coroutines.ensureActive
import mega.privacy.android.core.nodecomponents.action.MultipleNodesActionProvider
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeShareSources
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.usecase.GetLocalFilePathUseCase
import mega.privacy.android.domain.usecase.node.ExportNodeUseCase
import timber.log.Timber
import java.io.File
import javax.inject.Inject

/**
 * Shares cloud nodes. A file that has a local copy is shared as a file. Other nodes are shared
 * as their public link, and a node without a link is exported first.
 *
 * @property supportedSourceTypes The sources in the [CloudNodeShareSources] multibinding
 */
class CloudNodeShareStrategy @Inject internal constructor(
    private val getLocalFilePathUseCase: GetLocalFilePathUseCase,
    private val exportNodesUseCase: ExportNodeUseCase,
    private val shareIntentLauncher: ShareIntentLauncher,
    @CloudNodeShareSources override val supportedSourceTypes: Set<@JvmSuppressWildcards NodeSourceType>,
) : NodeShareStrategy {

    override suspend fun share(node: TypedNode, provider: SingleNodeActionProvider) {
        val path = runCatching {
            getLocalFilePathUseCase(node)
        }.getOrElse {
            Timber.e(it)
            null
        }
        if (node is TypedFileNode && path != null && File(path).exists()) {
            shareIntentLauncher.shareFile(node, File(path), provider)
        } else {
            val publicLink = node.exportedData?.publicLink
            if (publicLink != null) {
                provider.coroutineScope.ensureActive()
                shareIntentLauncher.startShareIntent(
                    context = provider.context,
                    path = publicLink,
                    name = node.name
                )
            } else {
                runCatching {
                    exportNodesUseCase(
                        nodeToExport = node.id,
                        callerName = "ShareActionClickHandler:single"
                    )
                }
                    .onSuccess { exportPath ->
                        provider.coroutineScope.ensureActive()
                        shareIntentLauncher.startShareIntent(
                            context = provider.context,
                            path = exportPath,
                            name = node.name
                        )
                    }.onFailure {
                        Timber.e(it)
                    }
            }
        }
    }

    override suspend fun share(nodes: List<TypedNode>, provider: MultipleNodesActionProvider) {
        val context = provider.context
        val fileNodeList = nodes.filterIsInstance<TypedFileNode>()
        val localFiles = fileNodeList.mapNotNull { node ->
            runCatching {
                getLocalFilePathUseCase(node)?.let { File(it) }
            }.getOrElse {
                Timber.e(it)
                null
            }
        }.filter { it.exists() }
        if (localFiles.size == nodes.size) {
            shareIntentLauncher.shareFiles(
                context = context,
                nodes = nodes,
                fileNodes = fileNodeList,
                files = localFiles
            )
        } else {
            val allExportedNodes = nodes.all { it.exportedData != null }
            if (allExportedNodes) {
                val uris = nodes.mapNotNull {
                    it.exportedData?.publicLink
                }
                shareIntentLauncher.shareLinks(
                    context = context,
                    links = uris,
                    selectedNodes = nodes
                )
            } else {
                val uris = nodes.mapNotNull { node ->
                    runCatching {
                        exportNodesUseCase(
                            nodeToExport = node.id,
                            callerName = "ShareActionClickHandler:multiple"
                        )
                    }.getOrElse {
                        Timber.e(it)
                        null
                    }
                }
                shareIntentLauncher.shareLinks(
                    context = context,
                    links = uris,
                    selectedNodes = nodes
                )
            }
        }
    }
}
