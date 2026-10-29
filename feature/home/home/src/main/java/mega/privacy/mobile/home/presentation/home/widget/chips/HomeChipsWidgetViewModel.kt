package mega.privacy.mobile.home.presentation.home.widget.chips

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetEnabledFlaggedItemsUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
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
    mainNavItems: Set<@JvmSuppressWildcards MainNavItem>,
    getEnabledFlaggedItemsUseCase: GetEnabledFlaggedItemsUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val monitorNavigationItemsPreferenceUseCase: MonitorNavigationItemsPreferenceUseCase,
    private val mainNavigationBarReconciler: MainNavigationBarReconciler,
) : ViewModel() {

    private val enabledMainNavItems = getEnabledFlaggedItemsUseCase(mainNavItems)

    /**
     * The hidden section ids are the ids of the navigation bar items, not the saved ids, because
     * the bar does not show the saved ids after the limit. A chip for such a section must stay
     * visible, so that the user can still open the section from Home.
     */
    val uiState: StateFlow<HomeChipsUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            enabledMainNavItems,
            monitorNavigationItemsPreferenceUseCase(),
            flow { emit(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation)) },
        ) { enabledItems, preference, isCustomisationEnabled ->
            HomeChipsUiState(
                hiddenSectionIds = if (isCustomisationEnabled) {
                    mainNavigationBarReconciler(
                        enabledItems = enabledItems,
                        savedItemIds = preference?.orderedVisibleItemIds,
                        isCustomisationEnabled = true,
                    ).items.map { it.id }.toSet()
                } else {
                    emptySet()
                },
            )
        }.catch { Timber.e(it, "Failed to monitor navigation items preference") }
            .asUiStateFlow(
                viewModelScope,
                HomeChipsUiState(hiddenSectionIds = emptySet()),
            )
    }
}
