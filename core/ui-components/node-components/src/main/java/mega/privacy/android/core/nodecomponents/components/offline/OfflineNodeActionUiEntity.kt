package mega.privacy.android.core.nodecomponents.components.offline

import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.node.NodeId
import java.io.File

/**
 * Sealed class for offline file content
 */
sealed interface OfflineNodeActionUiEntity {

    /**
     * Image content
     * @property nodeId [NodeId]
     * @property path [String]
     * @property parentId id of the Offline folder that lists the image, or -1 for the root of
     * the Offline section
     */
    data class Image(
        val nodeId: NodeId,
        val path: String,
        val parentId: Int,
    ) : OfflineNodeActionUiEntity

    /**
     * Audio or video content
     * @property nodeId [NodeId]
     * @property fileTypeInfo [FileTypeInfo]
     * @property file [File]
     * @property parentId [Int]
     */
    data class AudioOrVideo(
        val nodeId: NodeId,
        val fileTypeInfo: FileTypeInfo,
        val file: File,
        val parentId: Int
    ) : OfflineNodeActionUiEntity

    /**
     * Text content
     * @property file [File]
     */
    data class Text(
        val nodeId: NodeId,
        val file: File,
    ) : OfflineNodeActionUiEntity

    /**
     * Zip content
     * @property nodeId [NodeId]
     * @property file [File]
     */
    data class Zip(
        val nodeId: NodeId,
        val file: File,
    ) : OfflineNodeActionUiEntity

    /**
     * Uri content
     * @property path [String]
     */
    data class Uri(
        val path: String?,
    ) : OfflineNodeActionUiEntity

    /**
     * Pdf content
     * @property nodeId [NodeId]
     * @property file [File]
     * @property mimeType [String]
     */
    data class Pdf(
        val nodeId: NodeId,
        val file: File,
        val mimeType: String,
    ) : OfflineNodeActionUiEntity

    /**
     * Other content
     * @property file [File]
     * @property mimeType [String]
     * @property isOpenWith true for the "Open with" action, which must not offer MEGA itself
     */
    data class Other(
        val file: File,
        val mimeType: String,
        val isOpenWith: Boolean = false,
    ) : OfflineNodeActionUiEntity
}