package mega.privacy.android.domain.usecase.folderpreference

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.usecase.GetOfflineSortOrder
import javax.inject.Inject

/**
 * Get the sort order currently applied to an Offline folder: its per-folder sort order when
 * per-folder sorting is in use, otherwise the global Offline sort order.
 */
class GetOfflineFolderSortOrderUseCase @Inject constructor(
    private val monitorFolderSortOrderUseCase: MonitorFolderSortOrderUseCase,
    private val getOfflineFolderPreferenceKeyUseCase: GetOfflineFolderPreferenceKeyUseCase,
    private val getOfflineSortOrder: GetOfflineSortOrder,
) {
    /**
     * @param nodeId database row id of the Offline folder, or the Offline root id
     */
    suspend operator fun invoke(nodeId: Int): SortOrder =
        monitorFolderSortOrderUseCase(
            folderKey = runCatching { getOfflineFolderPreferenceKeyUseCase(nodeId) }.getOrNull(),
            orElse = flow { emit(getOfflineSortOrder()) },
        ).first()
}
