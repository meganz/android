package mega.privacy.android.core.nodecomponents.sourcestrategy

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.node.NodeSourceType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class NodeSourceStrategiesTest {

    private class FakeStrategy(override val supportedSourceTypes: Set<NodeSourceType>) :
        NodeSourceStrategy

    private class OtherFakeStrategy(override val supportedSourceTypes: Set<NodeSourceType>) :
        NodeSourceStrategy

    @Test
    fun `test that get returns the strategy when the type is claimed`() {
        val strategy = FakeStrategy(setOf(NodeSourceType.CLOUD_DRIVE))
        val underTest = NodeSourceStrategies(setOf(strategy), FAMILY)

        assertThat(underTest[NodeSourceType.CLOUD_DRIVE]).isSameInstanceAs(strategy)
    }

    @Test
    fun `test that get returns the strategy for each type when the strategy claims several types`() {
        val types = setOf(
            NodeSourceType.CLOUD_DRIVE,
            NodeSourceType.RUBBISH_BIN,
            NodeSourceType.OFFLINE,
        )
        val strategy = FakeStrategy(types)
        val other = FakeStrategy(setOf(NodeSourceType.LINKS))
        val underTest = NodeSourceStrategies(setOf(strategy, other), FAMILY)

        types.forEach { assertThat(underTest[it]).isSameInstanceAs(strategy) }
        assertThat(underTest[NodeSourceType.LINKS]).isSameInstanceAs(other)
    }

    @Test
    fun `test that init throws when two strategies claim the same type`() {
        val exception = assertThrows<IllegalArgumentException> {
            NodeSourceStrategies(
                setOf(
                    FakeStrategy(setOf(NodeSourceType.CLOUD_DRIVE)),
                    OtherFakeStrategy(setOf(NodeSourceType.CLOUD_DRIVE, NodeSourceType.LINKS)),
                ),
                FAMILY,
            )
        }

        assertThat(exception).hasMessageThat().contains(NodeSourceType.CLOUD_DRIVE.value)
        assertThat(exception).hasMessageThat().contains(FAMILY)
        assertThat(exception).hasMessageThat().contains(FakeStrategy::class.java.name)
        assertThat(exception).hasMessageThat().contains(OtherFakeStrategy::class.java.name)
    }

    @Test
    fun `test that get throws when no strategy claims the type`() {
        val underTest = NodeSourceStrategies(
            setOf(FakeStrategy(setOf(NodeSourceType.CLOUD_DRIVE))),
            FAMILY,
        )

        val exception = assertThrows<IllegalStateException> {
            underTest[NodeSourceType.FILE_LINK]
        }

        assertThat(exception).hasMessageThat().contains(NodeSourceType.FILE_LINK.value)
        assertThat(exception).hasMessageThat().contains(FAMILY)
    }

    private companion object {
        const val FAMILY = "FakeStrategy"
    }
}
