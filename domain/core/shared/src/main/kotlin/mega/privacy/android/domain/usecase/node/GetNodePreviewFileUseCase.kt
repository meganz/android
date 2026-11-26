package mega.privacy.android.domain.usecase.node

import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.repository.CacheRepository
import mega.privacy.android.domain.repository.FileSystemRepository
import mega.privacy.android.domain.usecase.favourites.GetOfflineFileUseCase
import mega.privacy.android.domain.usecase.filenode.IsValidNodeFileUseCase
import mega.privacy.android.domain.usecase.offline.GetOfflineNodeInformationByNodeIdUseCase
import java.io.File
import javax.inject.Inject

/**
 * Use case to get local file of a node
 *
 * if node is available offline use offline node for preview
 * if local file does not exists checks if there is a preview file in cache
 *
 * The cache preview file is found by name, size and modification time, so its fingerprint must be
 * equal to the node fingerprint before it is returned.
 */
class GetNodePreviewFileUseCase @Inject constructor(
    private val fileSystemRepository: FileSystemRepository,
    private val cacheRepository: CacheRepository,
    private val getOfflineNodeInformationByNodeIdUseCase: GetOfflineNodeInformationByNodeIdUseCase,
    private val getOfflineFileUseCase: GetOfflineFileUseCase,
    private val isValidNodeFileUseCase: IsValidNodeFileUseCase,
) {

    /**
     * Invoke
     * @param node [Node]
     */
    suspend operator fun invoke(node: TypedFileNode): File? {
        var file: File? = null
        if (node.isAvailableOffline) {
            getOfflineNodeInformationByNodeIdUseCase(node.id)?.let {
                file = getOfflineFileUseCase(it)
            }
        }
        return file ?: fileSystemRepository.getLocalFile(node)
        ?: cacheRepository.getPreviewFile(
            nodeHandle = node.id.longValue,
            fileName = node.name,
            fileSize = node.size,
            lastModifiedDate = node.modificationTime,
        )
            ?.takeIf { isValidNodeFileUseCase(node, it) }
    }
}
