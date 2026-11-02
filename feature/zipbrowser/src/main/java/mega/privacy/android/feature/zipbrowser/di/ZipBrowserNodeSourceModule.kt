package mega.privacy.android.feature.zipbrowser.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeDownloadSources
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeInfoSources
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeOptionsNodeLoaderSources
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeSaveToMegaSources
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeShareSources
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.zipbrowser.ZIP_BROWSER
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.NodeSourceUiPolicy
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Contributes the [NodeSourceUiPolicy] of [NodeSourceType.ZIP_BROWSER] and claims the cloud
 * strategy for it in each strategy family. [ZipBrowserModule] contributes its menu options.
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
     * Claims the cloud download strategy for the zip browser source.
     */
    @Provides
    @IntoSet
    @CloudNodeDownloadSources
    fun provideZipBrowserCloudNodeDownloadSource(): NodeSourceType = NodeSourceType.ZIP_BROWSER

    /**
     * Claims the cloud Save to MEGA strategy for the zip browser source.
     */
    @Provides
    @IntoSet
    @CloudNodeSaveToMegaSources
    fun provideZipBrowserCloudNodeSaveToMegaSource(): NodeSourceType = NodeSourceType.ZIP_BROWSER

    /**
     * Claims the cloud node options node loader for the zip browser source.
     */
    @Provides
    @IntoSet
    @CloudNodeOptionsNodeLoaderSources
    fun provideZipBrowserCloudNodeOptionsNodeLoaderSource(): NodeSourceType =
        NodeSourceType.ZIP_BROWSER
}
