package mega.privacy.android.app.presentation.versions.mapper

import mega.privacy.android.app.presentation.versions.model.VersionItemUiModel
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.UnTypedNode
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailRequest
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import mega.privacy.android.shared.nodes.model.NodeSubtitleText
import javax.inject.Inject

/**
 * Maps a file version to [VersionItemUiModel]
 */
class VersionItemUiModelMapper @Inject constructor(
    private val fileTypeIconMapper: FileTypeIconMapper,
) {

    /**
     * @param version The file version
     * @param isCurrentVersion True when [version] is the current version of the file
     */
    operator fun invoke(version: FileNode, isCurrentVersion: Boolean) = VersionItemUiModel(
        id = version.id,
        name = version.name,
        subtitle = NodeSubtitleText.FileSubtitle(
            fileSizeValue = version.size,
            modificationTime = version.modificationTime,
            showPublicLinkCreationTime = false,
        ),
        iconRes = fileTypeIconMapper(version.type.extension),
        thumbnailData = ThumbnailRequest(id = version.id).takeIf { version.hasThumbnail },
        isCurrentVersion = isCurrentVersion,
    )

    /**
     * @param versions The versions of a file, current version first, in the order of
     * GetNodeVersionsByHandleUseCase. Nodes that are not files are skipped.
     */
    operator fun invoke(versions: List<UnTypedNode>): List<VersionItemUiModel> =
        versions.mapIndexedNotNull { index, version ->
            (version as? FileNode)?.let { invoke(it, isCurrentVersion = index == 0) }
        }
}
