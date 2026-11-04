package mega.privacy.android.core.nodecomponents.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.ElementsIntoSet
import dagger.multibindings.IntoSet
import mega.privacy.android.core.nodecomponents.menu.provider.AudioMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.BackupsMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.ChatMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.CloudDriveMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.EmptyNodeMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.FavouritesMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.FileLinkMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.FolderLinkMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.IncomingSharesMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.LinksMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.NodeMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.OfflineMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.OutgoingSharesMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.RecentsBucketMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.RubbishBinMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.TimelineMenuOptionProvider
import mega.privacy.android.core.nodecomponents.menu.provider.MediaPlayerDefaultMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.MediaPlayerImageViewerMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.MediaPlayerVersionsMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.MediaPlayerZipFileMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.VersionsMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.VideoPlaylistOptionProvider
import mega.privacy.android.core.nodecomponents.menu.provider.VideoRecentlyWatchedOptionProvider
import mega.privacy.android.core.nodecomponents.menu.provider.VideosMenuOptionProvider
import mega.privacy.android.core.nodecomponents.menu.registry.NodeMenuProviderRegistry
import mega.privacy.android.core.nodecomponents.menu.registry.NodeMenuProviderRegistryImpl
import mega.privacy.android.domain.entity.node.NodeSourceType

/**
 * Hilt module that binds all NodeOptionsProvider implementations and the registry.
 * This allows the NodeOptionsRegistry to automatically discover
 * all available providers through dependency injection.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class NodeOptionsModule {

    @Binds
    abstract fun bindNodeMenuProviderRegistry(
        nodeOptionsRegistryImpl: NodeMenuProviderRegistryImpl,
    ): NodeMenuProviderRegistry

    @Binds
    @IntoSet
    abstract fun bindCloudDriveOptionsProvider(
        cloudDriveOptionsProvider: CloudDriveMenuOptionsProvider,
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindFavouritesOptionsProvider(
        optionsProvider: FavouritesMenuOptionsProvider,
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindAudioOptionsProvider(
        optionsProvider: AudioMenuOptionsProvider,
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindRecentsBucketOptionsProvider(
        optionsProvider: RecentsBucketMenuOptionsProvider,
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindRubbishBinOptionsProvider(
        rubbishBinOptionsProvider: RubbishBinMenuOptionsProvider,
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindIncomingSharesOptionsProvider(
        incomingSharesOptionsProvider: IncomingSharesMenuOptionsProvider,
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindOutgoingSharesOptionsProvider(
        outgoingSharesOptionsProvider: OutgoingSharesMenuOptionsProvider,
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindLinksOptionsProvider(
        linksOptionsProvider: LinksMenuOptionsProvider,
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindBackupsOptionsProvider(
        backupsOptionsProvider: BackupsMenuOptionsProvider,
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindVideosOptionsProvider(
        videosMenuOptionProvider: VideosMenuOptionProvider,
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindTimelineOptionsProvider(
        timelineOptionsProvider: TimelineMenuOptionProvider,
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindVideoPlaylistOptionsProvider(
        videoPlaylistOptionProvider: VideoPlaylistOptionProvider
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindVideoRecentlyWatchedOptionsProvider(
        videoRecentlyWatchedOptionProvider: VideoRecentlyWatchedOptionProvider
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindFolderLinkOptionsProvider(
        provider: FolderLinkMenuOptionsProvider
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindFileLinkOptionsProvider(
        provider: FileLinkMenuOptionsProvider
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindOfflineOptionsProvider(
        provider: OfflineMenuOptionsProvider,
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindChatOptionsProvider(
        provider: ChatMenuOptionsProvider,
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindVideoPlayerDefaultOptionsProvider(
        provider: MediaPlayerDefaultMenuOptionsProvider,
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindVideoPlayerVersionsOptionsProvider(
        provider: MediaPlayerVersionsMenuOptionsProvider,
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindVersionsOptionsProvider(
        provider: VersionsMenuOptionsProvider,
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindVideoPlayerImageViewerOptionsProvider(
        provider: MediaPlayerImageViewerMenuOptionsProvider,
    ): NodeMenuOptionsProvider

    @Binds
    @IntoSet
    abstract fun bindVideoPlayerZipFileOptionsProvider(
        provider: MediaPlayerZipFileMenuOptionsProvider,
    ): NodeMenuOptionsProvider

    companion object {

        /**
         * Contributes an [EmptyNodeMenuOptionsProvider] for each built-in source that shows no
         * node menu options.
         */
        @Provides
        @ElementsIntoSet
        fun provideEmptyNodeMenuOptionsProviders(): Set<NodeMenuOptionsProvider> = setOf(
            NodeSourceType.HOME,
            NodeSourceType.DOCUMENTS,
            NodeSourceType.OTHER,
            NodeSourceType.SEARCH,
            NodeSourceType.CONTINUE_WHERE_LEFT_OFF,
        ).map { EmptyNodeMenuOptionsProvider(it) }.toSet()
    }
}
