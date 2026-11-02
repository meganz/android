package mega.privacy.android.core.nodecomponents.di

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.core.nodecomponents.action.savetomega.CloudNodeSaveToMegaStrategy
import mega.privacy.android.core.nodecomponents.action.savetomega.NodeSaveToMegaStrategy
import mega.privacy.android.core.nodecomponents.sourcestrategy.NodeSourceStrategies
import mega.privacy.android.domain.entity.node.NodeSourceType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NodeSaveToMegaStrategyModuleTest {

    private val cloudNodeSaveToMegaStrategy = CloudNodeSaveToMegaStrategy(
        supportedSourceTypes = NodeSaveToMegaStrategyModule.provideCloudNodeSaveToMegaSources(),
    )

    private val underTest = NodeSourceStrategies<NodeSaveToMegaStrategy>(
        NodeSaveToMegaStrategyModule.provideNodeSaveToMegaStrategies(
            cloudNodeSaveToMegaStrategy = cloudNodeSaveToMegaStrategy,
        ),
        "NodeSaveToMegaStrategy",
    )

    /**
     * Reads the constants from the companion with reflection, so that a new built-in constant
     * without a Save to MEGA strategy fails the test below.
     */
    fun builtInTypes(): List<NodeSourceType> =
        NodeSourceType.Companion::class.java.declaredMethods
            .filter { it.parameterCount == 0 && it.returnType == NodeSourceType::class.java }
            .map { it.invoke(NodeSourceType.Companion) as NodeSourceType }

    @Test
    fun `test that builtInTypes finds the companion constants`() {
        assertThat(builtInTypes()).containsAtLeast(
            NodeSourceType.HOME,
            NodeSourceType.CLOUD_DRIVE,
            NodeSourceType.OFFLINE,
            NodeSourceType.MEDIA_PLAYER_ZIP_FILE,
        )
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that get resolves the cloud strategy for each built-in type`(type: NodeSourceType) {
        assertThat(underTest[type]).isSameInstanceAs(cloudNodeSaveToMegaStrategy)
    }
}
