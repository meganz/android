package mega.privacy.android.app.appstate.content.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.retain.retainRetainedValuesStoreRegistry
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.DialogSceneStrategy
import androidx.navigation3.ui.NavDisplay
import de.palm.composestateevents.EventEffect
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.snackbar.SnackbarLifetimeController
import mega.privacy.android.app.appstate.content.transfer.AppTransferViewModel
import mega.privacy.android.app.appstate.global.call.ProvideAppShellLocals
import mega.privacy.android.app.appstate.global.quota.TransferOverQuotaWarningEffect
import mega.privacy.android.app.appstate.global.snackbar.SnackbarEventsViewModel
import mega.privacy.android.app.appstate.global.util.show
import mega.privacy.android.app.presentation.transfers.starttransfer.view.StartTransferComponent
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.bottomsheet.BottomSheetSceneStrategy
import mega.privacy.android.navigation.contract.dialog.AppDialogDestinations
import mega.privacy.android.navigation.contract.retain.rememberRetainedValuesStoreNavEntryDecorator
import mega.privacy.android.navigation.contract.shared.rememberSharedViewModelStoreNavEntryDecorator
import mega.privacy.android.navigation.contract.transition.fadeTransition
import kotlin.reflect.KClass

/**
 * Shared scaffolding for activities that host their own back stack outside the
 * [mega.privacy.android.app.appstate.MegaActivity] single-activity shell. Wraps the body in
 * [container], builds a persisted [NavigationHandler] via [rememberLegacyActivityNavigation],
 * sets up snackbar/transfer/dialog/bottom-sheet plumbing, provides the app-shell locals through
 * [ProvideAppShellLocals] like the single-activity shell does, and renders a [NavDisplay] that
 * registers [featureDestinations] (minus [excludeOwnDestination]) and [appDialogDestinations]
 * alongside the activity's own entries from [entryContent].
 *
 * @param container wraps the scaffold body. Typically a `MegaAppContainer` or a custom container
 * stack.
 * @param initialKey root destination used as the back stack root.
 * @param navigationResultManager shared result bus used by [NavigationHandler].
 * @param featureDestinations feature graphs to register alongside the activity's own entries.
 * @param appDialogDestinations app-level dialog graphs to register. Every host needs them: any
 * graph it registers may navigate to a
 * [mega.privacy.android.navigation.contract.dialog.DialogNavKey], and an unregistered key makes
 * [NavDisplay] throw `Unknown screen`.
 * @param onEmptyBackStack invoked when a back op would leave the back stack empty.
 * @param excludeOwnDestination feature destination class whose `navigationGraph` should NOT be
 * registered — the activity provides its own entry in [entryContent].
 * @param showTopBanner whether the return-to-call banner is offered to the hosted destinations.
 * False for the immersive viewers, which never had a return-to-call affordance.
 * @param overlayContent composed inside the [LocalSnackBarHostState] provider, after (i.e. on
 * top of) the `NavDisplay`. Use it for activity-level side-effects that need the snackbar host,
 * or to render UI that should overlay the navigation content (e.g. a snackbar host).
 * @param transitionSpec transition used for forward navigation. Defaults to [fadeTransition].
 * @param popTransitionSpec transition used for back/pop navigation. Defaults to [fadeTransition].
 * @param entryContent block that registers the activity's own `entry<...>` blocks; receives
 * the shared [NavigationHandler] and [TransferHandler].
 */
@Composable
fun LegacyActivityScaffold(
    container: @Composable (content: @Composable () -> Unit) -> Unit,
    initialKey: NavKey,
    navigationResultManager: NavigationResultManager,
    appDialogDestinations: Set<AppDialogDestinations>,
    featureDestinations: Set<FeatureDestination> = emptySet(),
    onEmptyBackStack: () -> Unit = {},
    excludeOwnDestination: KClass<out FeatureDestination>? = null,
    showTopBanner: Boolean = true,
    overlayContent: @Composable (handler: NavigationHandler) -> Unit = {},
    transitionSpec: AnimatedContentTransitionScope<*>.() -> ContentTransform = { fadeTransition },
    popTransitionSpec: AnimatedContentTransitionScope<*>.() -> ContentTransform = { fadeTransition },
    entryContent: EntryProviderScope<NavKey>.(NavigationHandler, TransferHandler) -> Unit,
) = LegacyActivityScaffold(
    container = container,
    initialKeys = listOf(initialKey),
    navigationResultManager = navigationResultManager,
    appDialogDestinations = appDialogDestinations,
    featureDestinations = featureDestinations,
    onEmptyBackStack = onEmptyBackStack,
    excludeOwnDestination = excludeOwnDestination,
    showTopBanner = showTopBanner,
    overlayContent = overlayContent,
    transitionSpec = transitionSpec,
    popTransitionSpec = popTransitionSpec,
    entryContent = entryContent,
)

/**
 * [LegacyActivityScaffold] whose back stack starts with [initialKeys], from the bottom to the
 * top, so that back from the last key opens the key below it instead of finishing the activity.
 * The other parameters are the same as in the single-key [LegacyActivityScaffold].
 *
 * @param initialKeys keys of the initial back stack. It must not be empty. A back stack restored
 * from `savedInstanceState` keeps the keys it had when it was saved.
 */
