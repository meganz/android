package mega.privacy.mobile.home.presentation.home.widget.chips

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetEnabledFlaggedItemsUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.network.MonitorIsAvailableOfflineUseCase
import mega.privacy.android.domain.usecase.preference.MonitorNavigationItemsPreferenceUseCase
import mega.privacy.android.navigation.contract.MainNavItem
import mega.privacy.android.navigation.contract.MainNavigationBarReconciler
import mega.privacy.mobile.home.presentation.home.widget.chips.model.HomeChipsUiState
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel for the Home shortcut chips widget
 */
@HiltViewModel
class HomeChipsWidgetViewModel @Inject constructor(
    private val mainNavItems: Set<@JvmSuppressWildcards MainNavItem>,
    private val getEnabledFlaggedItemsUseCase: GetEnabledFlaggedItemsUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val monitorNavigationItemsPreferenceUseCase: MonitorNavigationItemsPreferenceUseCase,
    private val mainNavigationBarReconciler: MainNavigationBarReconciler,
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    private val monitorIsAvailableOfflineUseCase: MonitorIsAvailableOfflineUseCase,
) : ViewModel() {

    /**
     * The hidden and the disabled section ids are monitored separately, so that a failure in one
     * of them does not stop the updates of the other.
     */
    val uiState: StateFlow<HomeChipsUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            monitorHiddenSectionIds(),
            monitorDisabledSectionIds(),
        ) { hiddenSectionIds, disabledSectionIds ->
            HomeChipsUiState(
                hiddenSectionIds = hiddenSectionIds,
                disabledSectionIds = disabledSectionIds,
            )
        }.asUiStateFlow(
            viewModelScope,
            HomeChipsUiState(
                hiddenSectionIds = emptySet(),
                disabledSectionIds = emptySet(),
            ),
        )
    }

    /**
     * The hidden section ids are the ids of the navigation bar items, not the saved ids, because
     * the bar does not show the saved ids after the limit. A chip for such a section must stay
     * visible, so that the user can still open the section from Home.
     */
    private fun monitorHiddenSectionIds(): Flow<Set<String>> =
        combine(
            getEnabledFlaggedItemsUseCase(mainNavItems),
            monitorNavigationItemsPreferenceUseCase(),
            flow { emit(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation)) },
        ) { enabledItems, preference, isCustomisationEnabled ->
            if (isCustomisationEnabled) {
                mainNavigationBarReconciler(
                    enabledItems = enabledItems,
                    savedItemIds = preference?.orderedVisibleItemIds,
                    isCustomisationEnabled = true,
                ).items.map { it.id }.toSet()
            } else {
                emptySet()
            }
        }.catch {
            Timber.e(it, "Failed to monitor navigation items preference")
            emit(emptySet())
        }

    /**
     * Applies the same offline rule as the navigation bar and the Menu, so that Home does not
     * enable a section that the other entry points disable.
     */
    private fun monitorDisabledSectionIds(): Flow<Set<String>> =
        combine(
            monitorConnectivityUseCase(),
            monitorNotAvailableOfflineSectionIds(),
        ) { isConnected, notAvailableOfflineSectionIds ->
            if (isConnected) emptySet() else notAvailableOfflineSectionIds
        }.catch {
            Timber.e(it, "Failed to monitor the sections that are not usable offline")
            emit(emptySet())
        }

    /**
     * Reads every chip navigation item without a feature flag filter, because Home shows a chip
     * also when the feature flag of its navigation item is off.
     */
    private fun monitorNotAvailableOfflineSectionIds(): Flow<Set<String>> {
        val chipNavItems = mainNavItems.filter { it.id in CHIP_SECTION_IDS }
        return if (chipNavItems.isEmpty()) {
            flowOf(emptySet())
        } else {
            combine(
                chipNavItems.map { item ->
                    monitorIsAvailableOfflineUseCase(
                        availableOffline = item.availableOffline,
                        offlineFeature = item.offlineFeature,
                    ).map { isAvailableOffline -> item.id to isAvailableOffline }
                }
            ) { availability ->
                availability.filterNot { it.second }.map { it.first }.toSet()
            }
        }
    }

    companion object {
        private val CHIP_SECTION_IDS = setOf(
            HomeChipSectionIds.FAVOURITES,
            HomeChipSectionIds.OFFLINE,
            HomeChipSectionIds.CHAT,
        )
    }
}
