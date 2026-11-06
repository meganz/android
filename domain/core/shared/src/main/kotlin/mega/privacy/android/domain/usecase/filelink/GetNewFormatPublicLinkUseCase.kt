package mega.privacy.android.domain.usecase.filelink

import javax.inject.Inject

/**
 * Converts an old format public file or folder link (`https://mega.nz/#!handle!key` or
 * `https://mega.nz/#F!handle!key`) to the new format (`https://mega.nz/file/handle#key` or
 * `https://mega.nz/folder/handle#key`).
 *
 * The app must share a public link in the new format, because the old format is deprecated.
 * A link that is already in the new format, or that is not a public file or folder link, is
 * returned unchanged. An old format folder link with a sub-handle (`#F!handle!key!subHandle`) is
 * also returned unchanged, because the old format does not tell if the sub-handle is a file or a
 * folder.
 */
class GetNewFormatPublicLinkUseCase @Inject constructor() {

    /**
     * Invoke
     *
     * @param link The public link.
     * @return The link in the new format.
     */
    operator fun invoke(link: String): String {
        val match = oldFormatLinkRegex.matchEntire(link) ?: return link
        val (host, folderMarker, handle, key) = match.destructured
        val type = if (folderMarker.isEmpty()) "file" else "folder"
        val keySuffix = if (key.isEmpty()) "" else "#$key"
        return "$host/$type/$handle$keySuffix"
    }

    companion object {
        private val oldFormatLinkRegex =
            Regex("^(https://[^/?#]+)[^#]*#(F?)!([^!/?#]+)(?:!([^!/?#]*))?$")
    }
}
