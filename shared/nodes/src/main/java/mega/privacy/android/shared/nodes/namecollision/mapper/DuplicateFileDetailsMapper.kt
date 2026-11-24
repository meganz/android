package mega.privacy.android.shared.nodes.namecollision.mapper

import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.FileNameCollision
import mega.privacy.android.domain.entity.node.NodeNameCollision
import mega.privacy.android.domain.entity.node.namecollision.NodeNameCollisionResult
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailData
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailUriRequest
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.shared.nodes.namecollision.DuplicateFileDetail
import mega.privacy.android.shared.nodes.namecollision.DuplicateFileDetails
import timber.log.Timber
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

/**
 * Maps a [NodeNameCollisionResult] to the [DuplicateFileDetails] of the duplicate items screen.
 */
class DuplicateFileDetailsMapper @Inject constructor(
    private val getFileTypeInfoByNameUseCase: GetFileTypeInfoByNameUseCase,
) {

    /**
     * @return the details of the existing and the new file, or null when the collision is a folder
     * collision or the size or the last modified time of the existing file is not known.
     */
    operator fun invoke(result: NodeNameCollisionResult): DuplicateFileDetails? {
        val collision = result.nameCollision.takeIf { it.isFile } ?: return null
        val existingSize = result.collisionSize ?: return null
        val existingLastModified = result.collisionLastModified ?: return null
        return DuplicateFileDetails(
            existingFile = DuplicateFileDetail(
                name = result.collisionName ?: collision.name,
                thumbnail = result.collisionThumbnail?.let { ThumbnailUriRequest(it) },
                sizeInBytes = existingSize,
                lastModifiedInSeconds = existingLastModified,
            ),
            newFile = DuplicateFileDetail(
                name = collision.name,
                thumbnail = newFileThumbnail(result),
                sizeInBytes = collision.size,
                lastModifiedInSeconds = when (collision) {
                    is FileNameCollision -> collision.lastModified.milliseconds.inWholeSeconds
                    is NodeNameCollision -> collision.lastModified
                },
            ),
        )
    }

    /**
     * Returns the thumbnail of the new file. For a [FileNameCollision], the thumbnail is the local
     * file at [FileNameCollision.path], because the app makes no thumbnail for a file before it is
     * uploaded, and only an image or a video file can be decoded into a thumbnail. For a
     * [NodeNameCollision], the thumbnail is the thumbnail of the node.
     */
    private fun newFileThumbnail(result: NodeNameCollisionResult): ThumbnailData? =
        when (val collision = result.nameCollision) {
            is FileNameCollision -> collision.path
                .takeIf { isImageOrVideo(collision.name) }
                ?.let { ThumbnailUriRequest(it) }

            is NodeNameCollision -> result.thumbnail?.let { ThumbnailUriRequest(it) }
        }

    private fun isImageOrVideo(name: String): Boolean =
        runCatching { getFileTypeInfoByNameUseCase(name) }
            .onFailure { Timber.e(it, "Error getting the file type") }
            .getOrNull()
            .let { it is ImageFileTypeInfo || it is VideoFileTypeInfo }
}
