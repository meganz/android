package mega.privacy.android.core.nodecomponents.di

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.core.nodecomponents.action.info.FileNodeInfoOpener
import mega.privacy.android.core.nodecomponents.action.info.NodeInfoOpener
import mega.privacy.android.core.nodecomponents.action.info.OfflineNodeInfoOpener
import mega.privacy.android.core.nodecomponents.sourcestrategy.NodeSourceStrategies
import mega.privacy.android.domain.entity.node.NodeSourceType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.mock

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NodeInfoOpenerModuleTest {

    private val fileNodeInfoOpener = FileNodeInfoOpener(
        megaNavigator = mock(),
        supportedSourceTypes = NodeInfoOpenerModule.provideCloudNodeInfoSources(),
    )

    private val offlineNodeInfoOpener = OfflineNodeInfoOpener()

    private val underTest = NodeSourceStrategies<NodeInfoOpener>(
        NodeInfoOpenerModule.provideNodeInfoOpeners(
            fileNodeInfoOpener = fileNodeInfoOpener,
            offlineNodeInfoOpener = offlineNodeInfoOpener,
        ),
        "NodeInfoOpener",
    )

    /**
     * Reads the constants from the companion with reflection, so that a new built-in constant
     * without an info opener fails the tests below.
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
        )
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that get resolves the expected opener for each built-in type`(type: NodeSourceType) {
        val expected = if (type == NodeSourceType.OFFLINE) {
            offlineNodeInfoOpener
        } else {
            fileNodeInfoOpener
        }

        assertThat(underTest[type]).isSameInstanceAs(expected)
    }
}
