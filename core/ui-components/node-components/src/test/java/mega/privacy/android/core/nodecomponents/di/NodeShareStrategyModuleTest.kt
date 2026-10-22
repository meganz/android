package mega.privacy.android.core.nodecomponents.di

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.core.nodecomponents.action.share.CloudNodeShareStrategy
import mega.privacy.android.core.nodecomponents.action.share.NodeShareStrategy
import mega.privacy.android.core.nodecomponents.action.share.OfflineNodeShareStrategy
import mega.privacy.android.core.nodecomponents.action.share.ShareIntentLauncher
import mega.privacy.android.core.nodecomponents.action.share.ZipFileNodeShareStrategy
import mega.privacy.android.core.nodecomponents.sourcestrategy.NodeSourceStrategies
import mega.privacy.android.domain.entity.node.NodeSourceType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.mock

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NodeShareStrategyModuleTest {

    private val shareIntentLauncher = ShareIntentLauncher(mock())

    private val cloudNodeShareStrategy = CloudNodeShareStrategy(
        getLocalFilePathUseCase = mock(),
        exportNodesUseCase = mock(),
        shareIntentLauncher = shareIntentLauncher,
        supportedSourceTypes = NodeShareStrategyModule.provideCloudNodeShareSources(),
    )

    private val offlineNodeShareStrategy = OfflineNodeShareStrategy(
        exportNodesUseCase = mock(),
        getOfflineNodeInformationByNodeIdUseCase = mock(),
        getOfflineFileUseCase = mock(),
        monitorConnectivityUseCase = mock(),
        shareIntentLauncher = shareIntentLauncher,
    )

    private val zipFileNodeShareStrategy = ZipFileNodeShareStrategy(
        cloudNodeShareStrategy = cloudNodeShareStrategy,
        shareIntentLauncher = shareIntentLauncher,
    )

    private val underTest = NodeSourceStrategies<NodeShareStrategy>(
        NodeShareStrategyModule.provideNodeShareStrategies(
            cloudNodeShareStrategy = cloudNodeShareStrategy,
            offlineNodeShareStrategy = offlineNodeShareStrategy,
            zipFileNodeShareStrategy = zipFileNodeShareStrategy,
        ),
        "NodeShareStrategy",
    )

    /**
     * Reads the constants from the companion with reflection, so that a new built-in constant
     * without a share strategy fails the tests below.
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
    fun `test that get resolves the expected strategy for each built-in type`(type: NodeSourceType) {
        val expected = when (type) {
            NodeSourceType.OFFLINE -> offlineNodeShareStrategy
            NodeSourceType.MEDIA_PLAYER_ZIP_FILE -> zipFileNodeShareStrategy
            else -> cloudNodeShareStrategy
        }

        assertThat(underTest[type]).isSameInstanceAs(expected)
    }
}
