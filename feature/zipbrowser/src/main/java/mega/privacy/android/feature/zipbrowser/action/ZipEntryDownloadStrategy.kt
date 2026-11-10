package mega.privacy.android.feature.zipbrowser.action

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import mega.privacy.android.core.nodecomponents.action.MultipleNodesActionProvider
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.action.download.NodeDownloadStrategy
import mega.privacy.android.core.nodecomponents.model.ZipFileTypedNode
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.usecase.zipbrowser.ExtractZipEntryToFileUseCase
import mega.privacy.android.domain.zipbrowser.ZIP_BROWSER
import mega.privacy.android.feature.zipbrowser.password.ZipArchivePasswords
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import timber.log.Timber
import java.io.File
import javax.inject.Inject

/**
 * Saves an entry of a zip file to the device. The entry is not on disk until it is asked for, so
 * it is extracted first and then copied like any other local file.
 */
class ZipEntryDownloadStrategy @Inject constructor(
    private val extractZipEntryToFileUseCase: ExtractZipEntryToFileUseCase,
    private val zipArchivePasswords: ZipArchivePasswords,
) : NodeDownloadStrategy {

    override val supportedSourceTypes: Set<NodeSourceType> = setOf(NodeSourceType.ZIP_BROWSER)

    override fun download(node: TypedNode, provider: SingleNodeActionProvider) {
        if (node !is ZipEntryTypedFileNode) {
            Timber.w("The zip browser options sheet opened on a node that is not a file entry")
            return
        }
        provider.coroutineScope.launch {
            runCatching {
                extractZipEntryToFileUseCase(
                    node.archivePath,
                    node.entryPath,
                    zipArchivePasswords[node.archivePath],
                )
            }.onSuccess { path ->
                provider.viewModel.downloadZipFile(
                    node = ZipFileTypedNode(File(path)),
                    withStartMessage = false,
                )
            }.onFailure {
                if (it is CancellationException) return@onFailure
                Timber.e(it, "Could not extract %s to save it", node.name)
                postZipEntryActionFailure(provider, it)
            }
        }
    }

    /**
     * Does nothing, because the zip browser offers no selection actions through the node options
     * and saves a selection from its own screen.
     */
    override fun download(nodes: List<TypedNode>, provider: MultipleNodesActionProvider) {
        Timber.w("The zip browser saves a selection from its own screen")
    }
}
