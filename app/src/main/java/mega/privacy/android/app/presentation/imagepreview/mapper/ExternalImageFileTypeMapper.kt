package mega.privacy.android.app.presentation.imagepreview.mapper

import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.GifFileTypeInfo
import javax.inject.Inject

/**
 * Maps the [FileTypeInfo] of an image that another app sent to MEGA to the file type value of the
 * external image analytics events.
 *
 * The value list is small, so that dashboards can group the events by it.
 */
class ExternalImageFileTypeMapper @Inject constructor() {

    /**
     * Invoke
     *
     * @param fileTypeInfo the type of the copy of the image
     * @return `jpeg`, `png`, `heic`, `webp`, `gif` or `other`
     */
    operator fun invoke(fileTypeInfo: FileTypeInfo): String = when (fileTypeInfo) {
        is GifFileTypeInfo -> GIF
        else -> MIME_TYPES[fileTypeInfo.mimeType.lowercase()] ?: OTHER
    }

    private companion object {
        const val GIF = "gif"
        const val OTHER = "other"

        val MIME_TYPES = mapOf(
            "image/jpeg" to "jpeg",
            "image/png" to "png",
            "image/heic" to "heic",
            "image/heif" to "heic",
            "image/webp" to "webp",
        )
    }
}
