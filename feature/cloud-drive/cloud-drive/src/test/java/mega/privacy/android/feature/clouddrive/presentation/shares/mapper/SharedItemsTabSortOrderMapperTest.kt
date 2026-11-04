package mega.privacy.android.feature.clouddrive.presentation.shares.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.policy.BuiltInNodeSourceUiPolicies
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SharedItemsTabSortOrderMapperTest {

    private val underTest = SharedItemsTabSortOrderMapper(NodeSortConfigurationUiMapper())

    private val nodeSourceUiPolicyRegistry =
        NodeSourceUiPolicyRegistryImpl(BuiltInNodeSourceUiPolicies.policies)

    @ParameterizedTest(name = "{0} is kept on the {1} tab")
    @MethodSource("provideOfferedSortOrders")
    fun `test that invoke returns the saved sort order when the tab offers it`(
        savedSortOrder: SortOrder,
        nodeSourceType: NodeSourceType,
    ) {
        assertThat(underTest(savedSortOrder, sortOptionsOf(nodeSourceType)))
            .isEqualTo(savedSortOrder)
    }

    @ParameterizedTest(name = "{0} is replaced on the {1} tab")
    @MethodSource("provideNotOfferedSortOrders")
    fun `test that invoke returns name ascending when the tab does not offer the saved sort order`(
        savedSortOrder: SortOrder,
        nodeSourceType: NodeSourceType,
    ) {
        assertThat(underTest(savedSortOrder, sortOptionsOf(nodeSourceType)))
            .isEqualTo(SortOrder.ORDER_DEFAULT_ASC)
    }

    private fun sortOptionsOf(nodeSourceType: NodeSourceType): List<NodeSortOption> =
        nodeSourceUiPolicyRegistry[nodeSourceType].sortOptions

    private fun provideOfferedSortOrders() = Stream.of(
        Arguments.of(SortOrder.ORDER_CREATION_DESC, NodeSourceType.INCOMING_SHARES),
        Arguments.of(SortOrder.ORDER_SIZE_ASC, NodeSourceType.INCOMING_SHARES),
        Arguments.of(SortOrder.ORDER_SHARE_CREATION_ASC, NodeSourceType.OUTGOING_SHARES),
        Arguments.of(SortOrder.ORDER_FAV_DESC, NodeSourceType.OUTGOING_SHARES),
        Arguments.of(SortOrder.ORDER_LINK_CREATION_DESC, NodeSourceType.LINKS),
        Arguments.of(SortOrder.ORDER_LABEL_ASC, NodeSourceType.LINKS),
        Arguments.of(SortOrder.ORDER_DEFAULT_DESC, NodeSourceType.LINKS),
    )

    private fun provideNotOfferedSortOrders() = Stream.of(
        Arguments.of(SortOrder.ORDER_LINK_CREATION_ASC, NodeSourceType.INCOMING_SHARES),
        Arguments.of(SortOrder.ORDER_SHARE_CREATION_DESC, NodeSourceType.INCOMING_SHARES),
        Arguments.of(SortOrder.ORDER_FAV_ASC, NodeSourceType.INCOMING_SHARES),
        Arguments.of(SortOrder.ORDER_CREATION_ASC, NodeSourceType.OUTGOING_SHARES),
        Arguments.of(SortOrder.ORDER_LINK_CREATION_DESC, NodeSourceType.OUTGOING_SHARES),
        Arguments.of(SortOrder.ORDER_CREATION_DESC, NodeSourceType.LINKS),
        Arguments.of(SortOrder.ORDER_SHARE_CREATION_ASC, NodeSourceType.LINKS),
    )
}
