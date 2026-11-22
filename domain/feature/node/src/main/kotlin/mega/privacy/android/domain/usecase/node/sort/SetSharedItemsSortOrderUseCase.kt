package mega.privacy.android.domain.usecase.node.sort

import kotlinx.coroutines.flow.first
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.preference.FolderPreference
import mega.privacy.android.domain.entity.preference.FolderPreferenceKeys
import mega.privacy.android.domain.entity.preference.SortingPreference
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.usecase.SetOthersSortOrder
import mega.privacy.android.domain.usecase.folderpreference.SetFolderPreferenceUseCase
import mega.privacy.android.domain.usecase.setting.MonitorSortingPreferenceUseCase
import javax.inject.Inject

/**
 * Save the Shared Items order, which [MonitorSharedItemsSortOrderUseCase] monitors.
 */
class SetSharedItemsSortOrderUseCase @Inject constructor(
    private val monitorSortingPreferenceUseCase: MonitorSortingPreferenceUseCase,
    private val setFolderPreferenceUseCase: SetFolderPreferenceUseCase,
    private val setOthersSortOrder: SetOthersSortOrder,
) {

    /**
     * @param order the sort order to save
     */
    suspend operator fun invoke(order: SortOrder) {
        if (monitorSortingPreferenceUseCase().first() == SortingPreference.PerFolder) {
            setFolderPreferenceUseCase(
                FolderPreference(
                    folderKey = FolderPreferenceKeys.SHARED_ITEMS,
                    sortOrder = order,
                    // Not read: each tab keeps its view type under its own key.
                    viewType = ViewType.LIST,
                )
            )
        } else {
            setOthersSortOrder(order)
        }
    }
}
