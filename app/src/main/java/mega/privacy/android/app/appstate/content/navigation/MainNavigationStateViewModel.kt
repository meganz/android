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
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.take
import mega.privacy.android.app.appstate.content.mapper.ScreenPreferenceDestinationMapper
import mega.privacy.android.app.appstate.content.navigation.model.MainNavState
import mega.privacy.android.core.coroutine.logTypeName
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetEnabledFlaggedItemsUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.network.MonitorIsAvailableOfflineUseCase
import mega.privacy.android.domain.usecase.preference.MonitorNavigationItemsPreferenceUseCase
import mega.privacy.android.domain.usecase.preference.MonitorStartScreenPreferenceDestinationUseCase
import mega.privacy.android.navigation.contract.MainNavItem
import mega.privacy.android.navigation.contract.MainNavItemBadge
import mega.privacy.android.navigation.contract.MainNavigationBar
import mega.privacy.android.navigation.contract.MainNavigationBarReconciler
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import mega.privacy.android.navigation.contract.qualifier.DefaultStartScreen
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.core.coroutine.logFlow
import mega.privacy.mobile.navigation.snowflake.model.NavigationItem
import timber.log.Timber
import javax.inject.Inject
import kotlin.reflect.KClass

@HiltViewModel
class MainNavigationStateViewModel @Inject constructor(
    mainDestinations: Set<@JvmSuppressWildcards MainNavItem>,
    getEnabledFlaggedItemsUseCase: GetEnabledFlaggedItemsUseCase,
    monitorNavigationItemsPreferenceUseCase: MonitorNavigationItemsPreferenceUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    mainNavigationBarReconciler: MainNavigationBarReconciler,
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    private val monitorIsAvailableOfflineUseCase: MonitorIsAvailableOfflineUseCase,
    private val monitorStartScreenPreferenceDestinationUseCase: MonitorStartScreenPreferenceDestinationUseCase,
    private val screenPreferenceDestinationMapper: ScreenPreferenceDestinationMapper,
    @DefaultStartScreen private val defaultStartScreen: MainNavItemNavKey,
    val navigationResultManager: NavigationResultManager,
) : ViewModel() {

    val state: StateFlow<MainNavState> by lazy {
        combine(
            isConnected,
            getNavigationItems()
                .logFlow("Navigation Items") { items ->
                    items.map { it.destination.logTypeName() }.toString()
                },
            filteredMainNavItemsFlow
                .filter { it.isNotEmpty() }
                .logFlow("Main Nav Screens") { items ->
                    items.map { it.destination.logTypeName() }.toString()
                },
            startDestinationFlow,
            offlineCapableDestinationsFlow.filterNotNull(),
        ) { isConnected, navigationItems, enabledItems, startDestination, offlineCapableDestinations ->
            MainNavState.Data(
                mainNavItems = navigationItems,
                mainNavScreens = enabledItems.map { it.screen }.toSet().toImmutableSet(),
                mainNavDestinations = enabledItems.map { it.destination }.toImmutableSet(),
                initialDestination = startDestination.destination,
                isConnected = isConnected,
                isCustomisedArrangement = startDestination.isCustomisedArrangement,
                offlineCapableDestinations = offlineCapableDestinations,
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
                savedItemIds = preference?.orderedVisibleItemIds,
                isCustomisationEnabled = isCustomisationEnabled,
            )
        }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    /**
     * The sections that work without a connection, including the sections that are not in the
     * navigation bar, because the user can open those from the Menu.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val offlineCapableDestinationsFlow: StateFlow<ImmutableSet<KClass<out MainNavItemNavKey>>?> =
        filteredMainNavItemsFlow
            .filter { it.isNotEmpty() }
            .flatMapLatest { items ->
                combine(
                    items.map { item ->
                        isAvailableOffline(item).map { isAvailable ->
                            item.destination::class.takeIf { isAvailable }
                        }
                    }
                ) { destinations -> destinations.filterNotNull().toImmutableSet() }
            }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    /**
     * The start destination and whether it comes from a customised navigation bar. The flow reads
     * the first value of [getConnectivityStateOrDefault], not [isConnected], because [isConnected]
     * is true before the connectivity is known. Without a connection, a start destination that
     * does not work offline is replaced by the first bar destination that works offline, so that
     * the app opens a usable section directly.
     */
    private val startDestinationFlow: Flow<StartDestination> = combine(
        mainNavigationBarFlow.filterNotNull(),
        monitorStartScreenPreferenceDestinationUseCase()
            .map {
                screenPreferenceDestinationMapper(it) ?: defaultStartScreen
            }.take(1)
            .logFlow("Start Screen Preference Destination") { it.logTypeName() },
        getConnectivityStateOrDefault().take(1),
        offlineCapableDestinationsFlow.filterNotNull(),
    ) { bar, startScreenPreferenceDestination, isConnected, offlineCapableDestinations ->
        val preferredDestination = bar.startDestination ?: startScreenPreferenceDestination
        val isUsable = isConnected || preferredDestination::class in offlineCapableDestinations
        StartDestination(
            destination = if (isUsable) {
                preferredDestination
            } else {
                firstOfflineCapableDestination(
                    barDestinations = bar.items.map { it.destination },
                    offlineCapableDestinations = offlineCapableDestinations,
                )
            },
            isCustomisedArrangement = bar.isCustomised,
        )
    }.logFlow("Start Destination") { it.destination.logTypeName() }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun getNavigationItems(): Flow<ImmutableList<NavigationItem>> {
        return mainNavigationBarFlow.filterNotNull().flatMapLatest { bar ->
            val badgeFlowPair: List<Pair<Flow<MainNavItemBadge?>, MainNavItem>> =
                bar.items.map { (it.badge ?: flowOf(null)) to it }
            val navigationItemFlows = badgeFlowPair.map { (badgeFlow, mainNavItem) ->
                combine(
                    isConnected,
                    isAvailableOffline(mainNavItem),
                    // A badge can need a long time to load. The navigation must not wait for it,
                    // because the whole home screen stays blank until all the items are ready.
                    badgeFlow.onStart { emit(null) }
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

    private fun isAvailableOffline(mainNavItem: MainNavItem): Flow<Boolean> =
        monitorIsAvailableOfflineUseCase(
            availableOffline = mainNavItem.availableOffline,
            offlineFeature = mainNavItem.offlineFeature,
        )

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

    private data class StartDestination(
        val destination: MainNavItemNavKey,
        val isCustomisedArrangement: Boolean,
    )
}
