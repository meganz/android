package mega.privacy.android.data.mapper.zipbrowser

import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveEntry
import net.lingala.zip4j.model.FileHeader
import javax.inject.Inject

/**
 * Maps a zip4j central directory record to the domain entry, and synthesises the folders that
 * entry paths imply but that the archive never declared.
 */
internal class ZipArchiveEntryMapper @Inject constructor() {

    operator fun invoke(header: FileHeader, index: Int): ZipArchiveEntry {
        val path = header.fileName.trimEnd(SEPARATOR)
        return ZipArchiveEntry(
            index = index,
            path = path,
            name = path.substringAfterLast(SEPARATOR),
            parentPath = path.substringBeforeLast(SEPARATOR, "").takeIf { it.isNotEmpty() },
            size = header.uncompressedSize,
            modificationTime = header.lastModifiedTimeEpoch,
            isDirectory = header.isDirectory,
            isEncrypted = header.isEncrypted,
            isNameDecodable = path.isDecodable(),
        )
    }

    /**
     * A folder that only exists as a path segment of some other entry, for archives that do not
     * declare their directories.
     */
    fun folder(path: String, index: Int) = ZipArchiveEntry(
        index = index,
        path = path,
        name = path.substringAfterLast(SEPARATOR),
        parentPath = path.substringBeforeLast(SEPARATOR, "").takeIf { it.isNotEmpty() },
        size = 0L,
        modificationTime = 0L,
        isDirectory = true,
        isEncrypted = false,
        isNameDecodable = path.isDecodable(),
    )

    /**
     * A control character cannot come from a real file name, so a name holding one was read with
     * the wrong charset just as surely as one holding a replacement character.
     */
    private fun String.isDecodable() = none { it == REPLACEMENT_CHAR || it.isISOControl() }

    private companion object {
        const val SEPARATOR = '/'
        const val REPLACEMENT_CHAR = '\uFFFD'
    }
}
