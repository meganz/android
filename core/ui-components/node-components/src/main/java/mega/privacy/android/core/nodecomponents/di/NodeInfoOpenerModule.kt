package mega.privacy.android.core.nodecomponents.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.ElementsIntoSet
import mega.privacy.android.core.nodecomponents.action.info.FileNodeInfoOpener
import mega.privacy.android.core.nodecomponents.action.info.NodeInfoOpener
import mega.privacy.android.core.nodecomponents.action.info.OfflineNodeInfoOpener
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeInfoSources
import mega.privacy.android.domain.entity.node.NodeSourceType

/**
 * Provides the built-in [NodeInfoOpener] strategies and the built-in sources that open file info.
 */
@Module
@InstallIn(SingletonComponent::class)
object NodeInfoOpenerModule {

    /**
     * Provides the built-in info openers.
     */
    @Provides
    @ElementsIntoSet
    fun provideNodeInfoOpeners(
        fileNodeInfoOpener: FileNodeInfoOpener,
        offlineNodeInfoOpener: OfflineNodeInfoOpener,
    ): Set<NodeInfoOpener> = setOf(fileNodeInfoOpener, offlineNodeInfoOpener)

    /**
     * Provides the built-in sources that [FileNodeInfoOpener] claims: every built-in source
     * except [NodeSourceType.OFFLINE].
     *
     * A feature source that wants file info adds one `@IntoSet @CloudNodeInfoSources` entry
     * from its own module, so that this list does not change.
     */
    @Provides
    @ElementsIntoSet
    @CloudNodeInfoSources
    fun provideCloudNodeInfoSources(): Set<NodeSourceType> = setOf(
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
        NodeSourceType.FOLDER_LINK,
        NodeSourceType.FILE_LINK,
        NodeSourceType.CHAT,
        NodeSourceType.MEDIA_PLAYER_DEFAULT,
        NodeSourceType.MEDIA_PLAYER_VERSIONS,
        NodeSourceType.VERSIONS,
        NodeSourceType.MEDIA_PLAYER_IMAGE_VIEWER,
        NodeSourceType.MEDIA_PLAYER_ZIP_FILE,
        NodeSourceType.CONTINUE_WHERE_LEFT_OFF,
        NodeSourceType.ZIP_BROWSER,
    )
}