@Composable
fun LegacyActivityScaffold(
    container: @Composable (content: @Composable () -> Unit) -> Unit,
    initialKeys: List<NavKey>,
    navigationResultManager: NavigationResultManager,
    appDialogDestinations: Set<AppDialogDestinations>,
    featureDestinations: Set<FeatureDestination> = emptySet(),
    onEmptyBackStack: () -> Unit = {},
    excludeOwnDestination: KClass<out FeatureDestination>? = null,
    showTopBanner: Boolean = true,
    overlayContent: @Composable (handler: NavigationHandler) -> Unit = {},
    transitionSpec: AnimatedContentTransitionScope<*>.() -> ContentTransform = { fadeTransition },
    popTransitionSpec: AnimatedContentTransitionScope<*>.() -> ContentTransform = { fadeTransition },
    entryContent: EntryProviderScope<NavKey>.(NavigationHandler, TransferHandler) -> Unit,
) {
    // [container] removes the whole body from composition while the passcode lock is up, so the
    // registry is created outside it for the entries' retained values to outlive the lock.
    val retainedValuesStoreRegistry = retainRetainedValuesStoreRegistry()
    container {
        val (backStack, baseNavigationHandler) = rememberLegacyActivityNavigation(
            initialKeys = initialKeys,
            navigationResultManager = navigationResultManager,
            onEmptyBackStack = onEmptyBackStack,
        )
        val snackbarHostState = remember { SnackbarHostState() }
        // The host is shared across all destinations, so an unclosed snackbar stays alive and gets
        // re-rendered when its destination is reopened. Dismiss it on back to prevent that.
        val navigationHandler = remember(baseNavigationHandler, snackbarHostState) {
            object : NavigationHandler by baseNavigationHandler {
                override fun back() {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    baseNavigationHandler.back()
                }
            }
        }
        // Activity-scoped (composed at the scaffold root, outside any NavDisplay entry) so
        // transfer events outlive individual destinations.
        val appTransferViewModel = hiltViewModel<AppTransferViewModel>()
        val transferState by appTransferViewModel.state.collectAsStateWithLifecycle()
        val transferHandler = remember(appTransferViewModel) {
            object : TransferHandler {
                override fun setTransferEvent(event: TransferTriggerEvent) {
                    appTransferViewModel.setTransferEvent(event)
                }
            }
        }
        val dialogStrategy = remember { DialogSceneStrategy<NavKey>() }
        val bottomSheetStrategy = remember { BottomSheetSceneStrategy<NavKey>() }

        CompositionLocalProvider(LocalSnackBarHostState provides snackbarHostState) {
            ProvideAppShellLocals(showTopBanner = showTopBanner) {
                SnackbarLifetimeController()

                // The global snackbar queue is consumed by the foreground activity; without
                // this, messages queued here would stay pending until MegaActivity returns.
                val snackbarEventsViewModel = hiltViewModel<SnackbarEventsViewModel>()
                val snackbarEventsState by snackbarEventsViewModel.snackbarEventState.collectAsStateWithLifecycle()
                EventEffect(
                    event = snackbarEventsState,
                    onConsumed = snackbarEventsViewModel::consumeEvent,
                    action = { snackbarHostState.show(it.attributes) },
                )

                NavDisplay(
                    // Mirrors [mega.privacy.android.app.appstate.MegaActivity], so test tags set by
                    // destinations hosted here are matchable as resource ids by UiAutomator instead of
                    // forcing instrumented tests onto user-visible text.
                    modifier = Modifier.semantics { testTagsAsResourceId = true },
                    backStack = backStack,
                    onBack = { navigationHandler.back() },
                    sceneStrategies = listOf(dialogStrategy, bottomSheetStrategy),
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberSharedViewModelStoreNavEntryDecorator(),
                        rememberRetainedValuesStoreNavEntryDecorator(retainedValuesStoreRegistry),
                    ),
                    transitionSpec = transitionSpec,
                    popTransitionSpec = popTransitionSpec,
                    predictivePopTransitionSpec = { popTransitionSpec() },
                    entryProvider = entryProvider {
                        entryContent(navigationHandler, transferHandler)
                        featureDestinations
                            .filterNot { destination ->
                                excludeOwnDestination?.isInstance(destination) == true
                            }
                            .forEach { destination ->
                                destination.navigationGraph(
                                    this,
                                    navigationHandler,
                                    transferHandler,
                                )
                            }
                        appDialogDestinations.forEach { destination ->
                            destination.navigationGraph(
                                this,
                                navigationHandler,
                                {},
                            )
                        }
                    },
                )
                StartTransferComponent(
                    event = transferState.transferEvent,
                    onConsumeEvent = appTransferViewModel::consumedTransferEvent,
                )
                TransferOverQuotaWarningEffect(navigationHandler)
                overlayContent(navigationHandler)
            }
        }
    }
}
