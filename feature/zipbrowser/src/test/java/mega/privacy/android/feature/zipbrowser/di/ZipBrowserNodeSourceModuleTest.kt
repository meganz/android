package mega.privacy.android.feature.zipbrowser.di

import com.google.common.truth.Truth.assertThat
import dagger.Lazy
import mega.privacy.android.core.nodecomponents.action.download.CloudNodeDownloadStrategy
import mega.privacy.android.core.nodecomponents.action.download.NodeDownloadStrategy
import mega.privacy.android.core.nodecomponents.action.info.FileNodeInfoOpener
import mega.privacy.android.core.nodecomponents.action.info.NodeInfoOpener
import mega.privacy.android.core.nodecomponents.action.info.OfflineNodeInfoOpener
import mega.privacy.android.core.nodecomponents.action.savetomega.CloudNodeSaveToMegaStrategy
import mega.privacy.android.core.nodecomponents.action.savetomega.NodeSaveToMegaStrategy
import mega.privacy.android.core.nodecomponents.action.share.CloudNodeShareStrategy
import mega.privacy.android.core.nodecomponents.action.share.NodeShareStrategy
import mega.privacy.android.core.nodecomponents.action.share.OfflineNodeShareStrategy
import mega.privacy.android.core.nodecomponents.action.share.ZipFileNodeShareStrategy
import mega.privacy.android.core.nodecomponents.di.NodeDownloadStrategyModule
import mega.privacy.android.core.nodecomponents.di.NodeInfoOpenerModule
import mega.privacy.android.core.nodecomponents.di.NodeOptionsModule
import mega.privacy.android.core.nodecomponents.di.NodeOptionsNodeLoaderModule
import mega.privacy.android.core.nodecomponents.di.NodeSaveToMegaStrategyModule
import mega.privacy.android.core.nodecomponents.di.NodeShareStrategyModule
import mega.privacy.android.core.nodecomponents.menu.menuitem.DownloadBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.provider.NodeMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.registry.NodeMenuProviderRegistryImpl
import mega.privacy.android.core.nodecomponents.sheet.options.loader.ChatNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.CloudNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.FileLinkNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.FolderLinkNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.NodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.OfflineNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.ZipFileNodeOptionsNodeLoader
import mega.privacy.android.feature.zipbrowser.action.ZipEntryDownloadStrategy
import mega.privacy.android.feature.zipbrowser.action.ZipEntrySaveToMegaStrategy
import mega.privacy.android.feature.zipbrowser.menu.CopyToMegaBottomSheetMenuItem
import mega.privacy.android.feature.zipbrowser.options.ZipEntryNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sourcestrategy.NodeSourceStrategies
import mega.privacy.android.domain.di.ZipBrowserNodeSourcePolicyModule
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.node.BuiltInNodeSourcePolicies
import mega.privacy.android.domain.node.NodeSourcePolicyRegistryImpl
import mega.privacy.android.domain.zipbrowser.ZIP_BROWSER
import mega.privacy.android.feature.zipbrowser.menu.ZipBrowserMenuOptionsProvider
import mega.privacy.android.shared.nodes.policy.BuiltInNodeSourceUiPolicies
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.Mockito
import org.mockito.kotlin.mock

