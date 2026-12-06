package mega.privacy.android.feature.devicecenter.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.ElementsIntoSet
import dagger.multibindings.IntoSet
import mega.privacy.android.core.nodecomponents.menu.provider.NodeMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeDownloadSources
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeInfoSources
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeOptionsNodeLoaderSources
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeSaveToMegaSources
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeShareSources
import mega.privacy.android.domain.entity.node.NodeSourcePolicy
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.SearchRoot
import mega.privacy.android.domain.entity.node.SortOrderPreference
import mega.privacy.android.domain.entity.search.SearchTarget
import mega.privacy.android.feature.devicecenter.domain.entity.DEVICE_CENTER
import mega.privacy.android.feature.devicecenter.domain.entity.DEVICE_CENTER_OTHER_DEVICE
import mega.privacy.android.feature.devicecenter.ui.menu.DeviceCenterMenuOptionsProvider
import mega.privacy.android.feature.devicecenter.ui.menu.OtherDeviceFolderMenuOptionsProvider
import mega.privacy.android.shared.nodes.model.NodeSourceUiPolicy

/**
 * Contributes the node sources of the Device centre folder rows. A row shows a cloud node, so both
 * sources claim the cloud behaviour of each strategy family.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object DeviceCenterNodeSourceModule {

    private val deviceCenterSources = setOf(
        NodeSourceType.DEVICE_CENTER,
        NodeSourceType.DEVICE_CENTER_OTHER_DEVICE,
    )

    /**
     * Provides the policies of the Device centre sources.
     */
    @Provides
    @ElementsIntoSet
    fun provideDeviceCenterNodeSourcePolicies(): Set<NodeSourcePolicy> =
        deviceCenterSources.map { cloudPolicy(it) }.toSet()

    /**
     * Provides the UI policies of the Device centre sources, which the node options sheet reads.
     * The Device centre has no sort menu, search bar or upload, so the sort, search and upload
     * fields are empty, `null` or `false`.
     */
    @Provides
    @ElementsIntoSet
    fun provideDeviceCenterNodeSourceUiPolicies(): Set<NodeSourceUiPolicy> =
        deviceCenterSources.map { uiPolicy(it) }.toSet()

    /**
     * Provides the menu options of the folder rows of this device.
     */
    @Provides
    @IntoSet
    fun provideDeviceCenterMenuOptionsProvider(
        provider: DeviceCenterMenuOptionsProvider,
    ): NodeMenuOptionsProvider = provider

    /**
     * Provides the menu options of the folder rows of another device.
     */
    @Provides
    @IntoSet
    fun provideOtherDeviceFolderMenuOptionsProvider(
        provider: OtherDeviceFolderMenuOptionsProvider,
    ): NodeMenuOptionsProvider = provider

    /**
     * Claims the cloud node options node loader.
     */
    @Provides
    @ElementsIntoSet
    @CloudNodeOptionsNodeLoaderSources
    fun provideCloudNodeOptionsNodeLoaderSources(): Set<NodeSourceType> = deviceCenterSources

    /**
     * Claims the cloud file info opener.
     */
    @Provides
    @ElementsIntoSet
    @CloudNodeInfoSources
    fun provideCloudNodeInfoSources(): Set<NodeSourceType> = deviceCenterSources

    /**
     * Claims the cloud download strategy.
     */
    @Provides
    @ElementsIntoSet
    @CloudNodeDownloadSources
    fun provideCloudNodeDownloadSources(): Set<NodeSourceType> = deviceCenterSources

    /**
     * Claims the cloud share strategy.
     */
    @Provides
    @ElementsIntoSet
    @CloudNodeShareSources
    fun provideCloudNodeShareSources(): Set<NodeSourceType> = deviceCenterSources

    /**
     * Claims the cloud Save to MEGA strategy.
     */
    @Provides
    @ElementsIntoSet
    @CloudNodeSaveToMegaSources
    fun provideCloudNodeSaveToMegaSources(): Set<NodeSourceType> = deviceCenterSources

    private fun cloudPolicy(type: NodeSourceType) = NodeSourcePolicy(
        type = type,
        tracksOfflineAvailability = true,
        nodesAreOfflineCopies = false,
        downloadsAsPublicNodes = false,
        sortOrderPreference = SortOrderPreference.Cloud,
        searchTarget = SearchTarget.ROOT_NODES,
        searchRoot = SearchRoot.None,
        isShared = false,
        excludesHiddenNodes = true,
        showsContactVerification = false,
        searchesPublicNodes = false,
        accessCanChange = false,
        listCategory = null,
    )

    private fun uiPolicy(type: NodeSourceType) = NodeSourceUiPolicy(
        type = type,
        sortOptions = emptyList(),
        folderSortOptions = emptyList(),
        legacyViewType = null,
        searchPlaceholder = null,
        allowsUpload = false,
        offersMediaDiscovery = false,
        showsContactVerificationBanner = false,
        offersImportFromAnotherCloud = false,
    )
}
