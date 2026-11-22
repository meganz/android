package mega.privacy.android.domain.usecase.node.sort

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.preference.FolderPreferenceKeys
import mega.privacy.android.domain.entity.preference.SortingPreference
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderPreferenceUseCase
import mega.privacy.android.domain.usecase.setting.MonitorSortingPreferenceUseCase
import javax.inject.Inject

/**
 * Monitor the Shared Items order: the one sort order of the Incoming shares, Outgoing shares and
 * Links tabs when [mega.privacy.android.domain.featuretoggle.ApiFeatures.SharedItemsSortOrder] is
 * enabled.
 *
 * When the user saves sort orders per folder, the order is stored under
 * [FolderPreferenceKeys.SHARED_ITEMS]. Until the user selects an order on one of the tabs, the
 * order that the user saved for the Incoming shares tab applies, so that the user keeps it.
 * Otherwise the order is the others sort order, which the Incoming shares tab also uses.
 */
class MonitorSharedItemsSortOrderUseCase @Inject constructor(
    private val monitorSortingPreferenceUseCase: MonitorSortingPreferenceUseCase,
    private val monitorFolderPreferenceUseCase: MonitorFolderPreferenceUseCase,
    private val monitorOthersSortOrderUseCase: MonitorOthersSortOrderUseCase,
) {

    /**
     * @return a flow of the Shared Items order
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<SortOrder> =
        monitorSortingPreferenceUseCase().flatMapLatest { preference ->
            if (preference == SortingPreference.PerFolder) {
                combine(
                    monitorFolderPreferenceUseCase(FolderPreferenceKeys.SHARED_ITEMS),
                    monitorFolderPreferenceUseCase(FolderPreferenceKeys.INCOMING_SHARES),
                ) { sharedItems, incomingShares ->
                    sharedItems?.sortOrder
                        ?: incomingShares?.sortOrder
                        ?: SortOrder.ORDER_DEFAULT_ASC
                }
            } else {
                monitorOthersSortOrderUseCase().filterNotNull()
            }
        }
}
