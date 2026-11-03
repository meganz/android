package mega.privacy.android.feature.zipbrowser.action

import kotlinx.coroutines.launch
import mega.privacy.android.core.nodecomponents.action.MultipleNodesActionProvider
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.action.savetomega.NodeSaveToMegaStrategy
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.zipbrowser.ExtractZipEntryToFileUseCase
import mega.privacy.android.domain.zipbrowser.ZIP_BROWSER
import mega.privacy.android.navigation.destination.ShareFilesToMegaNavKey
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import timber.log.Timber
import javax.inject.Inject

/**
 * Copies an entry of a zip file to MEGA. An entry has no node to import, so it is extracted and
 * handed to the explorer that picks a destination folder and uploads it, as a selection is.
 */
class ZipEntrySaveToMegaStrategy @Inject constructor(
    private val extractZipEntryToFileUseCase: ExtractZipEntryToFileUseCase,
) : NodeSaveToMegaStrategy {

    override val supportedSourceTypes: Set<NodeSourceType> = setOf(NodeSourceType.ZIP_BROWSER)

    override fun saveToMega(node: TypedNode, provider: SingleNodeActionProvider) {
        if (node !is ZipEntryTypedFileNode) {
            Timber.w("The zip browser options sheet opened on a node that is not a file entry")
            return
        }
        val navigationHandler = provider.navigationHandler ?: return
        provider.coroutineScope.launch {
            runCatching { extractZipEntryToFileUseCase(node.archivePath, node.entryPath) }
                .mapCatching { path ->
                    requireNotNull(provider.viewModel.localFileProviderUri(path))
                }
                .onSuccess { uri ->
                    navigationHandler.navigate(
                        ShareFilesToMegaNavKey(shareUris = listOf(UriPath(uri)))
                    )
                }
                .onFailure { Timber.e(it, "Could not extract %s to upload it", node.name) }
        }
    }

    /**
     * Does nothing, because the zip browser offers no selection actions through the node options
     * and uploads a selection from its own screen.
     */
    override fun saveToMega(nodes: List<TypedNode>, provider: MultipleNodesActionProvider) {
        Timber.w("The zip browser uploads a selection from its own screen")
    }
}
