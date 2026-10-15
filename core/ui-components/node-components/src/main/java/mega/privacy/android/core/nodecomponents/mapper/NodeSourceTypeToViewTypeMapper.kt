package mega.privacy.android.core.nodecomponents.mapper

import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt
import javax.inject.Inject

/**
 * Mapper to Map [mega.privacy.android.domain.entity.node.NodeSourceType] to Constant
 */
class NodeSourceTypeToViewTypeMapper @Inject constructor() {

    /**
     * invoke
     * @param nodeSourceType [mega.privacy.android.domain.entity.node.NodeSourceType]
     * @return Int
     */
    operator fun invoke(nodeSourceType: NodeSourceType) = when (nodeSourceType) {
        NodeSourceType.CLOUD_DRIVE, NodeSourceType.HOME -> NodeSourceTypeInt.FILE_BROWSER_ADAPTER
        NodeSourceType.RUBBISH_BIN -> NodeSourceTypeInt.RUBBISH_BIN_ADAPTER
        NodeSourceType.LINKS -> NodeSourceTypeInt.LINKS_ADAPTER
        NodeSourceType.INCOMING_SHARES -> NodeSourceTypeInt.INCOMING_SHARES_ADAPTER
        NodeSourceType.OUTGOING_SHARES -> NodeSourceTypeInt.OUTGOING_SHARES_ADAPTER
        NodeSourceType.BACKUPS -> NodeSourceTypeInt.BACKUPS_ADAPTER
        NodeSourceType.FAVOURITES -> NodeSourceTypeInt.FAVOURITES_ADAPTER
        NodeSourceType.DOCUMENTS -> NodeSourceTypeInt.DOCUMENTS_BROWSE_ADAPTER
        NodeSourceType.AUDIO -> NodeSourceTypeInt.AUDIO_BROWSE_ADAPTER
        NodeSourceType.VIDEOS -> NodeSourceTypeInt.VIDEO_BROWSE_ADAPTER
        NodeSourceType.SEARCH -> NodeSourceTypeInt.SEARCH_BY_ADAPTER
        NodeSourceType.VIDEO_PLAYLISTS -> NodeSourceTypeInt.VIDEO_PLAYLISTS_ADAPTER
        NodeSourceType.VIDEO_RECENTLY_WATCHED -> NodeSourceTypeInt.VIDEO_RECENTLY_WATCHED_ADAPTER
        NodeSourceType.CHAT -> NodeSourceTypeInt.CHAT_ADAPTER

        NodeSourceType.OTHER,
        NodeSourceType.OFFLINE,
        NodeSourceType.TIMELINE,
        NodeSourceType.MEDIA_PLAYER_DEFAULT,
        NodeSourceType.MEDIA_PLAYER_VERSIONS,
        NodeSourceType.VERSIONS,
        NodeSourceType.MEDIA_PLAYER_IMAGE_VIEWER,
        NodeSourceType.MEDIA_PLAYER_ZIP_FILE,
        NodeSourceType.CONTINUE_WHERE_LEFT_OFF,
        NodeSourceType.ZIP_BROWSER,
            -> null

        NodeSourceType.RECENTS_BUCKET -> NodeSourceTypeInt.RECENTS_BUCKET_ADAPTER
        NodeSourceType.FOLDER_LINK -> NodeSourceTypeInt.FOLDER_LINK_ADAPTER
        NodeSourceType.FILE_LINK -> NodeSourceTypeInt.FILE_LINK_ADAPTER
    }
}
