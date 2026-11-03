package mega.privacy.android.shared.nodes.policy

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt
import mega.privacy.android.shared.nodes.model.NodeSourceUiPolicy
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class NodeSourceUiPolicyRegistryImplTest {

    private val cloudDrivePolicy = uiPolicy(
        type = NodeSourceType.CLOUD_DRIVE,
        legacyViewType = NodeSourceTypeInt.FILE_BROWSER_ADAPTER,
    )
    private val offlinePolicy = uiPolicy(NodeSourceType.OFFLINE)

    @Test
    fun `test that get returns the policy of the requested type`() {
        val underTest = NodeSourceUiPolicyRegistryImpl(setOf(cloudDrivePolicy, offlinePolicy))

        assertThat(underTest[NodeSourceType.OFFLINE]).isEqualTo(offlinePolicy)
        assertThat(underTest[NodeSourceType.CLOUD_DRIVE]).isEqualTo(cloudDrivePolicy)
    }

    @Test
    fun `test that get returns the policy of a type declared outside the companion`() {
        val featurePolicy = uiPolicy(NodeSourceType("FEATURE_OWNED_SOURCE"))
        val underTest = NodeSourceUiPolicyRegistryImpl(setOf(cloudDrivePolicy, featurePolicy))

        assertThat(underTest[NodeSourceType("FEATURE_OWNED_SOURCE")]).isEqualTo(featurePolicy)
    }

    @Test
    fun `test that all returns every contributed policy`() {
        val underTest = NodeSourceUiPolicyRegistryImpl(setOf(cloudDrivePolicy, offlinePolicy))

        assertThat(underTest.all).containsExactly(cloudDrivePolicy, offlinePolicy)
    }

    @Test
    fun `test that the registry throws when two policies have the same type`() {
        val duplicate = cloudDrivePolicy.copy(legacyViewType = null)

        val exception = assertThrows<IllegalArgumentException> {
            NodeSourceUiPolicyRegistryImpl(setOf(cloudDrivePolicy, duplicate))
        }

        assertThat(exception).hasMessageThat().contains(NodeSourceType.CLOUD_DRIVE.value)
    }

    @Test
    fun `test that get throws when no policy is contributed for the type`() {
        val underTest = NodeSourceUiPolicyRegistryImpl(setOf(cloudDrivePolicy))

        val exception = assertThrows<IllegalStateException> {
            underTest[NodeSourceType.OFFLINE]
        }

        assertThat(exception).hasMessageThat().contains(NodeSourceType.OFFLINE.value)
        assertThat(exception).hasMessageThat().contains("must contribute a NodeSourceUiPolicy")
    }

    private fun uiPolicy(
        type: NodeSourceType,
        legacyViewType: Int? = null,
    ) = NodeSourceUiPolicy(
        type = type,
        sortOptions = listOf(NodeSortOption.Name),
        folderSortOptions = listOf(NodeSortOption.Name),
        legacyViewType = legacyViewType,
        searchPlaceholder = null,
        allowsUpload = true,
        offersMediaDiscovery = false,
        showsContactVerificationBanner = false,
        offersImportFromAnotherCloud = false,
    )
}
