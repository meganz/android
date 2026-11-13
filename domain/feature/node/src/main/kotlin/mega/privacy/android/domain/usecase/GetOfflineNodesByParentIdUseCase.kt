package mega.privacy.android.domain.usecase

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.usecase.folderpreference.GetOfflineFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.offline.GetOfflineFileInformationUseCase
import javax.inject.Inject

/**
 * Use case to get Offline nodes
 */
class GetOfflineNodesByParentIdUseCase @Inject constructor(
    private val nodeRepository: NodeRepository,
    private val getOfflineFileInformationUseCase: GetOfflineFileInformationUseCase,
    private val sortOfflineInfoUseCase: SortOfflineInfoUseCase,
    private val getOfflineFolderSortOrderUseCase: GetOfflineFolderSortOrderUseCase,
) {
    /**
     * Invoke, sorted by the sort order that the Offline list shows for [parentId], so that
     * a play queue built from the folder has the order of the list
     *
     * If parentId is -1 and searchQuery is set, the search in entire table is performed
     *
     * @param parentId Int
     * @param searchQuery String
     */
    suspend operator fun invoke(
        parentId: Int,
        searchQuery: String? = null,
    ) = invoke(parentId, searchQuery, getOfflineFolderSortOrderUseCase(parentId))

    /**
     * Invoke, sorted by [sortOrder]
     *
     * If parentId is -1 and searchQuery is set, the search in entire table is performed
     *
     * @param parentId Int
     * @param searchQuery String
     * @param sortOrder Sort order to apply after the folders-first ordering
     */
    suspend operator fun invoke(
        parentId: Int,
        searchQuery: String?,
        sortOrder: SortOrder,
    ) = coroutineScope {
        val semaphore = Semaphore(8)
        val nodes = if (searchQuery.isNullOrBlank()) {
            nodeRepository.getOfflineNodesByParentId(parentId)
        } else {
            nodeRepository.getOfflineNodesByQuery(searchQuery, parentId)
        }

        nodes
            .map {
                async {
                    semaphore.withPermit {
                        getOfflineFileInformationUseCase(it, false)
                    }
                }
            }
            .awaitAll()
            .let { sortOfflineInfoUseCase(it, sortOrder) }
    }
}