package mega.privacy.android.feature.mediaplayer.videoplayer.navigation

import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.domain.usecase.transfers.GetFileNameFromStringUriUseCase
import mega.privacy.android.navigation.contract.externalcontent.ExternalContentHandler
import mega.privacy.android.navigation.contract.navOptions
import mega.privacy.android.navigation.destination.ExternalVideoPlayerNavKey
import javax.inject.Inject

/**
 * Opens a video that another app sends to MEGA in the video player.
 *
 * The video is not copied, because a copy of a large video delays the start of playback. The player
 * plays the uri in the activity that received it, so the read grant of the uri stays valid while
 * the video plays.
 */
internal class ExternalVideoContentHandler @Inject constructor(
    private val getFileNameFromStringUriUseCase: GetFileNameFromStringUriUseCase,
) : ExternalContentHandler {

    /**
     * A new video replaces the player of an earlier one, and everything above that player. All
     * video player screens share one player, so a player screen under the new one would pause or
     * hide the new video.
     */
    override val navOptions = navOptions {
        popUpTo<ExternalVideoPlayerNavKey> {
            inclusive = true
            firstOccurrence = true
        }
    }

    override fun canHandle(mimeType: String): Boolean = mimeType in VIDEO_MIME_TYPES

    override suspend fun getNavKeys(uri: Uri, mimeType: String): List<NavKey>? {
        if (uri.scheme != CONTENT_SCHEME) return null
        val fileName = withVideoExtension(
            fileName = getFileNameFromStringUriUseCase(uri.toString())
                ?: uri.lastPathSegment
                ?: DEFAULT_FILE_NAME,
            mimeType = mimeType,
        )
        return listOf(
            ExternalVideoPlayerNavKey(
                contentUri = uri.toString(),
                fileName = fileName,
                mimeType = mimeType,
            )
        )
    }

    /**
     * The upload names the file in Cloud Drive from its local name, and Cloud Drive gets the type of
     * a file from its extension. A name without a video extension (for example "VID_001") gets the
     * extension of [mimeType], so that Cloud Drive shows the uploaded file as a video.
     */
    private fun withVideoExtension(fileName: String, mimeType: String): String {
        val mimeTypeMap = MimeTypeMap.getSingleton()
        val currentExtension = fileName.substringAfterLast('.', missingDelimiterValue = "")
        val hasVideoExtension = mimeTypeMap.getMimeTypeFromExtension(currentExtension.lowercase())
            ?.startsWith(VIDEO_MIME_PREFIX) == true
        if (hasVideoExtension) return fileName
        val extension = mimeTypeMap.getExtensionFromMimeType(mimeType) ?: return fileName
        return "$fileName.$extension"
    }

    private companion object {
        val VIDEO_MIME_TYPES = setOf(
            "video/mp4",
            "video/quicktime",
            "video/x-matroska",
            "video/webm",
            "video/3gpp",
            "video/avi",
            "video/x-msvideo",
        )
        const val VIDEO_MIME_PREFIX = "video/"
        const val CONTENT_SCHEME = "content"
        const val DEFAULT_FILE_NAME = "video"
    }
}
