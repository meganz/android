package mega.privacy.android.feature.devicecenter.di

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.core.nodecomponents.action.download.CloudNodeDownloadStrategy
import mega.privacy.android.core.nodecomponents.action.download.NodeDownloadStrategy
import mega.privacy.android.core.nodecomponents.action.info.FileNodeInfoOpener
import mega.privacy.android.core.nodecomponents.action.info.NodeInfoOpener
import mega.privacy.android.core.nodecomponents.action.info.OfflineNodeInfoOpener
import mega.privacy.android.core.nodecomponents.action.share.CloudNodeShareStrategy
import mega.privacy.android.core.nodecomponents.action.share.NodeShareStrategy
import mega.privacy.android.core.nodecomponents.action.share.OfflineNodeShareStrategy
import mega.privacy.android.core.nodecomponents.action.share.ZipFileNodeShareStrategy
import mega.privacy.android.core.nodecomponents.di.NodeDownloadStrategyModule
import mega.privacy.android.core.nodecomponents.di.NodeInfoOpenerModule
import mega.privacy.android.core.nodecomponents.di.NodeOptionsModule
import mega.privacy.android.core.nodecomponents.di.NodeOptionsNodeLoaderModule
import mega.privacy.android.core.nodecomponents.di.NodeShareStrategyModule
import mega.privacy.android.core.nodecomponents.menu.provider.NodeMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.registry.NodeMenuProviderRegistryImpl
import mega.privacy.android.core.nodecomponents.sheet.options.loader.ChatNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.CloudNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.FileLinkNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.FolderLinkNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.NodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.OfflineNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.ZipFileNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sourcestrategy.NodeSourceStrategies
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.node.BuiltInNodeSourcePolicies
import mega.privacy.android.domain.node.NodeSourcePolicyRegistryImpl
import mega.privacy.android.feature.devicecenter.domain.entity.DEVICE_CENTER
import mega.privacy.android.feature.devicecenter.domain.entity.DEVICE_CENTER_OTHER_DEVICE
import mega.privacy.android.feature.devicecenter.ui.menu.DeviceCenterMenuOptionsProvider
import mega.privacy.android.feature.devicecenter.ui.menu.OtherDeviceFolderMenuOptionsProvider
import mega.privacy.android.shared.nodes.policy.BuiltInNodeSourceUiPolicies
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito
import org.mockito.kotlin.mock

