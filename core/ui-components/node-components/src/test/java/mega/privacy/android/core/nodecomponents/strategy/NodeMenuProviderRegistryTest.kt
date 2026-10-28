package mega.privacy.android.core.nodecomponents.strategy

import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.privacy.android.core.nodecomponents.di.NodeOptionsModule
import mega.privacy.android.core.nodecomponents.menu.provider.EmptyNodeMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.NodeMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.registry.NodeMenuProviderRegistryImpl
import mega.privacy.android.core.nodecomponents.model.NodeBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.model.NodeSelectionMenuItem
import mega.privacy.android.domain.entity.node.NodeSourceType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito
import org.mockito.kotlin.mock

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NodeMenuProviderRegistryTest {

    private val bottomSheetOptions = setOf<NodeBottomSheetMenuItem<MenuActionWithIcon>>(mock())
    private val selectionModeOptions = setOf<NodeSelectionMenuItem<MenuActionWithIcon>>(mock())

    private val cloudDriveProvider = provider(NodeSourceType.CLOUD_DRIVE)
    private val rubbishBinProvider = provider(NodeSourceType.RUBBISH_BIN)

    /**
     * Source types that are companion constants but get their provider from a feature module, so
     * [NodeOptionsModule] must not contribute one.
     */
    private val featureContributedTypes = setOf(NodeSourceType.ZIP_BROWSER)

    /**
     * Reads the constants from the companion with reflection, so that a new built-in constant
     * without a provider fails the tests below.
     */
    private fun builtInTypes(): List<NodeSourceType> =
        NodeSourceType.Companion::class.java.declaredMethods
            .filter { it.parameterCount == 0 && it.returnType == NodeSourceType::class.java }
            .map { it.invoke(NodeSourceType.Companion) as NodeSourceType }
            .filterNot { it in featureContributedTypes }

    /**
     * Creates every provider that [NodeOptionsModule] contributes. Each bound provider is created
     * with mocked constructor arguments, because only its supportedSourceType is read.
     */
    private fun builtInProviders(): List<NodeMenuOptionsProvider> {
        val boundProviders = NodeOptionsModule::class.java.declaredMethods
            .filter {
                it.returnType == NodeMenuOptionsProvider::class.java && it.parameterCount == 1
            }
            .map { method ->
                val constructor = method.parameterTypes.single().constructors.single()
                val arguments = constructor.parameterTypes.map { Mockito.mock(it) }.toTypedArray()
                constructor.newInstance(*arguments) as NodeMenuOptionsProvider
            }
        return boundProviders + NodeOptionsModule.provideEmptyNodeMenuOptionsProviders()
    }

    @Test
    fun `test that getBottomSheetOptions returns the options of the provider of the source type`() {
        val underTest = NodeMenuProviderRegistryImpl(setOf(cloudDriveProvider, rubbishBinProvider))

        assertThat(underTest.getBottomSheetOptions(NodeSourceType.CLOUD_DRIVE))
            .isEqualTo(bottomSheetOptions)
    }

    @Test
    fun `test that getSelectionModeOptions returns the options of the provider of the source type`() {
        val underTest = NodeMenuProviderRegistryImpl(setOf(cloudDriveProvider, rubbishBinProvider))

        assertThat(underTest.getSelectionModeOptions(NodeSourceType.RUBBISH_BIN))
            .isEqualTo(selectionModeOptions)
    }

    @Test
    fun `test that getBottomSheetOptions returns empty options when the provider is an EmptyNodeMenuOptionsProvider`() {
        val underTest = NodeMenuProviderRegistryImpl(
            setOf(EmptyNodeMenuOptionsProvider(NodeSourceType.SEARCH))
        )

        assertThat(underTest.getBottomSheetOptions(NodeSourceType.SEARCH)).isEmpty()
        assertThat(underTest.getSelectionModeOptions(NodeSourceType.SEARCH)).isEmpty()
    }

    @Test
    fun `test that getBottomSheetOptions throws when no provider is contributed for the source type`() {
        val underTest = NodeMenuProviderRegistryImpl(setOf(cloudDriveProvider))

        val exception = assertThrows<IllegalStateException> {
            underTest.getBottomSheetOptions(NodeSourceType.RUBBISH_BIN)
        }

        assertThat(exception).hasMessageThat().contains(NodeSourceType.RUBBISH_BIN.value)
    }

    @Test
    fun `test that getSelectionModeOptions throws when no provider is contributed for the source type`() {
        val underTest = NodeMenuProviderRegistryImpl(setOf(cloudDriveProvider))

        val exception = assertThrows<IllegalStateException> {
            underTest.getSelectionModeOptions(NodeSourceType.RUBBISH_BIN)
        }

        assertThat(exception).hasMessageThat().contains(NodeSourceType.RUBBISH_BIN.value)
    }

    @Test
    fun `test that the registry throws when two providers have the same source type`() {
        val exception = assertThrows<IllegalArgumentException> {
            NodeMenuProviderRegistryImpl(
                setOf(cloudDriveProvider, EmptyNodeMenuOptionsProvider(NodeSourceType.CLOUD_DRIVE))
            )
        }

        assertThat(exception).hasMessageThat().contains(NodeSourceType.CLOUD_DRIVE.value)
    }

    @Test
    fun `test that isSourceTypeSupported returns true when a provider is contributed for the source type`() {
        val underTest = NodeMenuProviderRegistryImpl(setOf(cloudDriveProvider))

        assertThat(underTest.isSourceTypeSupported(NodeSourceType.CLOUD_DRIVE)).isTrue()
    }

    @Test
    fun `test that isSourceTypeSupported returns false when no provider is contributed for the source type`() {
        val underTest = NodeMenuProviderRegistryImpl(setOf(cloudDriveProvider))

        assertThat(underTest.isSourceTypeSupported(NodeSourceType.RUBBISH_BIN)).isFalse()
    }

    @Test
    fun `test that builtInTypes finds the companion constants`() {
        assertThat(builtInTypes()).containsAtLeast(
            NodeSourceType.HOME,
            NodeSourceType.CLOUD_DRIVE,
            NodeSourceType.CONTINUE_WHERE_LEFT_OFF,
        )
    }

    @Test
    fun `test that NodeOptionsModule contributes exactly one provider for each companion constant`() {
        assertThat(builtInProviders().map { it.supportedSourceType })
            .containsExactlyElementsIn(builtInTypes())
    }

    @Test
    fun `test that the registry is created from the providers of NodeOptionsModule`() {
        val underTest = NodeMenuProviderRegistryImpl(builtInProviders().toSet())

        builtInTypes().forEach {
            assertThat(underTest.isSourceTypeSupported(it)).isTrue()
        }
    }

    private fun provider(type: NodeSourceType) = object : NodeMenuOptionsProvider {
        override val supportedSourceType = type
        override fun getBottomSheetOptions() = bottomSheetOptions
        override fun getSelectionModeOptions() = selectionModeOptions
    }
}
