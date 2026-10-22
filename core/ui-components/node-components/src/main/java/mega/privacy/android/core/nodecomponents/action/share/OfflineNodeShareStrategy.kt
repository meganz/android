package mega.privacy.android.core.nodecomponents.action.share

import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import mega.privacy.android.core.nodecomponents.action.MultipleNodesActionProvider
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.usecase.favourites.GetOfflineFileUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.node.ExportNodeUseCase
import mega.privacy.android.domain.usecase.offline.GetOfflineNodeInformationByNodeIdUseCase
import mega.privacy.android.shared.nodes.R as NodesR
import timber.log.Timber
import java.io.File
import javax.inject.Inject

/**
 * Shares nodes in offline storage. Files are shared from their offline copy. Folders are shared
 * as links, which needs a network connection.
 */
class OfflineNodeShareStrategy @Inject internal constructor(
    private val exportNodesUseCase: ExportNodeUseCase,
    private val getOfflineNodeInformationByNodeIdUseCase: GetOfflineNodeInformationByNodeIdUseCase,
    private val getOfflineFileUseCase: GetOfflineFileUseCase,
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    private val shareIntentLauncher: ShareIntentLauncher,
) : NodeShareStrategy {

    override val supportedSourceTypes: Set<NodeSourceType> = setOf(NodeSourceType.OFFLINE)

    override suspend fun share(node: TypedNode, provider: SingleNodeActionProvider) {
        val isConnected = monitorConnectivityUseCase().first()
        if (node is TypedFileNode) {
            val offlineFile = getOfflineFileForNode(node)
            if (offlineFile != null) {
                shareIntentLauncher.shareFile(node, offlineFile, provider)
            } else {
                Timber.e("Offline file not found for node: ${node.id}")
            }
        } else if (node is TypedFolderNode) {
            if (isConnected) {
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
                        }
                        .onFailure { Timber.e(it) }
                }
            } else {
                provider.postMessage(
                    provider.context.getString(NodesR.string.error_server_connection_problem)
                )
            }
        }
    }

    override suspend fun share(nodes: List<TypedNode>, provider: MultipleNodesActionProvider) {
        val isConnected = monitorConnectivityUseCase().first()
        val context = provider.context
        val fileNodeList = nodes.filterIsInstance<TypedFileNode>()
        val isAllFiles = fileNodeList.size == nodes.size
        if (isAllFiles) {
            val offlineFiles = fileNodeList.mapNotNull { getOfflineFileForNode(it) }
            if (offlineFiles.isNotEmpty()) {
                shareIntentLauncher.shareFiles(
                    context = context,
                    nodes = nodes,
                    fileNodes = fileNodeList,
                    files = offlineFiles
                )
            }
        } else {
            if (isConnected) {
                val uris = nodes.mapNotNull { node ->
                    runCatching {
                        exportNodesUseCase(
                            nodeToExport = node.id,
                            callerName = "ShareActionClickHandler:multiple:offline"
                        )
                    }.getOrElse { exception ->
                        Timber.e(exception)
                        null
                    }
                }
                shareIntentLauncher.shareLinks(context = context, links = uris, selectedNodes = nodes)
            } else {
                provider.postMessage(
                    context.getString(NodesR.string.error_server_connection_problem)
                )
            }
        }
    }

    private suspend fun getOfflineFileForNode(node: TypedFileNode): File? {
        return runCatching {
            getOfflineNodeInformationByNodeIdUseCase(node.id)?.let {
                getOfflineFileUseCase(it)
            }
        }.getOrElse {
            Timber.e(it)
            null
        }?.takeIf { it.exists() }
    }
}
