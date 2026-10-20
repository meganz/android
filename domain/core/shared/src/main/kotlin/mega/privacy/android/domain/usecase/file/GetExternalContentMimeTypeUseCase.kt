package mega.privacy.android.domain.usecase.file

import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.repository.FileSystemRepository
import javax.inject.Inject

/**
 * Use case to get the MIME type of content that another app sends to open.
 *
 * The candidates are checked in this order, and the first specific one is returned:
 * 1. the MIME type that the sender declares;
 * 2. the MIME type that the content provider reports (content uris only);
 * 3. the MIME type of the display name extension (content uris only, because their path often
 *    has no extension);
 * 4. the MIME type of the uri path extension.
 *
 * The use case ignores `application/octet-stream` and MIME types with a wildcard, so that a file
 * with a generic declared type can still be identified by its name.
 */
class GetExternalContentMimeTypeUseCase @Inject constructor(
    private val fileSystemRepository: FileSystemRepository,
) {
    /**
     * Invoke
     *
     * @param uriPath the uri of the content
     * @param declaredMimeType the MIME type that the sender declares, if any
     * @return the normalized MIME type, or null if no specific MIME type is found
     */
    suspend operator fun invoke(uriPath: UriPath, declaredMimeType: String?): String? {
        declaredMimeType.toSpecificMimeType()?.let { return it }
        if (uriPath.value.startsWith(CONTENT_SCHEME)) {
            fileSystemRepository.getContentTypeFromContentUri(uriPath)
                .toSpecificMimeType()?.let { return it }
            fileSystemRepository.getFileNameFromUri(uriPath.value)
                ?.let { fileSystemRepository.getGuessContentTypeFromName(it) }
                .toSpecificMimeType()?.let { return it }
        }
        return fileSystemRepository.getGuessContentTypeFromName(
            uriPath.value.substringBefore('?').substringBefore('#')
        ).toSpecificMimeType()
    }

    private fun String?.toSpecificMimeType() = this?.substringBefore(';')?.trim()?.lowercase()
        ?.takeIf { it.isNotEmpty() && it != GENERIC_BINARY_MIME_TYPE && !it.contains('*') }

    private companion object {
        const val CONTENT_SCHEME = "content://"
        const val GENERIC_BINARY_MIME_TYPE = "application/octet-stream"
    }
}
