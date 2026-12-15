package mega.privacy.android.domain.usecase.filelink

import mega.privacy.android.domain.usecase.link.DecodeLinkUseCase
import javax.inject.Inject

/**
 * Converts an old format public file or folder link (`https://mega.nz/#!handle!key` or
 * `https://mega.nz/#F!handle!key`) to the new format (`https://mega.nz/file/handle#key` or
 * `https://mega.nz/folder/handle#key`).
 *
 * The app must share a public link in the new format, because the old format is deprecated.
 * The link is decoded with [DecodeLinkUseCase] before the conversion, because the app also
 * receives a public link with the `mega://` scheme (for example from "Open in app" on the mobile
 * website) or without a scheme, and the shared link must be an `https://` link.
 * A decoded link that is already in the new format, or that is not a public file or folder link,
 * is not converted. An old format folder link with a sub-handle (`#F!handle!key!subHandle`) is
 * also not converted, because the old format does not tell if the sub-handle is a file or a
 * folder. For a link that is not converted, an `https://` link is returned unchanged, so that
 * the shared link is the same as the link that the user opened, and any other link is returned
 * decoded, so that the shared link is an `https://` link.
 */
class GetNewFormatPublicLinkUseCase @Inject constructor(
    private val decodeLinkUseCase: DecodeLinkUseCase,
) {

    /**
     * Invoke
     *
     * @param link The public link.
     * @return The `https://` link in the new format.
     */
    operator fun invoke(link: String): String {
        val decodedLink = decodeLinkUseCase(link)
        val match = oldFormatLinkRegex.matchEntire(decodedLink)
            ?: return if (link.startsWith(HTTPS_SCHEME)) link else decodedLink
        val (host, folderMarker, handle, key) = match.destructured
        val type = if (folderMarker.isEmpty()) "file" else "folder"
        val keySuffix = if (key.isEmpty()) "" else "#$key"
        return "$host/$type/$handle$keySuffix"
    }

    companion object {
        private const val HTTPS_SCHEME = "https://"
        private val oldFormatLinkRegex =
            Regex("^(https://[^/?#]+)[^#]*#(F?)!([^!/?#]+)(?:!([^!/?#]*))?$")
    }
}
