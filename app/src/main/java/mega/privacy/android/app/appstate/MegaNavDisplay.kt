package mega.privacy.android.app.appstate

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.contains
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.DialogSceneStrategy
import androidx.navigation3.ui.NavDisplay
import de.palm.composestateevents.NavigationEventEffect
import mega.privacy.android.analytics.decorator.rememberAnalyticNavEntryDecorator
import mega.privacy.android.app.appstate.content.model.NavigationGraphState
import mega.privacy.android.app.appstate.content.navigation.PendingBackStack
import mega.privacy.android.app.appstate.content.navigation.PendingBackStackNavigationHandler
import mega.privacy.android.app.appstate.global.event.QueueEventViewModel
import mega.privacy.android.app.presentation.login.LoginViewModel
import mega.privacy.android.app.presentation.login.loginEntryProvider
import mega.privacy.android.app.presentation.logout.LogoutConfirmationDialog
import mega.privacy.android.feature.passcode.presentation.navigation.passcodeView
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.bottomsheet.BottomSheetMetadata
import mega.privacy.android.navigation.contract.bottomsheet.BottomSheetSceneStrategy
import mega.privacy.android.navigation.contract.queue.NavigationQueueEvent
import mega.privacy.android.navigation.contract.queue.QueueEvent
import mega.privacy.android.navigation.contract.queue.dialog.AppDialogEvent
import mega.privacy.android.navigation.contract.retain.rememberRetainedValuesStoreNavEntryDecorator
import mega.privacy.android.navigation.contract.shared.rememberSharedViewModelStoreNavEntryDecorator
import mega.privacy.android.navigation.contract.suppression.OverlaySuppressionState
import mega.privacy.android.navigation.contract.suppression.rememberOverlaySuppressionNavEntryDecorator
import mega.privacy.android.navigation.contract.transition.fadeTransition
import mega.privacy.android.navigation.contract.transparent.OverContentSceneStrategy
import mega.privacy.android.navigation.contract.transparent.TransparentSceneStrategy

/**
 * Mega nav display
 *
 * @param backStack
 * @param navigationHandler
 * @param graphstate
 * @param transferHandler
 * @param loginViewModel
 * @param emitNavigationEvent
 * @param onFinish
 */
@Composable
internal fun MegaNavDisplay(
    backStack: PendingBackStack<NavKey>,
    navigationHandler: PendingBackStackNavigationHandler,
    graphstate: NavigationGraphState.Data,
    transferHandler: TransferHandler,
    loginViewModel: LoginViewModel,
    emitNavigationEvent: suspend (QueueEvent) -> Unit,
    onFinish: () -> Unit,
    entryDecorators: List<NavEntryDecorator<NavKey>> = listOf(
        rememberSaveableStateHolderNavEntryDecorator(),
        rememberSharedViewModelStoreNavEntryDecorator(),
        rememberRetainedValuesStoreNavEntryDecorator(),
        rememberAnalyticNavEntryDecorator(),
    ),
) {
    val transparentStrategy = remember { TransparentSceneStrategy<NavKey>() }
    val overContentStrategy = remember { OverContentSceneStrategy<NavKey>() }

    val suppressionState = remember { OverlaySuppressionState() }
    val deferredEvents = remember { mutableStateListOf<QueueEvent>() }
    val suppressionType by suppressionState.isSuppressing.collectAsStateWithLifecycle()

    val dialogStrategy = remember { DialogSceneStrategy<NavKey>() }
    val bottomSheetStrategy = remember { BottomSheetSceneStrategy<NavKey>() }
    val navigationEventViewModel = hiltViewModel<QueueEventViewModel>()
    val navigationEvents by navigationEventViewModel.navigationEvents.collectAsStateWithLifecycle()

    val navEntryProvider = entryProvider {
        graphstate.featureDestinations
            .forEach { destination ->
                destination.navigationGraph(
                    this,
                    navigationHandler,
                    transferHandler
                )
            }

        graphstate.appDialogDestinations.forEach { destination ->
            destination.navigationGraph(
                this,
                navigationHandler,
                navigationEventViewModel::eventHandled
            )
        }

        loginEntryProvider(
            navigationHandler = navigationHandler,
            loginViewModel = loginViewModel,
            onFinish = onFinish
        )

        passcodeView(
            logoutConfirmationDialog = { onDismissed ->
                LogoutConfirmationDialog(onDismissed = onDismissed)
            },
        )
    }
    val isOverlay: (NavKey) -> Boolean = { key -> navEntryProvider(key).metadata.isOverlay() }

    NavDisplay(
        backStack = backStack,
        onBack = { navigationHandler.back() },
        sceneStrategies = listOf(
            transparentStrategy,
            overContentStrategy,
            dialogStrategy,
            bottomSheetStrategy,
        ),
        entryDecorators = entryDecorators + listOf(
            rememberOverlaySuppressionNavEntryDecorator(
                suppressionState
            ),
        ),
        entryProvider = navEntryProvider,
        transitionSpec = { fadeTransition },
        popTransitionSpec = { fadeTransition },
        predictivePopTransitionSpec = { fadeTransition }
    )


    NavigationEventEffect(
        event = navigationEvents,
        onConsumed = navigationEventViewModel::eventDisplayed
    ) { queueEvent: QueueEvent ->

        if (suppressionType.suppressesEvent(queueEvent)) {
            if (queueEvent !in deferredEvents) {
                deferredEvents.add(queueEvent)
            }
            if (queueEvent is AppDialogEvent) {
                navigationEventViewModel.eventHandled()
            }
        } else {
            when (queueEvent) {
                is NavigationQueueEvent -> {
                    removeOverlaysBelowScreen(
                        backStack = backStack,
                        incomingKeys = queueEvent.keys,
                        isOverlay = isOverlay,
                        remove = navigationHandler::remove,
                    )
                    navigationHandler.navigate(
                        queueEvent.keys,
                        queueEvent.navOptions
                    )
                }

                is AppDialogEvent -> {
                    navigationHandler.displayDialog(queueEvent.dialogDestination)
                }
            }
        }
    }

    LaunchedEffect(suppressionType) {
        if (deferredEvents.isNotEmpty()) {
            val events = deferredEvents.toList()
            deferredEvents.clear()
            events.forEach { event ->
                if (suppressionType.suppressesEvent(event).not()) {
                    emitNavigationEvent(event)
                } else if (event !in deferredEvents) {
                    deferredEvents.add(event)
                }
            }
        }
    }
}

/**
 * Removes the overlays (dialogs and bottom sheets) at the top of [backStack] when [incomingKeys]
 * opens a screen, because Navigation 3 can crash when it restores an overlay on back.
 */
internal fun removeOverlaysBelowScreen(
    backStack: List<NavKey>,
    incomingKeys: List<NavKey>,
    isOverlay: (NavKey) -> Boolean,
    remove: (NavKey) -> Unit,
) {
    if (incomingKeys.all(isOverlay)) return
    backStack.takeLastWhile(isOverlay).forEach(remove)
}

private fun Map<String, Any>.isOverlay(): Boolean =
    DialogSceneStrategy.Companion.DialogKey in this || this[BottomSheetMetadata.KEY] == true
