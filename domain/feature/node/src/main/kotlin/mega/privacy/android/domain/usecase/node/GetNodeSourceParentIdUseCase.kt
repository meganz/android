package mega.privacy.android.domain.usecase.node

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.SearchRoot
import mega.privacy.android.domain.node.NodeSourcePolicyRegistry
import mega.privacy.android.domain.repository.SearchRepository
import javax.inject.Inject

/**
 * The folder a listing or search of a node source runs under
 *
 * @property searchRepository
 * @property nodeSourcePolicyRegistry
 */
class GetNodeSourceParentIdUseCase @Inject constructor(
    private val searchRepository: SearchRepository,
    private val nodeSourcePolicyRegistry: NodeSourcePolicyRegistry,
) {
    /**
     * Invoke
     *
     * @param nodeSourceType the screen the user is in
     * @param parentHandle the folder the user is in, the invalid handle at a root
     * @return [parentHandle] when it is a folder, the root of the source at the invalid handle,
     * or null when the source has no single root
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