/**
 * Creates each registry and strategy family from the built-in contributions and the Device centre
 * contributions, as the dependency graph does. A registry or family throws when two contributions
 * claim the same source, and when no contribution claims a requested source.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DeviceCenterNodeSourceModuleTest {

    private fun sources() = listOf(
        NodeSourceType.DEVICE_CENTER,
        NodeSourceType.DEVICE_CENTER_OTHER_DEVICE,
    )

    @ParameterizedTest(name = "{0}")
    @MethodSource("sources")
    fun `test that the node source policy registry returns a policy for the source`(
        type: NodeSourceType,
    ) {
        val underTest = NodeSourcePolicyRegistryImpl(
            BuiltInNodeSourcePolicies.policies +
                    DeviceCenterNodeSourceModule.provideDeviceCenterNodeSourcePolicies()
        )

        assertThat(underTest[type].type).isEqualTo(type)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("sources")
    fun `test that the node source ui policy registry returns a policy for the source`(
        type: NodeSourceType,
    ) {
        val underTest = NodeSourceUiPolicyRegistryImpl(
            BuiltInNodeSourceUiPolicies.policies +
                    DeviceCenterNodeSourceModule.provideDeviceCenterNodeSourceUiPolicies()
        )

        assertThat(underTest[type].type).isEqualTo(type)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("sources")
    fun `test that the node info opener family resolves the file info opener for the source`(
        type: NodeSourceType,
    ) {
        val fileNodeInfoOpener = FileNodeInfoOpener(
            megaNavigator = mock(),
            supportedSourceTypes = NodeInfoOpenerModule.provideCloudNodeInfoSources() +
                    DeviceCenterNodeSourceModule.provideCloudNodeInfoSources(),
        )

        val underTest = NodeSourceStrategies<NodeInfoOpener>(
            NodeInfoOpenerModule.provideNodeInfoOpeners(
                fileNodeInfoOpener = fileNodeInfoOpener,
                offlineNodeInfoOpener = OfflineNodeInfoOpener(),
            ),
            "NodeInfoOpener",
        )

        assertThat(underTest[type]).isSameInstanceAs(fileNodeInfoOpener)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("sources")
    fun `test that the node share strategy family resolves the cloud strategy for the source`(
        type: NodeSourceType,
    ) {
        val cloudNodeShareStrategy = create(
            CloudNodeShareStrategy::class.java,
            NodeShareStrategyModule.provideCloudNodeShareSources() +
                    DeviceCenterNodeSourceModule.provideCloudNodeShareSources(),
        )

        val underTest = NodeSourceStrategies<NodeShareStrategy>(
            NodeShareStrategyModule.provideNodeShareStrategies(
                cloudNodeShareStrategy = cloudNodeShareStrategy,
                offlineNodeShareStrategy = create(OfflineNodeShareStrategy::class.java),
                zipFileNodeShareStrategy = create(ZipFileNodeShareStrategy::class.java),
            ),
            "NodeShareStrategy",
        )

        assertThat(underTest[type]).isSameInstanceAs(cloudNodeShareStrategy)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("sources")
    fun `test that the node download strategy family resolves the cloud strategy for the source`(
        type: NodeSourceType,
    ) {
        val cloudNodeDownloadStrategy = create(
            CloudNodeDownloadStrategy::class.java,
            NodeDownloadStrategyModule.provideCloudNodeDownloadSources() +
                    DeviceCenterNodeSourceModule.provideCloudNodeDownloadSources(),
        )

        val underTest = NodeSourceStrategies<NodeDownloadStrategy>(
            NodeDownloadStrategyModule.provideNodeDownloadStrategies(
                cloudNodeDownloadStrategy = cloudNodeDownloadStrategy,
            ),
            "NodeDownloadStrategy",
        )

        assertThat(underTest[type]).isSameInstanceAs(cloudNodeDownloadStrategy)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("sources")
    fun `test that the node options node loader family resolves the cloud loader for the source`(
        type: NodeSourceType,
    ) {
        val cloudNodeOptionsNodeLoader = create(
            CloudNodeOptionsNodeLoader::class.java,
            NodeOptionsNodeLoaderModule.provideCloudNodeOptionsNodeLoaderSources() +
                    DeviceCenterNodeSourceModule.provideCloudNodeOptionsNodeLoaderSources(),
        )

        val underTest = NodeSourceStrategies<NodeOptionsNodeLoader>(
            NodeOptionsNodeLoaderModule.provideNodeOptionsNodeLoaders(
                cloud = cloudNodeOptionsNodeLoader,
                fileLink = create(FileLinkNodeOptionsNodeLoader::class.java),
                folderLink = create(FolderLinkNodeOptionsNodeLoader::class.java),
                chat = create(ChatNodeOptionsNodeLoader::class.java),
                offline = create(OfflineNodeOptionsNodeLoader::class.java),
                zipFile = create(ZipFileNodeOptionsNodeLoader::class.java),
            ),
            "NodeOptionsNodeLoader",
        )

        assertThat(underTest[type]).isSameInstanceAs(cloudNodeOptionsNodeLoader)
    }

    @Test
    fun `test that the node menu provider registry supports both Device centre sources`() {
        val thisDevice = create(DeviceCenterMenuOptionsProvider::class.java)
        val otherDevice = create(OtherDeviceFolderMenuOptionsProvider::class.java)

        val underTest = NodeMenuProviderRegistryImpl(
            (builtInMenuProviders() +
                    DeviceCenterNodeSourceModule.provideDeviceCenterMenuOptionsProvider(thisDevice) +
                    DeviceCenterNodeSourceModule.provideOtherDeviceFolderMenuOptionsProvider(
                        otherDevice
                    )).toSet()
        )

        assertThat(underTest.isSourceTypeSupported(NodeSourceType.DEVICE_CENTER)).isTrue()
        assertThat(underTest.isSourceTypeSupported(NodeSourceType.DEVICE_CENTER_OTHER_DEVICE))
            .isTrue()
    }

    /**
     * Creates every provider that [NodeOptionsModule] contributes. Each bound provider is created
     * with mocked constructor arguments, because only its supported source type is read.
     */
    private fun builtInMenuProviders(): List<NodeMenuOptionsProvider> {
        val boundProviders = NodeOptionsModule::class.java.declaredMethods
            .filter {
                it.returnType == NodeMenuOptionsProvider::class.java && it.parameterCount == 1
            }
            .map { method -> create(method.parameterTypes.single()) as NodeMenuOptionsProvider }
        return boundProviders + NodeOptionsModule.provideEmptyNodeMenuOptionsProviders()
    }

    /**
     * Creates [type] with reflection, because some strategies have internal constructors. Each
     * argument is a mock, except a set argument, which gets [sourceTypes].
     */
    private fun <T> create(type: Class<T>, sourceTypes: Set<NodeSourceType> = emptySet()): T {
        val constructor = type.constructors.single()
        val arguments = constructor.parameterTypes.map {
            if (Set::class.java.isAssignableFrom(it)) sourceTypes else Mockito.mock(it)
        }.toTypedArray()
        return type.cast(constructor.newInstance(*arguments))
    }
}