/**
 * Creates each registry and strategy family from the built-in contributions and the zip browser
 * contributions, as the dependency graph does. A registry or family throws when it is created if
 * two contributions claim the same source, so each test also checks that ZIP_BROWSER is claimed
 * exactly once.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipBrowserNodeSourceModuleTest {

    @Test
    fun `test that the node source policy registry returns the zip browser policy for ZIP_BROWSER`() {
        val zipBrowserPolicy = ZipBrowserNodeSourcePolicyModule.provideZipBrowserNodeSourcePolicy()

        val underTest =
            NodeSourcePolicyRegistryImpl(BuiltInNodeSourcePolicies.policies + zipBrowserPolicy)

        assertThat(underTest[NodeSourceType.ZIP_BROWSER]).isSameInstanceAs(zipBrowserPolicy)
    }

    @Test
    fun `test that the node source ui policy registry returns the zip browser policy for ZIP_BROWSER`() {
        val zipBrowserUiPolicy = ZipBrowserNodeSourceModule.provideZipBrowserNodeSourceUiPolicy()

        val underTest =
            NodeSourceUiPolicyRegistryImpl(BuiltInNodeSourceUiPolicies.policies + zipBrowserUiPolicy)

        assertThat(underTest[NodeSourceType.ZIP_BROWSER]).isSameInstanceAs(zipBrowserUiPolicy)
    }

    @Test
    fun `test that the node info opener family resolves the file info opener for ZIP_BROWSER`() {
        val fileNodeInfoOpener = FileNodeInfoOpener(
            megaNavigator = mock(),
            supportedSourceTypes = NodeInfoOpenerModule.provideCloudNodeInfoSources() +
                    ZipBrowserNodeSourceModule.provideZipBrowserCloudNodeInfoSource(),
        )

        val underTest = NodeSourceStrategies<NodeInfoOpener>(
            NodeInfoOpenerModule.provideNodeInfoOpeners(
                fileNodeInfoOpener = fileNodeInfoOpener,
                offlineNodeInfoOpener = OfflineNodeInfoOpener(),
            ),
            "NodeInfoOpener",
        )

        assertThat(underTest[NodeSourceType.ZIP_BROWSER]).isSameInstanceAs(fileNodeInfoOpener)
    }

    @Test
    fun `test that the node share strategy family resolves the cloud strategy for ZIP_BROWSER`() {
        val cloudNodeShareStrategy = create(
            CloudNodeShareStrategy::class.java,
            NodeShareStrategyModule.provideCloudNodeShareSources() +
                    ZipBrowserNodeSourceModule.provideZipBrowserCloudNodeShareSource(),
        )

        val underTest = NodeSourceStrategies<NodeShareStrategy>(
            NodeShareStrategyModule.provideNodeShareStrategies(
                cloudNodeShareStrategy = cloudNodeShareStrategy,
                offlineNodeShareStrategy = create(OfflineNodeShareStrategy::class.java),
                zipFileNodeShareStrategy = create(ZipFileNodeShareStrategy::class.java),
            ),
            "NodeShareStrategy",
        )

        assertThat(underTest[NodeSourceType.ZIP_BROWSER]).isSameInstanceAs(cloudNodeShareStrategy)
    }

    @Test
    fun `test that the node download strategy family resolves the zip entry strategy for ZIP_BROWSER`() {
        val zipEntryDownloadStrategy = create(ZipEntryDownloadStrategy::class.java)

        val underTest = NodeSourceStrategies<NodeDownloadStrategy>(
            NodeDownloadStrategyModule.provideNodeDownloadStrategies(
                cloudNodeDownloadStrategy = create(
                    CloudNodeDownloadStrategy::class.java,
                    NodeDownloadStrategyModule.provideCloudNodeDownloadSources(),
                ),
            ) + ZipBrowserNodeSourceModule.provideZipEntryDownloadStrategy(zipEntryDownloadStrategy),
            "NodeDownloadStrategy",
        )

        assertThat(underTest[NodeSourceType.ZIP_BROWSER]).isSameInstanceAs(zipEntryDownloadStrategy)
    }

    @Test
    fun `test that the node save to mega strategy family resolves the zip entry strategy for ZIP_BROWSER`() {
        val zipEntrySaveToMegaStrategy = create(ZipEntrySaveToMegaStrategy::class.java)

        val underTest = NodeSourceStrategies<NodeSaveToMegaStrategy>(
            NodeSaveToMegaStrategyModule.provideNodeSaveToMegaStrategies(
                cloudNodeSaveToMegaStrategy = create(
                    CloudNodeSaveToMegaStrategy::class.java,
                    NodeSaveToMegaStrategyModule.provideCloudNodeSaveToMegaSources(),
                ),
            ) + ZipBrowserNodeSourceModule.provideZipEntrySaveToMegaStrategy(
                zipEntrySaveToMegaStrategy
            ),
            "NodeSaveToMegaStrategy",
        )

        assertThat(underTest[NodeSourceType.ZIP_BROWSER]).isSameInstanceAs(zipEntrySaveToMegaStrategy)
    }

    @Test
    fun `test that the node options node loader family resolves the zip entry loader for ZIP_BROWSER`() {
        val zipEntryNodeOptionsNodeLoader = create(ZipEntryNodeOptionsNodeLoader::class.java)
        val cloudNodeOptionsNodeLoader = create(
            CloudNodeOptionsNodeLoader::class.java,
            NodeOptionsNodeLoaderModule.provideCloudNodeOptionsNodeLoaderSources(),
        )

        val underTest = NodeSourceStrategies<NodeOptionsNodeLoader>(
            NodeOptionsNodeLoaderModule.provideNodeOptionsNodeLoaders(
                cloud = cloudNodeOptionsNodeLoader,
                fileLink = create(FileLinkNodeOptionsNodeLoader::class.java),
                folderLink = create(FolderLinkNodeOptionsNodeLoader::class.java),
                chat = create(ChatNodeOptionsNodeLoader::class.java),
                offline = create(OfflineNodeOptionsNodeLoader::class.java),
                zipFile = create(ZipFileNodeOptionsNodeLoader::class.java),
            ) + ZipBrowserNodeSourceModule.provideZipEntryNodeOptionsNodeLoader(
                zipEntryNodeOptionsNodeLoader
            ),
            "NodeOptionsNodeLoader",
        )

        assertThat(underTest[NodeSourceType.ZIP_BROWSER])
            .isSameInstanceAs(zipEntryNodeOptionsNodeLoader)
    }

    @Test
    fun `test that the node menu provider registry returns the zip browser options for ZIP_BROWSER`() {
        val downloadMenuItem = mock<DownloadBottomSheetMenuItem>()
        val copyToMegaMenuItem = mock<CopyToMegaBottomSheetMenuItem>()
        val zipBrowserMenuOptionsProvider = ZipBrowserMenuOptionsProvider(
            downloadMenuItem = Lazy { downloadMenuItem },
            copyToMegaMenuItem = Lazy { copyToMegaMenuItem },
        )

        val underTest = NodeMenuProviderRegistryImpl(
            (builtInMenuProviders() + zipBrowserMenuOptionsProvider).toSet()
        )

        assertThat(underTest.getBottomSheetOptions(NodeSourceType.ZIP_BROWSER))
            .containsExactly(downloadMenuItem, copyToMegaMenuItem)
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
     * argument is a mock, except a set argument, which gets [sourceTypes], so that a strategy that
     * claims an injected set of sources claims [sourceTypes].
     */
    private fun <T> create(type: Class<T>, sourceTypes: Set<NodeSourceType> = emptySet()): T {
        val constructor = type.constructors.single()
        val arguments = constructor.parameterTypes.map {
            if (Set::class.java.isAssignableFrom(it)) sourceTypes else Mockito.mock(it)
        }.toTypedArray()
        return type.cast(constructor.newInstance(*arguments))
    }
}
