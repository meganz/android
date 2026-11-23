package mega.privacy.android.feature.mediaplayer.navigation

import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.file.CopyExternalContentToCacheUseCase
import mega.privacy.android.domain.usecase.transfers.GetFileNameFromStringUriUseCase
import mega.privacy.android.navigation.contract.externalcontent.ExternalContentHandler
import mega.privacy.android.navigation.contract.navOptions
import mega.privacy.android.navigation.destination.ExternalAudioPlayerNavKey
import timber.log.Timber
import java.io.IOException
import javax.inject.Inject

/**
 * Opens an audio file that another app sends to MEGA in the audio player.
 *
 * The file is copied into the app cache first, while the read grant of the receiving activity is
 * still valid. The audio player service plays the copy, because playback continues in the
 * background after that activity closes and the grant is removed. An MP3 file is small, so the
 * copy is fast.
 */
internal class ExternalAudioContentHandler @Inject constructor(
    private val getFileNameFromStringUriUseCase: GetFileNameFromStringUriUseCase,
    private val copyExternalContentToCacheUseCase: CopyExternalContentToCacheUseCase,
) : ExternalContentHandler {

    /**
     * A new file replaces the player of an earlier one, and everything above that player, so
     * that Back from the new player does not return to a player of a file that no longer plays.
     */
    override val navOptions = navOptions {
        popUpTo<ExternalAudioPlayerNavKey> {
            inclusive = true
            firstOccurrence = true
        }
    }

    override fun canHandle(mimeType: String): Boolean = mimeType in AUDIO_MIME_TYPES

    override suspend fun getNavKeys(uri: Uri, mimeType: String): List<NavKey>? {
        if (uri.scheme != CONTENT_SCHEME) return null
        val fileName = withAudioExtension(
            getFileNameFromStringUriUseCase(uri.toString())
                ?: uri.lastPathSegment
                ?: DEFAULT_FILE_NAME
        )
        val copy = try {
            copyExternalContentToCacheUseCase(UriPath(uri.toString()), fileName)
        } catch (e: IOException) {
            Timber.e(e, "External audio: copy failed")
            null
        } ?: return null
        return listOf(
            ExternalAudioPlayerNavKey(
                localFilePath = copy.absolutePath,
                fileName = copy.name,
                mimeType = mimeType,
            )
        )
    }

    /**
     * The upload names the file in Cloud Drive from its local name, and Cloud Drive gets the type of
     * a file from its extension. A name without an audio extension (for example "track_01") gets the
     * extension "mp3", so that Cloud Drive shows the uploaded file as audio.
     *
     * The extension is not read from the MIME type, because Android has no extension for several
     * of the MP3 aliases (for example "audio/x-mpeg"). Every MIME type of this handler is MP3.
     */
    private fun withAudioExtension(fileName: String): String {
        val currentExtension = fileName.substringAfterLast('.', missingDelimiterValue = "")
        val hasAudioExtension = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(currentExtension.lowercase())
            ?.startsWith(AUDIO_MIME_PREFIX) == true
        return if (hasAudioExtension) fileName else "$fileName.$MP3_EXTENSION"
    }

    private companion object {
        /**
         * "audio/mpeg" is the registered MIME type of MP3. The others are aliases that file
         * managers and messaging apps still send for MP3 files.
         */
        val AUDIO_MIME_TYPES = setOf(
            "audio/mpeg",
            "audio/mp3",
            "audio/mpeg3",
            "audio/mpg",
            "audio/x-mp3",
            "audio/x-mpeg",
            "audio/x-mpeg-3",
            "audio/x-mpg",
        )
        const val AUDIO_MIME_PREFIX = "audio/"
        const val MP3_EXTENSION = "mp3"
        const val CONTENT_SCHEME = "content"
        const val DEFAULT_FILE_NAME = "audio"
    }
}
