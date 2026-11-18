package mega.privacy.android.domain.usecase.folderpreference

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.preference.FolderPreferenceKeys
import mega.privacy.android.domain.entity.preference.SortingPreference
import mega.privacy.android.domain.usecase.setting.MonitorSortingPreferenceUseCase
import javax.inject.Inject

/**
 * Monitor the sort order to apply to a folder: the per-folder value when the user chose
 * [SortingPreference.PerFolder]; otherwise [orElse], the current global behaviour.
 */
class MonitorFolderSortOrderUseCase @Inject constructor(
    private val monitorSortingPreferenceUseCase: MonitorSortingPreferenceUseCase,
    private val monitorFolderPreferenceUseCase: MonitorFolderPreferenceUseCase,
) {
    /**
     * @param folderKey base64 node handle for cloud/shares, [FolderPreferenceKeys.OFFLINE_ROOT] or
     * [FolderPreferenceKeys.offlineFolder] for offline; null when the list is not a folder or the
     * folder is not found, so there is no value to store and [orElse] applies
     * @param orElse the current global sort order flow, used when per-folder sorting is off
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(folderKey: String?, orElse: Flow<SortOrder>): Flow<SortOrder> =
        monitorSortingPreferenceUseCase().flatMapLatest { preference ->
            if (preference == SortingPreference.PerFolder && folderKey != null) {
                monitorFolderPreferenceUseCase(folderKey)
                    .map { it?.sortOrder ?: SortOrder.ORDER_DEFAULT_ASC }
            } else {
                orElse
            }
        }
}
