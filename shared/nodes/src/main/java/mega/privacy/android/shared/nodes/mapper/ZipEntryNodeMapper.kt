package mega.privacy.android.shared.nodes.mapper

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveEntry
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveIndex
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFolderNode
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

/**
 * Turns an archive entry into the node the Cloud Drive list components consume.
 */
class ZipEntryNodeMapper @Inject constructor(
    private val getFileTypeInfoByNameUseCase: GetFileTypeInfoByNameUseCase,
) {

    operator fun invoke(entry: ZipArchiveEntry, archiveIndex: ZipArchiveIndex): TypedNode =
        if (entry.isDirectory) {
            ZipEntryTypedFolderNode(
                entryPath = entry.path,
                archivePath = archiveIndex.archivePath,
                id = NodeId(entry.index.toLong()),
                name = entry.name,
                childFolderCount = archiveIndex.folderCountOf(entry.path),
                childFileCount = archiveIndex.fileCountOf(entry.path),
            )
        } else {
            ZipEntryTypedFileNode(
                entryPath = entry.path,
                archivePath = archiveIndex.archivePath,
                isNestedArchive = entry.isNestedArchive,
                id = NodeId(entry.index.toLong()),
                name = entry.name,
                size = entry.size,
                // Node timestamps are in seconds, but a zip header gives milliseconds.
                modificationTime = entry.modificationTime.milliseconds.inWholeSeconds,
                type = getFileTypeInfoByNameUseCase(entry.name),
            )
        }
}
