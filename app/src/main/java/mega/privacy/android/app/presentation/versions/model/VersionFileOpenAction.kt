package mega.privacy.android.app.presentation.versions.model

import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeId

/**
 * The viewer to open for a version, with the data that the viewer needs
 */
sealed interface VersionFileOpenAction {

    /**
     * The id of the version
     */
    val nodeId: NodeId

    /**
     * Opens the version in the image preview, without the other images of the folder
     */
    data class Image(override val nodeId: NodeId) : VersionFileOpenAction

    /**
     * Opens the version in the media player
     *
     * @property name The name of the version
     * @property parentId The id of the parent of the version
     * @property content The local file of the version when it is on the device, else the
     * streaming URI
     */
    data class Media(
        override val nodeId: NodeId,
        val name: String,
        val parentId: NodeId,
        val content: NodeContentUri,
    ) : VersionFileOpenAction

    /**
     * Opens the link of the URL file in a web browser
     */
    data class Url(override val nodeId: NodeId) : VersionFileOpenAction

    /**
     * Opens the version in the PDF viewer
     *
     * @property name The name of the version
     * @property mimeType The MIME type of the version
     * @property content The local file of the version when it is on the device, else the
     * streaming URI
     */
    data class Pdf(
        override val nodeId: NodeId,
        val name: String,
        val mimeType: String,
        val content: NodeContentUri,
    ) : VersionFileOpenAction

    /**
     * Opens the version in the text editor
     */
    data class Text(override val nodeId: NodeId) : VersionFileOpenAction
}
