package mega.privacy.android.feature.zipbrowser.action

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import mega.privacy.android.core.nodecomponents.action.MultipleNodesActionProvider
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.action.savetomega.NodeSaveToMegaStrategy
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.usecase.zipbrowser.ExtractZipEntryToFileUseCase
import mega.privacy.android.domain.zipbrowser.ZIP_BROWSER
import mega.privacy.android.feature.zipbrowser.password.ZipArchivePasswords
import mega.privacy.android.navigation.destination.ShareFilesToMegaNavKey
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import timber.log.Timber
import javax.inject.Inject

/**
 * Copies an entry of a zip file to MEGA. An entry has no node to import, so it is extracted and its
 * local path is given to the explorer, which picks the destination folder and uploads the file.
 * The explorer gets a path and not a content uri, because the extracted file is in the app cache
 * and the shared-uri check drops every uri that points into the app private storage.
 */
class ZipEntrySaveToMegaStrategy @Inject constructor(
    private val extractZipEntryToFileUseCase: ExtractZipEntryToFileUseCase,
    private val zipArchivePasswords: ZipArchivePasswords,
) : NodeSaveToMegaStrategy {

    override val supportedSourceTypes: Set<NodeSourceType> = setOf(NodeSourceType.ZIP_BROWSER)

    override fun saveToMega(node: TypedNode, provider: SingleNodeActionProvider) {
        if (node !is ZipEntryTypedFileNode) {
            Timber.w("The zip browser options sheet opened on a node that is not a file entry")
            return
        }
        val navigationHandler = provider.navigationHandler ?: return
        provider.coroutineScope.launch {
            runCatching {
                extractZipEntryToFileUseCase(
                    node.archivePath,
                    node.entryPath,
                    zipArchivePasswords[node.archivePath],
                )
            }
                .onSuccess { path ->
                    navigationHandler.navigate(ShareFilesToMegaNavKey(localPaths = listOf(path)))
                }
                .onFailure {
                    if (it is CancellationException) return@onFailure
                    Timber.e(it, "Could not extract %s to upload it", node.name)
                    postZipEntryActionFailure(provider, it)
                }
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
