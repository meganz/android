package mega.privacy.android.domain.node

import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeSourcePolicy
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.SearchRoot
import mega.privacy.android.domain.entity.node.SortOrderPreference
import mega.privacy.android.domain.entity.search.SearchCategory
import mega.privacy.android.domain.entity.search.SearchTarget

/**
 * The [NodeSourcePolicy] of each built-in [NodeSourceType].
 *
 * Production code must get policies from [NodeSourcePolicyRegistry], because the registry also
 * contains the policies that other modules contribute. This value is public so that tests in other
 * modules can create a [NodeSourcePolicyRegistryImpl] from the real built-in policies.
 */
object BuiltInNodeSourcePolicies {

    /**
     * The built-in policies, one for each [NodeSourceType] companion constant.
     */
    val policies: Set<NodeSourcePolicy> = setOf(
        policy(NodeSourceType.HOME),
        policy(NodeSourceType.CLOUD_DRIVE, searchRoot = SearchRoot.CloudRoot),
        policy(
            type = NodeSourceType.LINKS,
            sortOrderPreference = SortOrderPreference.Links,
            searchTarget = SearchTarget.LINKS_SHARE,
            isShared = true,
            excludesHiddenNodes = false,
        ),
        policy(
            type = NodeSourceType.RUBBISH_BIN,
            searchRoot = SearchRoot.RubbishRoot,
            excludesHiddenNodes = false,
        ),
        policy(NodeSourceType.BACKUPS, searchRoot = SearchRoot.BackupsRoot),
        policy(
            type = NodeSourceType.OUTGOING_SHARES,
            sortOrderPreference = SortOrderPreference.OutgoingShares,
            searchTarget = SearchTarget.OUTGOING_SHARE,
            isShared = true,
            excludesHiddenNodes = false,
            showsContactVerification = true,
        ),
        policy(
            type = NodeSourceType.INCOMING_SHARES,
            sortOrderPreference = SortOrderPreference.Others,
            searchTarget = SearchTarget.INCOMING_SHARE,
            isShared = true,
            excludesHiddenNodes = false,
            showsContactVerification = true,
            accessCanChange = true,
        ),
        policy(NodeSourceType.FAVOURITES, listCategory = SearchCategory.FAVOURITES),
        policy(NodeSourceType.DOCUMENTS),
        policy(NodeSourceType.AUDIO, listCategory = SearchCategory.AUDIO),
        policy(NodeSourceType.OTHER),
        policy(
            type = NodeSourceType.OFFLINE,
            nodesAreOfflineCopies = true,
            sortOrderPreference = SortOrderPreference.Offline,
        ),
        policy(NodeSourceType.VIDEOS),
        policy(NodeSourceType.SEARCH),
        policy(NodeSourceType.VIDEO_PLAYLISTS),
        policy(NodeSourceType.RECENTS_BUCKET),
        policy(
            type = NodeSourceType.TIMELINE,
            sortOrderPreference = SortOrderPreference.Fixed(SortOrder.ORDER_MODIFICATION_DESC),
        ),
        policy(NodeSourceType.VIDEO_RECENTLY_WATCHED),
        policy(
            type = NodeSourceType.FOLDER_LINK,
            tracksOfflineAvailability = false,
            downloadsAsPublicNodes = true,
            excludesHiddenNodes = false,
            searchesPublicNodes = true,
        ),
        policy(
            type = NodeSourceType.FILE_LINK,
            tracksOfflineAvailability = false,
            downloadsAsPublicNodes = true,
        ),
        policy(NodeSourceType.CHAT),
        policy(NodeSourceType.MEDIA_PLAYER_DEFAULT),
        policy(NodeSourceType.MEDIA_PLAYER_VERSIONS),
        policy(NodeSourceType.VERSIONS),
        policy(NodeSourceType.MEDIA_PLAYER_IMAGE_VIEWER),
        policy(NodeSourceType.MEDIA_PLAYER_ZIP_FILE, tracksOfflineAvailability = false),
        policy(NodeSourceType.CONTINUE_WHERE_LEFT_OFF),
    )

    private fun policy(
        type: NodeSourceType,
        tracksOfflineAvailability: Boolean = true,
        nodesAreOfflineCopies: Boolean = false,
        downloadsAsPublicNodes: Boolean = false,
        sortOrderPreference: SortOrderPreference = SortOrderPreference.Cloud,
        searchTarget: SearchTarget = SearchTarget.ROOT_NODES,
        searchRoot: SearchRoot = SearchRoot.None,
        isShared: Boolean = false,
        excludesHiddenNodes: Boolean = true,
        showsContactVerification: Boolean = false,
        searchesPublicNodes: Boolean = false,
        accessCanChange: Boolean = false,
        listCategory: SearchCategory? = null,
    ) = NodeSourcePolicy(
        type = type,
        tracksOfflineAvailability = tracksOfflineAvailability,
        nodesAreOfflineCopies = nodesAreOfflineCopies,
        downloadsAsPublicNodes = downloadsAsPublicNodes,
        sortOrderPreference = sortOrderPreference,
        searchTarget = searchTarget,
        searchRoot = searchRoot,
        isShared = isShared,
        excludesHiddenNodes = excludesHiddenNodes,
        showsContactVerification = showsContactVerification,
        searchesPublicNodes = searchesPublicNodes,
        accessCanChange = accessCanChange,
        listCategory = listCategory,
    )
}
