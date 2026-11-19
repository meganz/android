package mega.privacy.android.app.appstate.content.navigation.view

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.extensions.LaunchedOnceEffect
import mega.privacy.android.analytics.Analytics
import mega.android.core.ui.extensions.LaunchedOncePerAppEffect
import mega.privacy.android.app.mediaplayer.miniplayer.MiniAudioPlayerHost
import mega.privacy.android.navigation.contract.retain.rememberRetainedValuesStoreNavEntryDecorator
import mega.privacy.mobile.analytics.event.CustomNavigationActiveEvent
import mega.privacy.android.analytics.decorator.rememberAnalyticNavEntryDecorator
import mega.privacy.android.app.appstate.content.navigation.MainNavigationStateViewModel
import mega.privacy.android.app.appstate.content.navigation.TopLevelBackStackNavigationHandler
import mega.privacy.android.app.appstate.content.navigation.model.MainNavState
import mega.privacy.android.app.appstate.content.navigation.OfflineNavigation
import mega.privacy.android.app.appstate.content.navigation.offlineNavigation
import mega.privacy.android.app.appstate.content.navigation.rememberTopLevelBackStack
import mega.privacy.android.app.appstate.content.navigation.rememberTopLevelNavEntries
import mega.privacy.android.core.sharedcomponents.requeststatus.RequestStatusProgressContainer
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import mega.privacy.android.navigation.contract.shared.LocalSharedViewModelStoreOwner
import mega.privacy.android.navigation.contract.state.LocalNavigationRailVisible
import mega.privacy.android.navigation.contract.state.LocalSelectionModeController
import mega.privacy.android.navigation.contract.state.SelectionModeController
import mega.privacy.android.navigation.contract.transition.fadeTransition
import mega.privacy.android.navigation.destination.CustomiseNavigationNavKey
import mega.privacy.android.navigation.destination.HomeScreensNavKey
import mega.privacy.android.shared.ads.NewAdsContainer
import mega.privacy.android.shared.original.core.ui.theme.extensions.conditional
import mega.privacy.mobile.navigation.snowflake.MainNavigationScaffold
import kotlin.reflect.KClass
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreens(
    transferHandler: TransferHandler,
    outerNavigationHandler: NavigationHandler,
    key: HomeScreensNavKey,
    modifier: Modifier = Modifier,
) {
    val viewModel = hiltViewModel<MainNavigationStateViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var isNetworkChangeHandled by rememberSaveable { mutableStateOf(false) }
    var isSelectionMode by remember { mutableStateOf(false) }

    val snackbarHostState = LocalSnackBarHostState.current

    when (val currentState = state) {
        MainNavState.Loading -> {
            // add shimmer effect later
        }

        is MainNavState.Data -> {
            if (currentState.isCustomisedArrangement) {
                LaunchedOncePerAppEffect(CUSTOM_NAVIGATION_ACTIVE_EFFECT_KEY) {
                    Analytics.tracker.trackEvent(CustomNavigationActiveEvent)
                }
            }
            var hasSetStackFromKey by rememberSaveable(key) { mutableStateOf(false) }
            val homeScreenStacks =
                rememberTopLevelBackStack(currentState.initialDestination)

            if (hasSetStackFromKey.not()) {
                key.root?.let {
                    homeScreenStacks.switchTopLevel(it)
                    key.destinations?.let { destinations -> homeScreenStacks.addAll(destinations) }
                }
                hasSetStackFromKey = true
            }

            // The effect is keyed on `isConnected` only, so `currentState` in the effect can be
            // stale after the delay. The effect must therefore read `latestState`.
            val latestState by rememberUpdatedState(currentState)

            LaunchedEffect(currentState.isConnected) {
                if (!currentState.isConnected) {
                    delay(1.seconds)
                    if (!isNetworkChangeHandled) {
                        val topLevelKey = homeScreenStacks.topLevelKey
                        val navigation = offlineNavigation(
                            topLevelKey = topLevelKey,
                            currentStack = homeScreenStacks.topLevelBackStacks[topLevelKey].orEmpty(),
                            barDestinations = latestState.mainNavItems.map { it.destination },
                            offlineCapableDestinations = latestState.offlineCapableDestinations,
                        )
                        when (navigation) {
                            OfflineNavigation.Stay -> Unit
                            is OfflineNavigation.SwitchTopLevel ->
                                homeScreenStacks.switchTopLevel(navigation.destination)

                            is OfflineNavigation.TrimStack ->
                                homeScreenStacks.replaceStack(*navigation.keys.toTypedArray())
                        }
                        isSelectionMode = false
                        isNetworkChangeHandled = true
                    }
                } else {
                    isNetworkChangeHandled = false
                }
            }

            val innerNavigationHandler = remember {
                TopLevelBackStackNavigationHandler(
                    backStack = homeScreenStacks,
                    navigationResultManager = viewModel.navigationResultManager
                )
            }
            val topLevelDestinationClasses = remember(currentState.mainNavItems) {
                currentState.mainNavItems.map { it.destination::class }.toSet()
            }
            DisposableEffect(key, innerNavigationHandler) {
                val attachment = outerNavigationHandler.attachNestedNavigation(key) { destinations ->
                    navigateInHomeScreens(
                        destinations = destinations,
                        barDestinations = latestState.mainNavItems.map { it.destination },
                        enabledDestinations = latestState.mainNavDestinations,
                        selectTab = homeScreenStacks::switchTopLevel,
                        navigate = innerNavigationHandler::navigate,
                    )
                }
                onDispose { attachment.close() }
            }
            NewAdsContainer(
                modifier = modifier.fillMaxSize(),
                onNavigate = outerNavigationHandler::navigate,
            ) { modifier ->
                MainNavigationScaffold(
                    modifier = modifier
                        .fillMaxWidth()
                        .weight(1f),
                    mainNavItems = currentState.mainNavItems,
                    onDestinationClick = { destination ->
                        snackbarHostState?.currentSnackbarData?.dismiss()
                        if (destination == homeScreenStacks.topLevelKey) {
                            homeScreenStacks.replaceStack()
                        } else {
                            homeScreenStacks.switchTopLevel(destination)
                        }
                    },
                    isSelected = { destination ->
                        homeScreenStacks.topLevelKey::class == destination::class
                    },
                    navContent = { navigationUiController ->
                        val homeScreensOwner = LocalViewModelStoreOwner.current
                        LaunchedEffect(isSelectionMode) {
                            navigationUiController.showNavigation(!isSelectionMode)
                        }
                        Column(Modifier.fillMaxSize()) {
                            val selectionModeController = remember(isSelectionMode) {
                                SelectionModeController(
                                    isSelectionModeActive = isSelectionMode,
                                    onSelectionModeChanged = {
                                        isSelectionMode = it
                                    },
                                )
                            }
                            CompositionLocalProvider(
                                LocalSelectionModeController provides selectionModeController,
                                LocalSharedViewModelStoreOwner provides homeScreensOwner,
                            ) {
                                NavDisplay(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    entries = rememberTopLevelNavEntries(
                                        backStack = homeScreenStacks,
                                        entryDecorators = {
                                            listOf(
                                                rememberSaveableStateHolderNavEntryDecorator(),
                                                rememberViewModelStoreNavEntryDecorator(),
                                                rememberRetainedValuesStoreNavEntryDecorator(),
                                                rememberAnalyticNavEntryDecorator()
                                            )
                                        },
                                        entryProvider = entryProvider({
                                            fallback(
                                                unknownKey = it,
                                                topLevelDestinationClasses = topLevelDestinationClasses,
                                                outerNavigationHandler = outerNavigationHandler,
                                                innerNavigationHandler = innerNavigationHandler
                                            )
                                        }) {
                                            currentState.mainNavScreens.forEach { screenProvider ->
                                                screenProvider(
                                                    innerNavigationHandler,
                                                    navigationUiController,
                                                    transferHandler
                                                )
                                            }
                                        },
                                    ),
                                    onBack = { homeScreenStacks.removeLast() },
                                    transitionSpec = { fadeTransition },
                                    popTransitionSpec = { fadeTransition },
                                    predictivePopTransitionSpec = { fadeTransition }
                                )
                                var isMiniPlayerVisible by remember { mutableStateOf(false) }
                                Box(
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    if (!isSelectionMode) {
                                        MiniAudioPlayerHost(
                                            modifier = Modifier
                                                .fillMaxWidth(),
                                            onVisibilityChanged = { isVisible ->
                                                isMiniPlayerVisible = isVisible
                                            }
                                        )
                                    }
                                    RequestStatusProgressContainer(
                                        viewModel = hiltViewModel(LocalActivity.current as ComponentActivity),
                                        modifier = Modifier
                                            .conditional(
                                                (!isMiniPlayerVisible || isSelectionMode) &&
                                                        LocalNavigationRailVisible.current
                                            ) {
                                                navigationBarsPadding()
                                            }
                                    )
                                }
                                CustomiseNavigationTooltipAnchor(
                                    isOnStartDestination = homeScreenStacks.topLevelKey ==
                                            currentState.initialDestination &&
                                            homeScreenStacks.backStack.size == 1,
                                    onExplore = {
                                        outerNavigationHandler.navigate(CustomiseNavigationNavKey())
                                    },
                                )
                            }
                        }
                    },
                )
            }
        }
    }
}

