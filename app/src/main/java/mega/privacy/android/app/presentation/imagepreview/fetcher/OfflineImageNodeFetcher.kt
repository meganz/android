package mega.privacy.android.app.presentation.imagepreview.fetcher

import android.os.Bundle
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.qualifier.DefaultDispatcher
import mega.privacy.android.domain.usecase.GetOfflineNodesByParentIdUseCase
import mega.privacy.android.domain.usecase.MonitorOfflineImageNodesUseCase
import timber.log.Timber
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
internal class OfflineImageNodeFetcher @Inject constructor(
    private val monitorOfflineNodesUseCase: MonitorOfflineImageNodesUseCase,
    private val getOfflineNodesByParentIdUseCase: GetOfflineNodesByParentIdUseCase,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : ImageNodeFetcher {
    override fun monitorImageNodes(bundle: Bundle): Flow<List<ImageNode>> {
        val parentId = if (bundle.containsKey(PARENT_ID)) bundle.getInt(PARENT_ID) else null
        return monitorOfflineNodesUseCase(path = bundle.getString(PATH, ""))
            .mapLatest { imageNodes ->
                val byName =
                    imageNodes.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, ImageNode::name))
                parentId?.let { byName.inOrderOfFolder(it) } ?: byName
            }.flowOn(defaultDispatcher)
    }

    /**
     * Sorts the images in the order of the Offline list of [parentId], so that the images show in
     * the order of the list that the user opened them from. An image that the list does not show
     * keeps its position by name after the listed images.
     */
    private suspend fun List<ImageNode>.inOrderOfFolder(parentId: Int): List<ImageNode>? =
        runCatching { getOfflineNodesByParentIdUseCase(parentId) }
            .onFailure { Timber.e(it, "Failed to get the order of the offline folder") }
            .getOrNull()
            ?.mapIndexedNotNull { index, info -> info.handle.toLongOrNull()?.let { it to index } }
            ?.toMap()
            ?.let { positions -> sortedBy { positions[it.id.longValue] ?: Int.MAX_VALUE } }

    internal companion object {
        const val PATH: String = "path"

        /**
         * Id of the Offline folder that lists the images, or -1 for the root of the Offline section
         */
        const val PARENT_ID: String = "parentId"
    }
}
