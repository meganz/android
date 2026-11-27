package mega.privacy.android.navigation.destination

import android.os.Parcelable
import androidx.navigation3.runtime.NavKey
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable
import mega.privacy.android.domain.entity.videosection.PlaylistType
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import mega.privacy.android.navigation.contract.navkey.NoNodeNavKey
import mega.privacy.android.navigation.contract.navkey.NoSessionNavKey

/**
 * [NoNodeNavKey] so Media stays reachable without a root node, which the SDK cannot fetch while
 * offline. The marker is a static type check, so it applies in both states of the feature flag.
 */
@Serializable
data object MediaMainNavKey : MainNavItemNavKey, NoNodeNavKey

@Serializable
data class AlbumContentNavKey(
    val id: Long?,
    val type: String?,
    val isNewlyCreated: Boolean = false,
) : NavKey

/**
 * @property isNewlyCreated true when the playlist was just created and the screen should open the
 * video picker straight away, so the user can fill the empty playlist.
 */
@Serializable
data class VideoPlaylistDetailNavKey(
    val playlistHandle: Long,
    val type: PlaylistType,
    val isNewlyCreated: Boolean = false,
) : NavKey

@Serializable
data object MediaSearchNavKey : NavKey

@Serializable
data class AlbumCoverSelectionNavKey(val albumId: Long) : NavKey

@Serializable
data class PhotosSelectionNavKey(
    val albumId: Long,
    val selectionMode: Int,
) : NavKey

@Serializable
data object CreateAlbumDialogNavKey : NavKey {
    const val RESULT = "CreateAlbumDialogNavKey::result"
}

/**
 * Result returned once an album has been created from [CreateAlbumDialogNavKey].
 */
@Serializable
data class CreateAlbumDialogResult(
    val albumId: Long,
    val albumName: String,
)

@Serializable
data object AlbumDecryptionKeyNavKey : NavKey

@Serializable
@Parcelize
data object CameraUploadsProgressNavKey : NavKey, Parcelable

@Serializable
@Parcelize
data class SelectVideosForPlaylistNavKey(
    val nodeHandle: Long = -1L,
    val nodeName: String? = null,
    val playlistHandle: Long = -1L,
    val isNewlyCreated: Boolean = false,
) : NavKey, Parcelable {
    override fun toString() = "SelectVideosForPlaylistNavKey(nodeHandle=$nodeHandle, " +
            "playlistHandle=$playlistHandle, isNewlyCreated=$isNewlyCreated)"

    companion object {
        const val RESULT = "SelectVideosForPlaylistNavKey::result"
    }
}

/**
 * @property link the album link. It does not contain the `autoplay` parameter.
 * @property autoplay the value of the `autoplay` parameter of the link, or null when the link has
 * none. When it is not null, the album link screen starts the slideshow after the album loads.
 */
@Serializable
data class AlbumImportNavKey(
    val link: String?,
    val autoplay: String? = null,
) : NoSessionNavKey.Optional {
    override fun toString() =
        "AlbumImportNavKey(hasLink=${link != null}, hasAutoplay=${autoplay != null})"
}

@Serializable
data object VideoRecentlyWatchedNavKey : NavKey

@Serializable
@Parcelize
data class SelectVideosSearchNavKey(
    val nodeHandle: Long = -1L,
    val nodeName: String? = null,
    val playlistHandle: Long = -1L,
    val isNewlyCreated: Boolean = false,
) : NavKey, Parcelable {
    override fun toString() = "SelectVideosSearchNavKey(nodeHandle=$nodeHandle, " +
            "playlistHandle=$playlistHandle, isNewlyCreated=$isNewlyCreated)"

    companion object {
        const val RESULT = "SelectVideosSearchNavKey::result"
    }
}
/**
 * Opens the video player for a video that another app sends to MEGA.
 *
 * The video has no MEGA node, so this destination opens without a session. The player reads
 * [contentUri] directly, because it plays in the activity that holds the read grant of the uri. A
 * copy is made only when the user saves the video to MEGA.
 *
 * @property contentUri the uri that the other app sent
 * @property fileName the name of the video, with a video extension
 * @property mimeType the MIME type of the video
 */
@Serializable
data class ExternalVideoPlayerNavKey(
    val contentUri: String,
    val fileName: String,
    val mimeType: String,
) : NoSessionNavKey.Optional {
    override fun toString() = "ExternalVideoPlayerNavKey(mimeType=$mimeType)"
}

/**
 * Identifies the content of an [ExternalVideoPlayerNavKey] destination: its view model store and
 * its saved state.
 *
 * Navigation 3 uses the `toString()` of the key when no content key is given, and that string
 * does not contain the uri, so that the uri is not written to a log. Without this key, two videos
 * with the same MIME type share one view model store, and a second video opens the player of the
 * first one.
 */
fun ExternalVideoPlayerNavKey.contentKey(): String = "ExternalVideoPlayerNavKey|$contentUri"

/**
 * Opens the audio player for an audio file that another app sends to MEGA.
 *
 * The file has no MEGA node, so this destination opens without a session. The player plays a copy
 * of the file in the app cache, not the uri that the other app sent, because playback continues in
 * the audio player service after the activity that holds the read grant of the uri closes.
 *
 * @property localFilePath the path of the copy of the file in the app cache
 * @property fileName the name of the audio file, with an audio extension
 * @property mimeType the MIME type of the audio file
 */
@Serializable
data class ExternalAudioPlayerNavKey(
    val localFilePath: String,
    val fileName: String,
    val mimeType: String,
) : NoSessionNavKey.Optional {
    override fun toString() = "ExternalAudioPlayerNavKey(mimeType=$mimeType)"
}

/**
 * Identifies the content of an [ExternalAudioPlayerNavKey] destination: its view model store and
 * its saved state.
 *
 * The `toString()` of the key does not contain the path, so that the file name is not written to a
 * log. Each copy has its own folder, so the path identifies the file.
 * Without this key, two audio files with the same MIME type share one view model store, and a
 * second file opens the player of the first one.
 */
fun ExternalAudioPlayerNavKey.contentKey(): String = "ExternalAudioPlayerNavKey|$localFilePath"