@Serializable
private class FallbackKey : NavKey

/**
 * Handles keys the main navigation graph has no entry for by forwarding them to the outer
 * navigation graph, e.g. a destination of a disabled main nav item whose screen is registered
 * as a feature destination. Destinations of the current navigation bar items are never
 * forwarded, as the outer graph has no entries for them. [navigateInHomeScreens] accepts only
 * destinations of enabled items, which the main navigation graph has entries for, so this
 * function never forwards a key that the outer navigation graph gave to the home screens back
 * to the outer navigation graph.
 */
private fun fallback(
    unknownKey: NavKey,
    topLevelDestinationClasses: Set<KClass<out NavKey>>,
    outerNavigationHandler: NavigationHandler,
    innerNavigationHandler: NavigationHandler,
) = NavEntry<NavKey>(
    key = FallbackKey(),
) {
    LaunchedOnceEffect {
        if (unknownKey::class !in topLevelDestinationClasses) {
            outerNavigationHandler.navigate(unknownKey)
        }
        innerNavigationHandler.back()
    }
}

/**
 * Shows [destinations] that the outer navigation graph gives to the home screens, and returns
 * whether they are shown.
 *
 * Only a single destination that equals the destination of an enabled main nav item is shown,
 * because the main navigation graph has entries only for those. A destination of a bar item
 * selects its tab. Any other enabled destination is added to the selected tab, so that it shows
 * with the navigation bar, and the inner navigation handler does not add it again when it is
 * already on top.
 *
 * @param destinations the destinations the outer navigation graph would add
 * @param barDestinations the destinations of the items in the navigation bar
 * @param enabledDestinations the destinations of all enabled items
 * @param selectTab selects the tab of a bar item
 * @param navigate adds a destination to the selected tab
 */
internal fun navigateInHomeScreens(
    destinations: List<NavKey>,
    barDestinations: Collection<MainNavItemNavKey>,
    enabledDestinations: Collection<MainNavItemNavKey>,
    selectTab: (MainNavItemNavKey) -> Unit,
    navigate: (NavKey) -> Unit,
): Boolean {
    val destination = destinations.singleOrNull() as? MainNavItemNavKey ?: return false
    when (destination) {
        in barDestinations -> selectTab(destination)
        in enabledDestinations -> navigate(destination)
        else -> return false
    }
    return true
}

private const val CUSTOM_NAVIGATION_ACTIVE_EFFECT_KEY = "custom_navigation_active"
