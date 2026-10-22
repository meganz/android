package mega.privacy.android.domain.usecase.search

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.SearchRoot
import mega.privacy.android.domain.node.NodeSourcePolicyRegistry
import mega.privacy.android.domain.repository.SearchRepository
import javax.inject.Inject

/**
 * The node a search runs below, for the screen the user searches from
 *
 * @property searchRepository
 * @property nodeSourcePolicyRegistry
 */
class GetSearchParentNodeIdUseCase @Inject constructor(
    private val searchRepository: SearchRepository,
    private val nodeSourcePolicyRegistry: NodeSourcePolicyRegistry,
) {
    /**
     * Invoke
     *
     * @param nodeSourceType which screen the search started from
     * @param parentHandle the folder the user is in, the invalid handle at a root
     * @return the folder to search below, or null to search the whole account
     */
    suspend operator fun invoke(
        nodeSourceType: NodeSourceType,
        parentHandle: NodeId,
    ): NodeId? {
        val invalidNodeHandle = searchRepository.getInvalidHandle()
        if (parentHandle.longValue != invalidNodeHandle.longValue) return parentHandle
        return when (nodeSourcePolicyRegistry[nodeSourceType].searchRoot) {
            SearchRoot.CloudRoot -> searchRepository.getRootNodeId()
            SearchRoot.RubbishRoot -> searchRepository.getRubbishNodeId()
            SearchRoot.BackupsRoot -> searchRepository.getBackUpNodeId()
            SearchRoot.None -> null
        }
    }
}
