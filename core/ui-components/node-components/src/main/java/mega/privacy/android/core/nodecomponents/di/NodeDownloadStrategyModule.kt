package mega.privacy.android.core.nodecomponents.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.ElementsIntoSet
import mega.privacy.android.core.nodecomponents.action.download.CloudNodeDownloadStrategy
import mega.privacy.android.core.nodecomponents.action.download.NodeDownloadStrategy
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeDownloadSources
import mega.privacy.android.domain.entity.node.NodeSourceType

/**
 * Provides the built-in [NodeDownloadStrategy] implementations and the built-in sources that
 * download as cloud nodes.
 */
@Module
@InstallIn(SingletonComponent::class)
object NodeDownloadStrategyModule {

    /**
     * Provides the built-in download strategies.
     */
    @Provides
    @ElementsIntoSet
    fun provideNodeDownloadStrategies(
        cloudNodeDownloadStrategy: CloudNodeDownloadStrategy,
    ): Set<NodeDownloadStrategy> = setOf(cloudNodeDownloadStrategy)

    /**
     * Provides the built-in sources that [CloudNodeDownloadStrategy] claims: every built-in
     * source, because they all start the same transfer.
     *
     * A feature source that wants the cloud download adds one `@IntoSet @CloudNodeDownloadSources`
     * entry from its own module, so that this list does not change.
     */
    @Provides
    @ElementsIntoSet
    @CloudNodeDownloadSources
    fun provideCloudNodeDownloadSources(): Set<NodeSourceType> = setOf(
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
        NodeSourceType.OFFLINE,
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
    )
}
