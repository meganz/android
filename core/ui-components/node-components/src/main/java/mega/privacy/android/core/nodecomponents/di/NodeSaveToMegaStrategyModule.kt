package mega.privacy.android.core.nodecomponents.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.ElementsIntoSet
import mega.privacy.android.core.nodecomponents.action.savetomega.CloudNodeSaveToMegaStrategy
import mega.privacy.android.core.nodecomponents.action.savetomega.NodeSaveToMegaStrategy
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeSaveToMegaSources
import mega.privacy.android.domain.entity.node.NodeSourceType

/**
 * Provides the built-in [NodeSaveToMegaStrategy] implementations and the built-in sources that
 * save to MEGA as cloud nodes.
 */
@Module
@InstallIn(SingletonComponent::class)
object NodeSaveToMegaStrategyModule {

    /**
     * Provides the built-in Save to MEGA strategies.
     */
    @Provides
    @ElementsIntoSet
    fun provideNodeSaveToMegaStrategies(
        cloudNodeSaveToMegaStrategy: CloudNodeSaveToMegaStrategy,
    ): Set<NodeSaveToMegaStrategy> = setOf(cloudNodeSaveToMegaStrategy)

    /**
     * Provides the built-in sources that [CloudNodeSaveToMegaStrategy] claims: every built-in
     * source, because they all import the node.
     *
     * A feature source that wants the cloud import adds one `@IntoSet @CloudNodeSaveToMegaSources`
     * entry from its own module, so that this list does not change.
     */
    @Provides
    @ElementsIntoSet
    @CloudNodeSaveToMegaSources
    fun provideCloudNodeSaveToMegaSources(): Set<NodeSourceType> = setOf(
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
