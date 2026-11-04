package mega.privacy.android.app.presentation.imagepreview

import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.file.CopyExternalContentToCacheUseCase
import mega.privacy.android.domain.usecase.file.GetFileUriUseCase
import mega.privacy.android.domain.usecase.transfers.GetFileNameFromStringUriUseCase
import mega.privacy.android.navigation.contract.externalcontent.ExternalContentHandler
import mega.privacy.android.navigation.destination.ExternalImageViewerNavKey
import timber.log.Timber
import java.io.IOException
import javax.inject.Inject

/**
 * Opens an image that another app sends to MEGA in the image viewer.
 *
 * The image viewer is a separate activity and reads local files only, so the image is copied
 * into the app cache first, while the read grant of the receiving activity is still valid.
 */
class ImageExternalContentHandler @Inject constructor(
    private val getFileNameFromStringUriUseCase: GetFileNameFromStringUriUseCase,
    private val copyExternalContentToCacheUseCase: CopyExternalContentToCacheUseCase,
    private val getFileUriUseCase: GetFileUriUseCase,
) : ExternalContentHandler {

    override fun canHandle(mimeType: String): Boolean = mimeType.startsWith(IMAGE_MIME_PREFIX)

    override suspend fun getNavKeys(uri: Uri, mimeType: String): List<NavKey>? {
        if (uri.scheme != CONTENT_SCHEME) return null
        val fileName = withImageExtension(
            fileName = getFileNameFromStringUriUseCase(uri.toString())
                ?: uri.lastPathSegment
                ?: DEFAULT_FILE_NAME,
            mimeType = mimeType,
        )
        val copy = try {
            copyExternalContentToCacheUseCase(UriPath(uri.toString()), fileName)
        } catch (e: IOException) {
            Timber.e(e, "External image: copy failed")
            null
        } ?: return null
        // The uri is created here, not when the user taps "Save to Cloud Drive", because
        // FileProvider reads the file system to create it.
        val copyUri = runCatching {
            getFileUriUseCase(copy, Constants.AUTHORITY_STRING_FILE_PROVIDER)
        }.getOrElse {
            Timber.e(it, "External image: cannot create the uri of the copy")
            return null
        }
        return listOf(
            ExternalImageViewerNavKey(
                localFilePath = copy.absolutePath,
                copyUri = copyUri,
                mimeType = mimeType,
            )
        )
    }

    /**
     * The image viewer gets the type of a local file from its extension only. A name without an
     * image extension (for example "photo") gets the extension of [mimeType], so that the viewer
     * does not filter the file out.
     */
    private fun withImageExtension(fileName: String, mimeType: String): String {
        val mimeTypeMap = MimeTypeMap.getSingleton()
        val currentExtension = fileName.substringAfterLast('.', missingDelimiterValue = "")
        val hasImageExtension = mimeTypeMap.getMimeTypeFromExtension(currentExtension.lowercase())
            ?.startsWith(IMAGE_MIME_PREFIX) == true
        if (hasImageExtension) return fileName
        val extension = mimeTypeMap.getExtensionFromMimeType(mimeType) ?: return fileName
        return "$fileName.$extension"
    }

    private companion object {
        const val IMAGE_MIME_PREFIX = "image/"
        const val CONTENT_SCHEME = "content"
        const val DEFAULT_FILE_NAME = "image"
    }
}
