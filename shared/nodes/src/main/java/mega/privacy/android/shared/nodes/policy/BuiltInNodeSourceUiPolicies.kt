package mega.privacy.android.shared.nodes.policy

import androidx.annotation.StringRes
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
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The [NodeSourceUiPolicy] of each built-in [NodeSourceType].
 *
 * Production code must get policies from [NodeSourceUiPolicyRegistry], because the registry also
 * contains the policies that other modules contribute. This value is public so that tests in other
 * modules can create a [NodeSourceUiPolicyRegistryImpl] from the real built-in policies.
 */
object BuiltInNodeSourceUiPolicies {

    private val defaultSortOptions = listOf(Name, Favourite, Label, Created, Modified, Size)

    /**
     * The built-in policies, one for each [NodeSourceType] companion constant.
     */
    val policies: Set<NodeSourceUiPolicy> = setOf(
        uiPolicy(
            type = NodeSourceType.HOME,
            legacyViewType = NodeSourceTypeInt.FILE_BROWSER_ADAPTER,
            searchPlaceholder = sharedR.string.search_placeholder_cloud_drive,
        ),
        uiPolicy(
            type = NodeSourceType.CLOUD_DRIVE,
            legacyViewType = NodeSourceTypeInt.FILE_BROWSER_ADAPTER,
            searchPlaceholder = sharedR.string.search_placeholder_cloud_drive,
            offersMediaDiscovery = true,
            offersImportFromAnotherCloud = true,
        ),
        uiPolicy(
            type = NodeSourceType.LINKS,
            sortOptions = listOf(Name, Favourite, Label, LinkCreated, Modified, Size),
            folderSortOptions = defaultSortOptions,
            legacyViewType = NodeSourceTypeInt.LINKS_ADAPTER,
            searchPlaceholder = sharedR.string.search_placeholder_links,
        ),
        uiPolicy(
            type = NodeSourceType.RUBBISH_BIN,
            legacyViewType = NodeSourceTypeInt.RUBBISH_BIN_ADAPTER,
            searchPlaceholder = sharedR.string.search_placeholder_rubbish_bin,
            allowsUpload = false,
            optionsSheetExpandsPartially = false,
        ),
        uiPolicy(
            type = NodeSourceType.BACKUPS,
            legacyViewType = NodeSourceTypeInt.BACKUPS_ADAPTER,
            searchPlaceholder = sharedR.string.search_placeholder_backups,
        ),
        uiPolicy(
            type = NodeSourceType.OUTGOING_SHARES,
            sortOptions = listOf(Name, Favourite, Label, ShareCreated, Modified, Size),
            folderSortOptions = defaultSortOptions,
            legacyViewType = NodeSourceTypeInt.OUTGOING_SHARES_ADAPTER,
            searchPlaceholder = sharedR.string.search_placeholder_outgoing_shares,
        ),
        uiPolicy(
            type = NodeSourceType.INCOMING_SHARES,
            sortOptions = listOf(Name, Created, Modified, Size),
            folderSortOptions = defaultSortOptions,
            legacyViewType = NodeSourceTypeInt.INCOMING_SHARES_ADAPTER,
            searchPlaceholder = sharedR.string.search_placeholder_incoming_shares,
            showsContactVerificationBanner = true,
        ),
        uiPolicy(
            type = NodeSourceType.FAVOURITES,
            legacyViewType = NodeSourceTypeInt.FAVOURITES_ADAPTER,
            searchPlaceholder = sharedR.string.search_placeholder_favourites,
            allowsUpload = false,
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
            allowsUpload = false,
        ),
        uiPolicy(NodeSourceType.OTHER),
        uiPolicy(
            type = NodeSourceType.OFFLINE,
            sortOptions = listOf(Name, Size, Modified),
            optionsSheetExpandsPartially = false,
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
            optionsSheetExpandsPartially = false,
        ),
        uiPolicy(
            type = NodeSourceType.FILE_LINK,
            legacyViewType = NodeSourceTypeInt.FILE_LINK_ADAPTER,
            optionsSheetExpandsPartially = false,
        ),
        uiPolicy(
            type = NodeSourceType.CHAT,
            legacyViewType = NodeSourceTypeInt.CHAT_ADAPTER,
            optionsSheetExpandsPartially = false,
        ),
        uiPolicy(NodeSourceType.MEDIA_PLAYER_DEFAULT),
        uiPolicy(NodeSourceType.MEDIA_PLAYER_VERSIONS, optionsSheetExpandsPartially = false),
        uiPolicy(NodeSourceType.VERSIONS),
        uiPolicy(NodeSourceType.MEDIA_PLAYER_IMAGE_VIEWER, optionsSheetExpandsPartially = false),
        uiPolicy(NodeSourceType.MEDIA_PLAYER_ZIP_FILE, optionsSheetExpandsPartially = false),
        uiPolicy(
            type = NodeSourceType.CONTINUE_WHERE_LEFT_OFF,
            sortOptions = listOf(Name, LastAccessed),
        ),
    )

    private fun uiPolicy(
        type: NodeSourceType,
        sortOptions: List<NodeSortOption> = defaultSortOptions,
        folderSortOptions: List<NodeSortOption> = sortOptions,
        legacyViewType: Int? = null,
        @StringRes searchPlaceholder: Int? = sharedR.string.search_bar_placeholder_text,
        allowsUpload: Boolean = true,
        offersMediaDiscovery: Boolean = false,
        showsContactVerificationBanner: Boolean = false,
        offersImportFromAnotherCloud: Boolean = false,
        optionsSheetExpandsPartially: Boolean = true,
    ) = NodeSourceUiPolicy(
        type = type,
        sortOptions = sortOptions,
        folderSortOptions = folderSortOptions,
        legacyViewType = legacyViewType,
        searchPlaceholder = searchPlaceholder,
        allowsUpload = allowsUpload,
        offersMediaDiscovery = offersMediaDiscovery,
        showsContactVerificationBanner = showsContactVerificationBanner,
        offersImportFromAnotherCloud = offersImportFromAnotherCloud,
        optionsSheetExpandsPartially = optionsSheetExpandsPartially,
    )
}
