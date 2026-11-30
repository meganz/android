package mega.privacy.android.domain.node

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.node.NodeSourcePolicy
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.SearchRoot
import mega.privacy.android.domain.entity.node.SortOrderPreference
import mega.privacy.android.domain.entity.search.SearchTarget
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class NodeSourcePolicyRegistryImplTest {

    private val cloudDrivePolicy = policy(NodeSourceType.CLOUD_DRIVE)
    private val offlinePolicy = policy(NodeSourceType.OFFLINE, nodesAreOfflineCopies = true)

    @Test
    fun `test that get returns the policy of the requested type`() {
        val underTest = NodeSourcePolicyRegistryImpl(setOf(cloudDrivePolicy, offlinePolicy))

        assertThat(underTest[NodeSourceType.OFFLINE]).isEqualTo(offlinePolicy)
        assertThat(underTest[NodeSourceType.CLOUD_DRIVE]).isEqualTo(cloudDrivePolicy)
    }

    @Test
    fun `test that get returns the policy of a type declared outside the companion`() {
        val featureType = NodeSourceType("FEATURE_OWNED_SOURCE")
        val featurePolicy = policy(featureType)
        val underTest = NodeSourcePolicyRegistryImpl(setOf(cloudDrivePolicy, featurePolicy))

        assertThat(underTest[NodeSourceType("FEATURE_OWNED_SOURCE")]).isEqualTo(featurePolicy)
    }

    @Test
    fun `test that all returns every contributed policy`() {
        val underTest = NodeSourcePolicyRegistryImpl(setOf(cloudDrivePolicy, offlinePolicy))

        assertThat(underTest.all).containsExactly(cloudDrivePolicy, offlinePolicy)
    }

    @Test
    fun `test that the registry throws when two policies have the same type`() {
        val duplicate = cloudDrivePolicy.copy(downloadsAsPublicNodes = true)

        val exception = assertThrows<IllegalArgumentException> {
            NodeSourcePolicyRegistryImpl(setOf(cloudDrivePolicy, duplicate))
        }

        assertThat(exception).hasMessageThat().contains(NodeSourceType.CLOUD_DRIVE.value)
    }

    @Test
    fun `test that get throws when no policy is contributed for the type`() {
        val underTest = NodeSourcePolicyRegistryImpl(setOf(cloudDrivePolicy))

        val exception = assertThrows<IllegalStateException> {
            underTest[NodeSourceType.OFFLINE]
        }

        assertThat(exception).hasMessageThat().contains(NodeSourceType.OFFLINE.value)
        assertThat(exception).hasMessageThat().contains("must contribute a NodeSourcePolicy")
    }

    private fun policy(
        type: NodeSourceType,
        nodesAreOfflineCopies: Boolean = false,
    ) = NodeSourcePolicy(
        type = type,
        tracksOfflineAvailability = true,
        nodesAreOfflineCopies = nodesAreOfflineCopies,
        downloadsAsPublicNodes = false,
        sortOrderPreference = SortOrderPreference.Cloud,
        searchTarget = SearchTarget.ROOT_NODES,
        searchRoot = SearchRoot.None,
        isShared = false,
        excludesHiddenNodes = true,
        showsContactVerification = false,
        searchesPublicNodes = false,
        accessCanChange = false,
    )
}
