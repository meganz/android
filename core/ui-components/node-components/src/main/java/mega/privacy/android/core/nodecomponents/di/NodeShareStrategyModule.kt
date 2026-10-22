package mega.privacy.android.core.nodecomponents.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.ElementsIntoSet
import mega.privacy.android.core.nodecomponents.action.share.CloudNodeShareStrategy
import mega.privacy.android.core.nodecomponents.action.share.NodeShareStrategy
import mega.privacy.android.core.nodecomponents.action.share.OfflineNodeShareStrategy
import mega.privacy.android.core.nodecomponents.action.share.ZipFileNodeShareStrategy
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeShareSources
import mega.privacy.android.domain.entity.node.NodeSourceType

/**
 * Provides the built-in [NodeShareStrategy] implementations and the built-in sources that share
 * as cloud nodes.
 */
@Module
@InstallIn(SingletonComponent::class)
object NodeShareStrategyModule {

    /**
     * Provides the built-in share strategies.
     */
    @Provides
    @ElementsIntoSet
    fun provideNodeShareStrategies(
        cloudNodeShareStrategy: CloudNodeShareStrategy,
        offlineNodeShareStrategy: OfflineNodeShareStrategy,
        zipFileNodeShareStrategy: ZipFileNodeShareStrategy,
    ): Set<NodeShareStrategy> =
        setOf(cloudNodeShareStrategy, offlineNodeShareStrategy, zipFileNodeShareStrategy)

    /**
     * Provides the built-in sources that [CloudNodeShareStrategy] claims: every built-in source
     * except [NodeSourceType.OFFLINE] and [NodeSourceType.MEDIA_PLAYER_ZIP_FILE].
     *
     * A feature source that wants the cloud share adds one `@IntoSet @CloudNodeShareSources`
     * entry from its own module, so that this list does not change.
     */
    @Provides
    @ElementsIntoSet
    @CloudNodeShareSources
    fun provideCloudNodeShareSources(): Set<NodeSourceType> = setOf(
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
        NodeSourceType.CONTINUE_WHERE_LEFT_OFF,
        NodeSourceType.ZIP_BROWSER,
    )
}
