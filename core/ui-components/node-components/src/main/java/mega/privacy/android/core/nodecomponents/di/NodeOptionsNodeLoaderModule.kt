package mega.privacy.android.core.nodecomponents.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.ElementsIntoSet
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeOptionsNodeLoaderSources
import mega.privacy.android.core.nodecomponents.sheet.options.loader.ChatNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.CloudNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.FileLinkNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.FolderLinkNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.NodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.OfflineNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.ZipFileNodeOptionsNodeLoader
import mega.privacy.android.domain.entity.node.NodeSourceType

/**
 * Provides the built-in [NodeOptionsNodeLoader] implementations and the built-in sources that
 * [CloudNodeOptionsNodeLoader] claims.
 *
 * Each built-in [NodeSourceType] must be claimed by exactly one loader, because the node options
 * sheet resolves its loader with a lookup that has no default.
 */
@Module
@InstallIn(SingletonComponent::class)
object NodeOptionsNodeLoaderModule {

    /**
     * Provides the built-in node options node loaders.
     */
    @Provides
    @ElementsIntoSet
    fun provideNodeOptionsNodeLoaders(
        cloud: CloudNodeOptionsNodeLoader,
        fileLink: FileLinkNodeOptionsNodeLoader,
        folderLink: FolderLinkNodeOptionsNodeLoader,
        chat: ChatNodeOptionsNodeLoader,
        offline: OfflineNodeOptionsNodeLoader,
        zipFile: ZipFileNodeOptionsNodeLoader,
    ): Set<NodeOptionsNodeLoader> = setOf(cloud, fileLink, folderLink, chat, offline, zipFile)

    /**
     * Provides the built-in sources that load the node options node from the cloud.
     *
     * A feature source that wants cloud loading does not change this set. Its own module adds
     * one `@IntoSet @CloudNodeOptionsNodeLoaderSources` entry instead.
     */
    @Provides
    @ElementsIntoSet
    @CloudNodeOptionsNodeLoaderSources
    fun provideCloudNodeOptionsNodeLoaderSources(): Set<NodeSourceType> = setOf(
        NodeSourceType.HOME,
        NodeSourceType.CLOUD_DRIVE,
        NodeSourceType.LINKS,
        NodeSourceType.RUBBISH_BIN,
        NodeSourceType.BACKUPS,
        NodeSourceType.OUTGOING_SHARES,
        NodeSourceType.INCOMING_SHARES,
        NodeSourceType.FAVOURITES,
        NodeSourceType.DOCUMENTS,
        NodeSourceType.AUDIO,
        NodeSourceType.OTHER,
        NodeSourceType.VIDEOS,
        NodeSourceType.SEARCH,
        NodeSourceType.VIDEO_PLAYLISTS,
        NodeSourceType.RECENTS_BUCKET,
        NodeSourceType.TIMELINE,
        NodeSourceType.VIDEO_RECENTLY_WATCHED,
        NodeSourceType.MEDIA_PLAYER_DEFAULT,
        NodeSourceType.MEDIA_PLAYER_VERSIONS,
        NodeSourceType.VERSIONS,
        NodeSourceType.MEDIA_PLAYER_IMAGE_VIEWER,
        NodeSourceType.CONTINUE_WHERE_LEFT_OFF,
        NodeSourceType.ZIP_BROWSER,
    )
}
