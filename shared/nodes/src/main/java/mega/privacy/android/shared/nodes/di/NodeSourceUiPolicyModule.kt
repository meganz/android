package mega.privacy.android.shared.nodes.di

import androidx.annotation.StringRes
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.ElementsIntoSet
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.NodeSortOption.Created
import mega.privacy.android.shared.nodes.model.NodeSortOption.Favourite
import mega.privacy.android.shared.nodes.model.NodeSortOption.Label
import mega.privacy.android.shared.nodes.model.NodeSortOption.LastAccessed
import mega.privacy.android.shared.nodes.model.NodeSortOption.LinkCreated
import mega.privacy.android.shared.nodes.model.NodeSortOption.Modified
import mega.privacy.android.shared.nodes.model.NodeSortOption.Name
import mega.privacy.android.shared.nodes.model.NodeSortOption.ShareCreated
import mega.privacy.android.shared.nodes.model.NodeSortOption.Size
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt
import mega.privacy.android.shared.nodes.model.NodeSourceUiPolicy
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Binds [NodeSourceUiPolicyRegistry] and contributes the [NodeSourceUiPolicy] of each built-in
 * [NodeSourceType]. A module that declares its own [NodeSourceType] contributes its policy to the
 * same set.
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class NodeSourceUiPolicyModule {

    @Binds
    abstract fun bindNodeSourceUiPolicyRegistry(
        implementation: NodeSourceUiPolicyRegistryImpl,
    ): NodeSourceUiPolicyRegistry

    companion object {

        private val defaultSortOptions = listOf(Name, Favourite, Label, Created, Modified, Size)

        @Provides
        @ElementsIntoSet
        fun provideBuiltInNodeSourceUiPolicies(): Set<NodeSourceUiPolicy> = setOf(
            uiPolicy(
                type = NodeSourceType.HOME,
                legacyViewType = NodeSourceTypeInt.FILE_BROWSER_ADAPTER,
                searchPlaceholder = sharedR.string.search_placeholder_cloud_drive,
            ),
            uiPolicy(
                type = NodeSourceType.CLOUD_DRIVE,
                legacyViewType = NodeSourceTypeInt.FILE_BROWSER_ADAPTER,
                searchPlaceholder = sharedR.string.search_placeholder_cloud_drive,
            ),
            uiPolicy(
                type = NodeSourceType.LINKS,
                sortOptions = listOf(Name, Favourite, Label, LinkCreated, Modified, Size),
                legacyViewType = NodeSourceTypeInt.LINKS_ADAPTER,
                searchPlaceholder = sharedR.string.search_placeholder_links,
            ),
            uiPolicy(
                type = NodeSourceType.RUBBISH_BIN,
                legacyViewType = NodeSourceTypeInt.RUBBISH_BIN_ADAPTER,
                searchPlaceholder = sharedR.string.search_placeholder_rubbish_bin,
            ),
            uiPolicy(
                type = NodeSourceType.BACKUPS,
                legacyViewType = NodeSourceTypeInt.BACKUPS_ADAPTER,
                searchPlaceholder = sharedR.string.search_placeholder_backups,
            ),
            uiPolicy(
                type = NodeSourceType.OUTGOING_SHARES,
                sortOptions = listOf(Name, Favourite, Label, ShareCreated, Modified, Size),
                legacyViewType = NodeSourceTypeInt.OUTGOING_SHARES_ADAPTER,
                searchPlaceholder = sharedR.string.search_placeholder_outgoing_shares,
            ),
            uiPolicy(
                type = NodeSourceType.INCOMING_SHARES,
                sortOptions = listOf(Name, Created, Modified, Size),
                legacyViewType = NodeSourceTypeInt.INCOMING_SHARES_ADAPTER,
                searchPlaceholder = sharedR.string.search_placeholder_incoming_shares,
            ),
            uiPolicy(
                type = NodeSourceType.FAVOURITES,
                legacyViewType = NodeSourceTypeInt.FAVOURITES_ADAPTER,
                searchPlaceholder = sharedR.string.search_placeholder_favourites,
            ),
            uiPolicy(
                type = NodeSourceType.DOCUMENTS,
                legacyViewType = NodeSourceTypeInt.DOCUMENTS_BROWSE_ADAPTER,
                searchPlaceholder = sharedR.string.search_placeholder_documents,
            ),
            uiPolicy(
                type = NodeSourceType.AUDIO,
                legacyViewType = NodeSourceTypeInt.AUDIO_BROWSE_ADAPTER,
                searchPlaceholder = sharedR.string.search_placeholder_audios,
            ),
            uiPolicy(NodeSourceType.OTHER),
            uiPolicy(
                type = NodeSourceType.OFFLINE,
                sortOptions = listOf(Name, Size, Modified),
            ),
            uiPolicy(
                type = NodeSourceType.VIDEOS,
                legacyViewType = NodeSourceTypeInt.VIDEO_BROWSE_ADAPTER,
                searchPlaceholder = sharedR.string.search_placeholder_videos,
            ),
            uiPolicy(
                type = NodeSourceType.SEARCH,
                legacyViewType = NodeSourceTypeInt.SEARCH_BY_ADAPTER,
            ),
            uiPolicy(
                type = NodeSourceType.VIDEO_PLAYLISTS,
                sortOptions = listOf(Name, Created, Modified),
                legacyViewType = NodeSourceTypeInt.VIDEO_PLAYLISTS_ADAPTER,
            ),
            uiPolicy(
                type = NodeSourceType.RECENTS_BUCKET,
                legacyViewType = NodeSourceTypeInt.RECENTS_BUCKET_ADAPTER,
            ),
            uiPolicy(NodeSourceType.TIMELINE),
            uiPolicy(
                type = NodeSourceType.VIDEO_RECENTLY_WATCHED,
                legacyViewType = NodeSourceTypeInt.VIDEO_RECENTLY_WATCHED_ADAPTER,
            ),
            uiPolicy(
                type = NodeSourceType.FOLDER_LINK,
                legacyViewType = NodeSourceTypeInt.FOLDER_LINK_ADAPTER,
            ),
            uiPolicy(
                type = NodeSourceType.FILE_LINK,
                legacyViewType = NodeSourceTypeInt.FILE_LINK_ADAPTER,
            ),
            uiPolicy(
                type = NodeSourceType.CHAT,
                legacyViewType = NodeSourceTypeInt.CHAT_ADAPTER,
            ),
            uiPolicy(NodeSourceType.MEDIA_PLAYER_DEFAULT),
            uiPolicy(NodeSourceType.MEDIA_PLAYER_VERSIONS),
            uiPolicy(NodeSourceType.VERSIONS),
            uiPolicy(NodeSourceType.MEDIA_PLAYER_IMAGE_VIEWER),
            uiPolicy(NodeSourceType.MEDIA_PLAYER_ZIP_FILE),
            uiPolicy(
                type = NodeSourceType.CONTINUE_WHERE_LEFT_OFF,
                sortOptions = listOf(Name, LastAccessed),
            ),
            uiPolicy(NodeSourceType.ZIP_BROWSER),
        )

        private fun uiPolicy(
            type: NodeSourceType,
            sortOptions: List<NodeSortOption> = defaultSortOptions,
            legacyViewType: Int? = null,
            @StringRes searchPlaceholder: Int? = sharedR.string.search_bar_placeholder_text,
        ) = NodeSourceUiPolicy(
            type = type,
            sortOptions = sortOptions,
            legacyViewType = legacyViewType,
            searchPlaceholder = searchPlaceholder,
        )
    }
}
