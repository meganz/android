package mega.privacy.android.app.appstate

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import mega.privacy.android.app.mediaplayer.miniplayer.MiniAudioPlayerHost
import mega.privacy.android.app.presentation.login.LoginViewModel
import mega.privacy.android.app.presentation.login.loginEntryProvider
import mega.privacy.android.app.presentation.logout.LogoutConfirmationDialog
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.feature.passcode.presentation.navigation.passcodeView
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.bottomsheet.BottomSheetMetadata
import mega.privacy.android.navigation.contract.bottomsheet.BottomSheetSceneStrategy
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagGate
import mega.privacy.android.navigation.contract.metadata.hasMiniAudioPlayer
import mega.privacy.android.navigation.contract.queue.NavigationQueueEvent
import mega.privacy.android.navigation.contract.queue.QueueEvent
import mega.privacy.android.navigation.contract.queue.dialog.AppDialogEvent
import mega.privacy.android.navigation.contract.retain.rememberRetainedValuesStoreNavEntryDecorator
import mega.privacy.android.navigation.contract.shared.rememberSharedViewModelStoreNavEntryDecorator
import mega.privacy.android.navigation.contract.state.LocalSelectionModeController
import mega.privacy.android.navigation.contract.state.SelectionModeController
import mega.privacy.android.navigation.contract.suppression.OverlaySuppressionState
import mega.privacy.android.navigation.contract.suppression.rememberOverlaySuppressionNavEntryDecorator
import mega.privacy.android.navigation.contract.transition.fadeTransition
import mega.privacy.android.navigation.contract.transparent.OverContentSceneStrategy
import mega.privacy.android.navigation.contract.transparent.TransparentMetadata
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
 * @param miniAudioPlayer the mini audio player placed below a destination that has the
 * `withMiniAudioPlayer` metadata. It reports whether it is on screen through its callback.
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
    miniAudioPlayer: @Composable (
        modifier: Modifier,
        onVisibilityChanged: (isOnScreen: Boolean) -> Unit,
    ) -> Unit =
        { modifier, onVisibilityChanged ->
            MiniAudioPlayerHost(
                modifier = modifier,
                onVisibilityChanged = onVisibilityChanged,
                applyNavigationBarsPadding = true,
            )
        },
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

    val selectingDestinations = remember { mutableStateSetOf<Any>() }
    val selectionModeDecorator = remember(selectingDestinations) {
        SelectionModeNavEntryDecorator<NavKey>(selectingDestinations)
    }

    MiniAudioPlayerShell(
        // Skip the entries on top of the back stack that leave the screen below visible, because
        // the mini audio player belongs to the first screen below them.
        miniAudioPlayerOwner = {
            backStack.asReversed().asSequence()
                .map { navEntryProvider(it) }
                .firstOrNull { !it.metadata.leavesScreenBelowVisible() }
                ?.takeIf { it.hasMiniAudioPlayer() }
                ?.contentKey
        },
        isInSelectionMode = { contentKey -> contentKey in selectingDestinations },
        miniAudioPlayer = miniAudioPlayer,
    ) { modifier ->
        NavDisplay(
            modifier = modifier,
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
                selectionModeDecorator,
            ),
            entryProvider = navEntryProvider,
            transitionSpec = { fadeTransition },
            popTransitionSpec = { fadeTransition },
            predictivePopTransitionSpec = { fadeTransition }
        )
    }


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

/**
 * Places [content] with the mini audio player below it.
 *
 * The visibility of the mini audio player is held here, so that a change to it does not rebuild
 * the navigation graph of [MegaNavDisplay]. For the same reason, [miniAudioPlayerOwner] is called
 * only while the feature flag is enabled.
 *
 * @param miniAudioPlayerOwner returns the content key of the destination that the mini audio
 * player belongs to, or null when the destination on screen does not have the
 * `withMiniAudioPlayer()` metadata.
 * @param isInSelectionMode whether the destination with this content key is in selection mode.
 */
@Composable
private fun MiniAudioPlayerShell(
    miniAudioPlayerOwner: () -> Any?,
    isInSelectionMode: (contentKey: Any) -> Boolean,
    miniAudioPlayer: @Composable (
        modifier: Modifier,
        onVisibilityChanged: (isOnScreen: Boolean) -> Unit,
    ) -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    var isMiniAudioPlayerOnScreen by remember { mutableStateOf(false) }
    var placedOwner by remember { mutableStateOf<Any?>(null) }
    val isMiniAudioPlayerPlaced = placedOwner?.let { !isInSelectionMode(it) } == true

    Column(modifier = Modifier.fillMaxSize()) {
        content(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(
                    // While the mini audio player is on screen, it applies the navigation bar
                    // inset, so the screen must not apply the inset again.
                    if (isMiniAudioPlayerOnScreen && isMiniAudioPlayerPlaced) {
                        Modifier.consumeWindowInsets(
                            WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
                        )
                    } else {
                        Modifier
                    }
                )
        )

        // `FeatureFlagGate` stays in the composition so that the flag is read once, not each
        // time the mini audio player is shown again.
        FeatureFlagGate(feature = ApiFeatures.MiniAudioPlayerOnAllScreens) {
            val owner = miniAudioPlayerOwner()
            // The owner is resolved only inside the flag gate, so it is mirrored here for the
            // inset decision above.
            SideEffect { placedOwner = owner }
            if (owner != null && !isInSelectionMode(owner)) {
                miniAudioPlayer(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                        ),
                ) { isMiniAudioPlayerOnScreen = it }
                DisposableEffect(Unit) {
                    onDispose { isMiniAudioPlayerOnScreen = false }
                }
            }
        }
    }
}

/**
 * Gives each destination its own [SelectionModeController], so that the selection mode that one
 * destination reports cannot replace the selection mode of another destination.
 *
 * A destination stays in [selectingDestinations] while another destination covers it, because
 * the destination keeps its selection until the back stack returns to it.
 */
private class SelectionModeNavEntryDecorator<T : Any>(
    selectingDestinations: MutableSet<Any>,
) : NavEntryDecorator<T>(
    onPop = { contentKey -> selectingDestinations.remove(contentKey) },
    decorate = { entry ->
        val contentKey = entry.contentKey
        val isSelectionModeActive = contentKey in selectingDestinations
        var isLeavingComposition by remember(contentKey) { mutableStateOf(false) }
        val controller = remember(contentKey, isSelectionModeActive) {
            SelectionModeController(
                isSelectionModeActive = isSelectionModeActive,
                onSelectionModeChanged = { isInSelectionMode ->
                    if (isInSelectionMode) {
                        selectingDestinations.add(contentKey)
                    } else if (!isLeavingComposition) {
                        selectingDestinations.remove(contentKey)
                    }
                },
            )
        }
        CompositionLocalProvider(LocalSelectionModeController provides controller) {
            entry.Content()
        }
        // This effect is disposed before the effects of the content, so the report that
        // `ReportSelectionMode` sends when it leaves the composition is ignored.
        DisposableEffect(contentKey) {
            onDispose { isLeavingComposition = true }
        }
    },
)

private fun Map<String, Any>.leavesScreenBelowVisible(): Boolean =
    isOverlay() || this[TransparentMetadata.KEY] == true

private fun Map<String, Any>.isOverlay(): Boolean =
    DialogSceneStrategy.Companion.DialogKey in this || this[BottomSheetMetadata.KEY] == true
