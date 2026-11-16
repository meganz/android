package mega.privacy.android.shared.nodes.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.node.NodeSourcePolicy
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.SearchRoot
import mega.privacy.android.domain.entity.node.SortOrderPreference
import mega.privacy.android.domain.entity.search.SearchTarget
import mega.privacy.android.domain.node.NodeSourcePolicyRegistryImpl
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

/**
 * Test class for [NodeSourceTypeToSearchTargetMapper]
 *
 * The built-in policies are internal to :domain:feature:node, so this test registers its own
 * policies. NodeSourcePolicyModuleTest checks the search target of each built-in source.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class NodeSourceTypeToSearchTargetMapperTest {
    private lateinit var underTest: NodeSourceTypeToSearchTargetMapper

    private val featureSourceType = NodeSourceType("FEATURE_SOURCE")

    @BeforeAll
    fun setUp() {
        underTest = NodeSourceTypeToSearchTargetMapper(
            nodeSourcePolicyRegistry = NodeSourcePolicyRegistryImpl(
                setOf(
                    policy(NodeSourceType.INCOMING_SHARES, SearchTarget.INCOMING_SHARE),
                    policy(NodeSourceType.OUTGOING_SHARES, SearchTarget.OUTGOING_SHARE),
                    policy(NodeSourceType.LINKS, SearchTarget.LINKS_SHARE),
                    policy(NodeSourceType.CLOUD_DRIVE, SearchTarget.ROOT_NODES),
                    policy(featureSourceType, SearchTarget.LINKS_SHARE),
                )
            )
        )
    }

    @ParameterizedTest(name = "when node source type is {0}, then the search target is {1}")
    @MethodSource("provideParameters")
    fun `test that invoke returns the search target of the source policy`(
        nodeSourceType: NodeSourceType,
        searchTarget: SearchTarget,
    ) {
        assertThat(underTest(nodeSourceType)).isEqualTo(searchTarget)
    }

    @Test
    fun `test that invoke throws when the source has no policy`() {
        assertThrows<IllegalStateException> {
            underTest(NodeSourceType.RUBBISH_BIN)
        }
    }

    private fun provideParameters() = Stream.of(
        Arguments.of(NodeSourceType.INCOMING_SHARES, SearchTarget.INCOMING_SHARE),
        Arguments.of(NodeSourceType.OUTGOING_SHARES, SearchTarget.OUTGOING_SHARE),
        Arguments.of(NodeSourceType.LINKS, SearchTarget.LINKS_SHARE),
        Arguments.of(NodeSourceType.CLOUD_DRIVE, SearchTarget.ROOT_NODES),
        Arguments.of(featureSourceType, SearchTarget.LINKS_SHARE),
    )

    private fun policy(type: NodeSourceType, searchTarget: SearchTarget) = NodeSourcePolicy(
        type = type,
        tracksOfflineAvailability = true,
        nodesAreOfflineCopies = false,
        downloadsAsPublicNodes = false,
        sortOrderPreference = SortOrderPreference.Cloud,
        searchTarget = searchTarget,
        searchRoot = SearchRoot.None,
        isShared = false,
        excludesHiddenNodes = true,
        showsContactVerification = false,
        searchesPublicNodes = false,
        accessCanChange = false,
    )
}
