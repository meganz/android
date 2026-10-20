package mega.privacy.android.app.appstate.content.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.take
import mega.privacy.android.app.appstate.content.mapper.ScreenPreferenceDestinationMapper
import mega.privacy.android.app.appstate.content.navigation.model.MainNavState
import mega.privacy.android.core.coroutine.logTypeName
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetEnabledFlaggedItemsUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.preference.MonitorNavigationItemsPreferenceUseCase
import mega.privacy.android.domain.usecase.preference.MonitorStartScreenPreferenceDestinationUseCase
import mega.privacy.android.navigation.contract.MainNavItem
import mega.privacy.android.navigation.contract.MainNavItemBadge
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import mega.privacy.android.navigation.contract.qualifier.DefaultStartScreen
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.core.coroutine.logFlow
import mega.privacy.mobile.navigation.snowflake.model.NavigationItem
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class MainNavigationStateViewModel @Inject constructor(
    mainDestinations: Set<@JvmSuppressWildcards MainNavItem>,
    getEnabledFlaggedItemsUseCase: GetEnabledFlaggedItemsUseCase,
    monitorNavigationItemsPreferenceUseCase: MonitorNavigationItemsPreferenceUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    mainNavigationBarReconciler: MainNavigationBarReconciler,
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    private val monitorStartScreenPreferenceDestinationUseCase: MonitorStartScreenPreferenceDestinationUseCase,
    private val screenPreferenceDestinationMapper: ScreenPreferenceDestinationMapper,
    @DefaultStartScreen private val defaultStartScreen: MainNavItemNavKey,
    val navigationResultManager: NavigationResultManager,
) : ViewModel() {

    val state: StateFlow<MainNavState> by lazy {
        combine(
            connectivityAndOfflineMode,
            getNavigationItems()
                .logFlow("Navigation Items") { items ->
                    items.map { it.destination.logTypeName() }.toString()
                },
            filteredMainNavItemsFlow
                .filter { it.isNotEmpty() }
                .map { itemSet -> itemSet.map { it.screen }.toSet().toImmutableSet() }
                .logFlow("Main Nav Screens") { screens ->
                    screens.map { it.logTypeName() }.toString()
                },
            mainNavigationBarFlow
                .filterNotNull()
                .map { it.startDestination }
                .logFlow("Navigation Bar Start Destination") { destination ->
                    destination.logTypeName()
                },
            monitorStartScreenPreferenceDestinationUseCase()
                .map {
                    screenPreferenceDestinationMapper(it) ?: defaultStartScreen
                }.take(1)
                .logFlow("Start Screen Preference Destination") { it.logTypeName() },
        ) { (isConnected, isOfflineModeEnabled), navigationItems, mainScreens, barStartDestination, startScreenPreferenceDestination ->
            MainNavState.Data(
                mainNavItems = navigationItems,
                mainNavScreens = mainScreens,
                initialDestination = barStartDestination ?: startScreenPreferenceDestination,
                isConnected = isConnected,
                isCustomisedArrangement = barStartDestination != null,
                isOfflineModeEnabled = isOfflineModeEnabled,
            )
        }.catch { Timber.e(it, "Error in NavigationItemStateViewModel") }
            .asUiStateFlow(
                scope = viewModelScope,
                initialValue = MainNavState.Loading
            )
    }

    private val isConnected: StateFlow<Boolean> =
        getConnectivityStateOrDefault()
            .stateIn(viewModelScope, SharingStarted.Lazily, true)

    /**
     * Connectivity paired with the Offline Mode flag. They travel together so the state keeps one
     * combine source, and so that every offline decision reads the flag it must be gated on.
     */
    private val connectivityAndOfflineMode: Flow<Pair<Boolean, Boolean>> = combine(
        isConnected,
        flow { emit(getFeatureFlagValueUseCase(ApiFeatures.OfflineModePhase1)) }
            .catch {
                Timber.e(it, "Error reading the Offline Mode flag")
                emit(false)
            },
    ) { connected, isOfflineModeEnabled -> connected to isOfflineModeEnabled }

    private val filteredMainNavItemsFlow =
        getEnabledFlaggedItemsUseCase(mainDestinations)
            .stateIn(viewModelScope, SharingStarted.Lazily, emptySet())

    private val mainNavigationBarFlow: StateFlow<MainNavigationBar?> =
        combine(
            filteredMainNavItemsFlow.filter { it.isNotEmpty() },
            monitorNavigationItemsPreferenceUseCase(),
            flow { emit(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation)) },
        ) { enabledItems, preference, isCustomisationEnabled ->
            mainNavigationBarReconciler(
                enabledItems = enabledItems,
                preference = preference,
                isCustomisationEnabled = isCustomisationEnabled,
            )
        }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun getNavigationItems(): Flow<ImmutableList<NavigationItem>> {
        return mainNavigationBarFlow.filterNotNull().flatMapLatest { bar ->
            val badgeFlowPair: List<Pair<Flow<MainNavItemBadge?>, MainNavItem>> =
                bar.items.map { (it.badge ?: flowOf(null)) to it }
            val navigationItemFlows = badgeFlowPair.map { (badgeFlow, mainNavItem) ->
                combine(
                    isConnected,
                    isAvailableOffline(mainNavItem),
                    badgeFlow
                ) { connected: Boolean, availableOffline: Boolean, badge: MainNavItemBadge? ->
                    mapToNavigationItem(
                        mainNavItem = mainNavItem,
                        isEnabled = connected || availableOffline,
                        badge = badge
                    )
                }
            }
            combine(navigationItemFlows) { it.toList().toImmutableList() }
        }
    }

    /**
     * Whether the item stays usable without a connection: either always, or because the feature
     * that makes it usable offline is on.
     */
    private fun isAvailableOffline(mainNavItem: MainNavItem): Flow<Boolean> = flow {
        emit(
            mainNavItem.availableOffline ||
                    mainNavItem.offlineFeature?.let { getFeatureFlagValueUseCase(it) } == true
        )
    }.catch {
        Timber.e(it, "Error reading the offline feature of ${mainNavItem.id}")
        emit(mainNavItem.availableOffline)
    }

    private fun mapToNavigationItem(
        mainNavItem: MainNavItem,
        isEnabled: Boolean,
        badge: MainNavItemBadge?,
    ): NavigationItem = NavigationItem(
        destination = mainNavItem.destination,
        icon = mainNavItem.icon,
        selectedIcon = mainNavItem.selectedIcon,
        label = mainNavItem.label,
        preferredSlot = mainNavItem.preferredSlot,
        analyticsEventIdentifier = mainNavItem.analyticsEventIdentifier,
        isEnabled = isEnabled,
        badge = badge
    )

    private fun getConnectivityStateOrDefault(): Flow<Boolean> = monitorConnectivityUseCase()
        .catch {
            Timber.e(
                it,
                "Error monitoring connectivity, defaulting to connected state"
            )
            emit(true)
        }
}
