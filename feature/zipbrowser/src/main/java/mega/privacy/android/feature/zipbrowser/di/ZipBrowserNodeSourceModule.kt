package mega.privacy.android.feature.zipbrowser.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.core.nodecomponents.action.download.NodeDownloadStrategy
import mega.privacy.android.core.nodecomponents.action.savetomega.NodeSaveToMegaStrategy
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeInfoSources
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeShareSources
import mega.privacy.android.core.nodecomponents.sheet.options.loader.NodeOptionsNodeLoader
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.zipbrowser.ZIP_BROWSER
import mega.privacy.android.feature.zipbrowser.action.ZipEntryDownloadStrategy
import mega.privacy.android.feature.zipbrowser.action.ZipEntrySaveToMegaStrategy
import mega.privacy.android.feature.zipbrowser.options.ZipEntryNodeOptionsNodeLoader
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.NodeSourceUiPolicy
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Contributes the [NodeSourceUiPolicy] of [NodeSourceType.ZIP_BROWSER] and claims a strategy for
 * it in each strategy family. The node options node loader, the download and the Save to MEGA are
 * the zip browser's own, because an entry of a zip file has no cloud node. [ZipBrowserModule]
 * contributes its menu options.
 */
@Module
@InstallIn(SingletonComponent::class)
object ZipBrowserNodeSourceModule {

    /**
     * Provides the UI policy of the zip browser source.
     */
    @Provides
    @IntoSet
    fun provideZipBrowserNodeSourceUiPolicy(): NodeSourceUiPolicy {
        val sortOptions = listOf(
            NodeSortOption.Name,
            NodeSortOption.Favourite,
            NodeSortOption.Label,
            NodeSortOption.Created,
            NodeSortOption.Modified,
            NodeSortOption.Size,
        )
        return NodeSourceUiPolicy(
            type = NodeSourceType.ZIP_BROWSER,
            sortOptions = sortOptions,
            folderSortOptions = sortOptions,
            legacyViewType = null,
            searchPlaceholder = sharedR.string.search_bar_placeholder_text,
            allowsUpload = true,
            offersMediaDiscovery = false,
            showsContactVerificationBanner = false,
            offersImportFromAnotherCloud = false,
        )
    }

    /**
     * Claims the cloud file info opener for the zip browser source.
     */
    @Provides
    @IntoSet
    @CloudNodeInfoSources
    fun provideZipBrowserCloudNodeInfoSource(): NodeSourceType = NodeSourceType.ZIP_BROWSER

    /**
     * Claims the cloud share strategy for the zip browser source.
     */
    @Provides
    @IntoSet
    @CloudNodeShareSources
    fun provideZipBrowserCloudNodeShareSource(): NodeSourceType = NodeSourceType.ZIP_BROWSER

    /**
     * Provides the download strategy of the zip browser source.
     */
    @Provides
    @IntoSet
    fun provideZipEntryDownloadStrategy(
        strategy: ZipEntryDownloadStrategy,
    ): NodeDownloadStrategy = strategy

    /**
     * Provides the Save to MEGA strategy of the zip browser source.
     */
    @Provides
    @IntoSet
    fun provideZipEntrySaveToMegaStrategy(
        strategy: ZipEntrySaveToMegaStrategy,
    ): NodeSaveToMegaStrategy = strategy

    /**
     * Provides the node options node loader of the zip browser source.
     */
    @Provides
    @IntoSet
    fun provideZipEntryNodeOptionsNodeLoader(
        loader: ZipEntryNodeOptionsNodeLoader,
    ): NodeOptionsNodeLoader = loader
}
