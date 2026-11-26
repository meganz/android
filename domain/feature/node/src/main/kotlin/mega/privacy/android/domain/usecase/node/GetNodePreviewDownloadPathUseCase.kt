package mega.privacy.android.domain.usecase.node

import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.repository.CacheRepository
import javax.inject.Inject

/**
 * Use case to get the folder to download one version of a file node for preview.
 *
 * Each node version has its own folder, so that two nodes with the same name, or two versions of
 * one node, do not share a cache file. The folder is created if it does not exist.
 */
class GetNodePreviewDownloadPathUseCase @Inject constructor(
    private val cacheRepository: CacheRepository,
) {
    /**
     * Invoke
     *
     * @param node the file node to download for preview
     * @return the folder path, with a trailing separator
     */
    suspend operator fun invoke(node: FileNode): String =
        cacheRepository.getPreviewDownloadPathForNode(node.id.longValue, node.modificationTime)
}
