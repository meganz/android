package mega.privacy.android.domain.usecase.folderlink

import mega.privacy.android.domain.entity.node.FolderChildInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.FolderLinkRepository
import javax.inject.Inject

/**
 * Counts of a folder link folder's direct children: how many rows a list of the folder has, and
 * how many of them are media
 *
 * @property folderLinkRepository
 */
class GetFolderLinkChildInfoUseCase @Inject constructor(
    private val folderLinkRepository: FolderLinkRepository,
) {
    /**
     * Invoke
     *
     * @param nodeId the folder
     * @param includeMediaCount true to also count the images and videos, which costs more
     * @return the counts, or null when the SDK cannot answer
     */
    suspend operator fun invoke(
        nodeId: NodeId,
        includeMediaCount: Boolean = false,
    ): FolderChildInfo? = folderLinkRepository.getFolderChildInfo(
        nodeId = nodeId,
        includeMediaCount = includeMediaCount,
    )
}
