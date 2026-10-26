package mega.privacy.android.core.nodecomponents.sheet.options.loader

import mega.privacy.android.core.nodecomponents.mapper.ZipFileTypedNodeMapper
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.usecase.file.GetFileByPathUseCase
import timber.log.Timber
import javax.inject.Inject

/**
 * Loads the node of a file that the media player opens from a zip file.
 *
 * The node is loaded from the cloud first. When the cloud lookup returns null, the node is loaded
 * from the local file at [NodeOptionsNodeRequest.localFilePath], because a file in a zip file has
 * no cloud node. The fallback also runs when the cloud lookup fails.
 */
class ZipFileNodeOptionsNodeLoader @Inject constructor(
    private val cloudNodeOptionsNodeLoader: CloudNodeOptionsNodeLoader,
    private val getFileByPathUseCase: GetFileByPathUseCase,
    private val zipFileTypedNodeMapper: ZipFileTypedNodeMapper,
) : NodeOptionsNodeLoader {

    override val supportedSourceTypes = setOf(NodeSourceType.MEDIA_PLAYER_ZIP_FILE)

    override suspend fun load(request: NodeOptionsNodeRequest): NodeOptionsNode? =
        cloudNodeOptionsNodeLoader.load(request) ?: loadZipFileNode(request)

    private suspend fun loadZipFileNode(request: NodeOptionsNodeRequest): NodeOptionsNode? =
        request.localFilePath?.let { path ->
            runCatching { getFileByPathUseCase(path)?.let(zipFileTypedNodeMapper::invoke) }
                .onFailure {
                    Timber.e(it, "Failed to load zip file information for nodeId=${request.nodeId.longValue}")
                }
                .getOrNull()
        }?.let { NodeOptionsNode(node = it, isOwnedByAnotherUser = false) }
}
