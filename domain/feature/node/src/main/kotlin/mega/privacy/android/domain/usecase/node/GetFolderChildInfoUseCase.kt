package mega.privacy.android.domain.usecase.node

import mega.privacy.android.domain.entity.node.FolderChildInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.NodeRepository
import javax.inject.Inject

/**
 * Counts of a folder's direct children: how many rows a list of the folder has, and how many of
 * them are media
 *
 * @property nodeRepository
 */
class GetFolderChildInfoUseCase @Inject constructor(
    private val nodeRepository: NodeRepository,
) {
    /**
     * Invoke
     *
     * @param nodeId the folder
     * @param excludeSensitives true so that sensitive (hidden) children are not counted, which
     * matches a list that excludes them
     * @param includeMediaCount true to also count the images and videos, which costs more
     * @return the counts, or null when the SDK cannot answer
     */
    suspend operator fun invoke(
        nodeId: NodeId,
        excludeSensitives: Boolean,
        includeMediaCount: Boolean = false,
    ): FolderChildInfo? = nodeRepository.getFolderChildInfo(
        nodeId = nodeId,
        excludeSensitives = excludeSensitives,
        includeMediaCount = includeMediaCount,
    )
}
