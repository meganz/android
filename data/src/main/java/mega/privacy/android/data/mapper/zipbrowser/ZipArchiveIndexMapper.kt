package mega.privacy.android.data.mapper.zipbrowser

import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveEntry
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveIndex
import net.lingala.zip4j.model.FileHeader
import javax.inject.Inject

/**
 * Builds the folder structure of an archive from its decoded central directory records.
 */
internal class ZipArchiveIndexMapper @Inject constructor(
    private val zipArchiveEntryMapper: ZipArchiveEntryMapper,
) {

    operator fun invoke(archivePath: String, headers: List<FileHeader>): ZipArchiveIndex {
        val entries = LinkedHashMap<String, ZipArchiveEntry>(headers.size * 2)
        // The index becomes the entry's node id, which lists use as their item key, so it must
        // stay unique even when folders are synthesised or a path appears twice.
        var nextIndex = 0
        val declaredPaths = HashSet<String>(headers.size * 2)
        headers.forEach { header ->
            val entry = zipArchiveEntryMapper(header, 0)
            if (entry.path.isEmpty()) return@forEach
            // Extraction reads the first record of a path that appears twice, as zip4j does, so
            // the listing must show the size and the date of that record too.
            if (!declaredPaths.add(entry.path)) return@forEach
            addMissingAncestors(entries, entry.parentPath) { nextIndex++ }
            // A declared folder can arrive after a child already synthesised it; the declared
            // record carries the real timestamp, so it wins.
            entries[entry.path] = entry.copy(index = entries[entry.path]?.index ?: nextIndex++)
        }

        return ZipArchiveIndex(
            archivePath = archivePath,
            entries = entries,
            isEncrypted = headers.any { it.isEncrypted },
        )
    }

    private fun addMissingAncestors(
        entries: LinkedHashMap<String, ZipArchiveEntry>,
        parentPath: String?,
        nextIndex: () -> Int,
    ) {
        if (parentPath.isNullOrEmpty() || entries.containsKey(parentPath)) return
        addMissingAncestors(
            entries,
            parentPath.substringBeforeLast(SEPARATOR, "").takeIf { it.isNotEmpty() },
            nextIndex,
        )
        entries[parentPath] = zipArchiveEntryMapper.folder(parentPath, nextIndex())
    }

    private companion object {
        const val SEPARATOR = '/'
    }
}
