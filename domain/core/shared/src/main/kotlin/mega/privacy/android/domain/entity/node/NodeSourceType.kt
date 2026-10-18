package mega.privacy.android.domain.entity.node

import kotlinx.serialization.Serializable

/**
 * Identifies where a node is shown, so that each screen gets the node actions and sort order
 * that apply to it.
 *
 * This is a class and not an enum so that a module that owns a node source can declare it
 * without a change to this module, as a companion extension:
 * `val NodeSourceType.Companion.X get() = NodeSourceType("X")`.
 *
 * [value] is the serialized form, for example in navigation keys and saved state. It must be
 * stable across releases and unique across all modules, because two sources with the same value
 * are equal.
 *
 * @property value Stable and unique identifier of the node source
 */
@Serializable(with = NodeSourceTypeSerializer::class)
class NodeSourceType(val value: String) {

    override fun equals(other: Any?) = other is NodeSourceType && other.value == value

    override fun hashCode() = value.hashCode()

    /**
     * Returns [value] so that logs and navigation key descriptions show only the source name.
     */
    override fun toString() = value

    companion object {
        /**
         * When node source is the home page
         */
        val HOME = NodeSourceType("HOME")

        /**
         * When node source is the cloud drive
         */
        val CLOUD_DRIVE = NodeSourceType("CLOUD_DRIVE")

        /**
         * When node source is the shared links
         */
        val LINKS = NodeSourceType("LINKS")

        /**
         * When node source is inside rubbish bin
         */
        val RUBBISH_BIN = NodeSourceType("RUBBISH_BIN")

        /**
         * When node source is inside back ups
         */
        val BACKUPS = NodeSourceType("BACKUPS")

        /**
         * When node source is inside outgoing shares
         */
        val OUTGOING_SHARES = NodeSourceType("OUTGOING_SHARES")

        /**
         * When node source is inside incoming shares
         */
        val INCOMING_SHARES = NodeSourceType("INCOMING_SHARES")

        /**
         * When node source is inside Favourites section
         */
        val FAVOURITES = NodeSourceType("FAVOURITES")

        /**
         * When node source is inside Docs section
         */
        val DOCUMENTS = NodeSourceType("DOCUMENTS")

        /**
         * When node source is inside Audio section
         */
        val AUDIO = NodeSourceType("AUDIO")

        /**
         * When node source is other tabs
         */
        val OTHER = NodeSourceType("OTHER")

        /**
         * When node source is offline
         */
        val OFFLINE = NodeSourceType("OFFLINE")

        /**
         * When node source is Videos tab
         */
        val VIDEOS = NodeSourceType("VIDEOS")

        /**
         * When node source is Search results
         */
        val SEARCH = NodeSourceType("SEARCH")

        /**
         * When node source is Video Playlists
         */
        val VIDEO_PLAYLISTS = NodeSourceType("VIDEO_PLAYLISTS")

        /**
         * When node source is Recents Bucket
         */
        val RECENTS_BUCKET = NodeSourceType("RECENTS_BUCKET")

        /**
         * When node source is Timeline
         */
        val TIMELINE = NodeSourceType("TIMELINE")

        /**
         * When node source is Recently Watched
         */
        val VIDEO_RECENTLY_WATCHED = NodeSourceType("VIDEO_RECENTLY_WATCHED")

        /**
         * When node source is Folder Link
         */
        val FOLDER_LINK = NodeSourceType("FOLDER_LINK")

        /**
         * When node source is File Link
         */
        val FILE_LINK = NodeSourceType("FILE_LINK")

        /**
         * When node source is Chat
         */
        val CHAT = NodeSourceType("CHAT")

        /**
         * When node source is Media Player default
         */
        val MEDIA_PLAYER_DEFAULT = NodeSourceType("MEDIA_PLAYER_DEFAULT")

        /**
         * When node source is Media Player opened from Versions
         */
        val MEDIA_PLAYER_VERSIONS = NodeSourceType("MEDIA_PLAYER_VERSIONS")

        /**
         * When node source is the version list of a file. A version is not a file of its own, so it
         * only offers the actions that make sense on a past revision.
         */
        val VERSIONS = NodeSourceType("VERSIONS")

        /**
         * When node source is Media Player opened from Image Viewer
         */
        val MEDIA_PLAYER_IMAGE_VIEWER = NodeSourceType("MEDIA_PLAYER_IMAGE_VIEWER")

        /**
         * When node source is Media Player opened from Zip File
         */
        val MEDIA_PLAYER_ZIP_FILE = NodeSourceType("MEDIA_PLAYER_ZIP_FILE")

        /**
         * When node source is Continue Where Left Off
         */
        val CONTINUE_WHERE_LEFT_OFF = NodeSourceType("CONTINUE_WHERE_LEFT_OFF")

        /**
         * When node source is an entry inside an archive being browsed
         */
        val ZIP_BROWSER = NodeSourceType("ZIP_BROWSER")
    }
}

/**
 * Checks if the [NodeSourceType] represents a shared item.
 *
 * Shared items include incoming shares, outgoing shares, and links.
 *
 * @return true if the node source is INCOMING_SHARES, OUTGOING_SHARES, or LINKS; false otherwise.
 */
fun NodeSourceType.isSharedSource(): Boolean = when (this) {
    NodeSourceType.INCOMING_SHARES, NodeSourceType.OUTGOING_SHARES, NodeSourceType.LINKS -> true
    else -> false
}
