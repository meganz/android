package mega.privacy.android.domain.usecase

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.entity.photos.AlbumId
import mega.privacy.android.domain.entity.photos.AlbumPhotoId
import mega.privacy.android.domain.repository.AlbumRepository
import mega.privacy.android.domain.repository.PhotosRepository
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import javax.inject.Inject

/**
 * Monitors the image and video nodes of a user album.
 *
 * The nodes are fetched by handle, not read from the media cache of [PhotosRepository], because
 * that cache is empty until a full media scan ends.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MonitorCustomAlbumNodesUseCase @Inject constructor(
    private val albumRepository: AlbumRepository,
    private val photosRepository: PhotosRepository,
    private val monitorNodeUpdatesUseCase: MonitorNodeUpdatesUseCase,
) {
    operator fun invoke(albumId: AlbumId): Flow<List<ImageNode>> =
        monitorElements(albumId).flatMapLatest { elements ->
            monitorNodeUpdatesUseCase()
                .filter { it.affects(elements) }
                .map { }
                .onStart { emit(Unit) }
                .mapLatest { fetchNodes(elements) }
        }

    private fun monitorElements(albumId: AlbumId): Flow<List<AlbumPhotoId>> = flow {
        emit(getElements(albumId))
        emitAll(albumRepository.monitorAlbumElementIds(albumId).map { getElements(albumId) })
    }

    private suspend fun getElements(albumId: AlbumId): List<AlbumPhotoId> =
        albumRepository.getAlbumElementIDs(albumId, refresh = false)

    private suspend fun fetchNodes(elements: List<AlbumPhotoId>): List<ImageNode> =
        elements.mapNotNull { photosRepository.fetchImageNode(it.nodeId) }

    /**
     * A folder that becomes sensitive changes the sensitivity of the nodes inside it, so the
     * album nodes must be fetched again even when no album node is in the update.
     */
    private fun NodeUpdate.affects(elements: List<AlbumPhotoId>): Boolean {
        val albumNodeIds: Set<NodeId> = elements.mapTo(mutableSetOf()) { it.nodeId }
        return changes.any { (node, nodeChanges) ->
            node.id in albumNodeIds ||
                    (node is FolderNode && NodeChanges.Sensitive in nodeChanges)
        }
    }
}
