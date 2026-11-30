package mega.privacy.android.app.appstate

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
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
import mega.privacy.android.navigation.contract.transition.fadeTransitionDuration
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
 * @param miniAudioPlayer the mini audio player placed over the bottom of a destination that has the
 * `withMiniAudioPlayer` metadata. It reports whether it is on screen through its callback.
 * @param requestStatusProgress the request status progress bar, placed at the bottom of the
 * screen, or at the top edge of the mini audio player while the mini audio player is on screen.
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
    requestStatusProgress: @Composable (modifier: Modifier) -> Unit = {},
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
    val miniAudioPlayerSpace = remember { MiniAudioPlayerSpace() }
    val miniAudioPlayerSpaceDecorator = remember(miniAudioPlayerSpace, selectingDestinations) {
        MiniAudioPlayerSpaceNavEntryDecorator<NavKey>(miniAudioPlayerSpace, selectingDestinations)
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
        space = miniAudioPlayerSpace,
        miniAudioPlayer = miniAudioPlayer,
        requestStatusProgress = requestStatusProgress,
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
                miniAudioPlayerSpaceDecorator,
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
 * The space that the mini audio player of [MiniAudioPlayerShell] takes at the bottom of the
 * screen.
 *
 * @property isReserved whether the destinations must leave [heightPx] free.
 * @property isOnScreen whether the mini audio player is on screen. It becomes false at once
 * when the mini audio player is removed, while [MiniAudioPlayerShell] sets [isReserved] again
 * for a destination that leaves, and keeps it until the exit transition ends.
 * @property heightPx the last measured height of the mini audio player, in pixels.
 */
private class MiniAudioPlayerSpace {
    var isReserved by mutableStateOf(false)
    var isOnScreen by mutableStateOf(false)
    var heightPx by mutableIntStateOf(0)
}

/**
 * Places the mini audio player over the bottom of [content].
 *
 * [content] always fills the screen, so that a destination which fades out is not resized when
 * the mini audio player appears. [MiniAudioPlayerSpaceNavEntryDecorator] keeps the destinations
 * with the `withMiniAudioPlayer()` metadata above the mini audio player.
 *
 * @param miniAudioPlayerOwner returns the content key of the destination that the mini audio
 * player belongs to, or null when the destination on screen does not have the
 * `withMiniAudioPlayer()` metadata. It is called only while the feature flag is enabled.
 * @param isInSelectionMode whether the destination with this content key is in selection mode.
 */
@Composable
private fun MiniAudioPlayerShell(
    miniAudioPlayerOwner: () -> Any?,
    isInSelectionMode: (contentKey: Any) -> Boolean,
    space: MiniAudioPlayerSpace,
    miniAudioPlayer: @Composable (
        modifier: Modifier,
        onVisibilityChanged: (isOnScreen: Boolean) -> Unit,
    ) -> Unit,
    requestStatusProgress: @Composable (modifier: Modifier) -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        content(Modifier.fillMaxSize())

        // `FeatureFlagGate` stays in the composition so that the flag is read once, not each
        // time the mini audio player is shown again.
        FeatureFlagGate(feature = ApiFeatures.MiniAudioPlayerOnAllScreens) {
            val owner = miniAudioPlayerOwner()
            val fadeDurationMillis = fadeTransitionDuration.inWholeMilliseconds.toInt()
            AnimatedVisibility(
                visible = owner != null,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = fadeIn(animationSpec = tween(fadeDurationMillis)),
                exit = fadeOut(animationSpec = tween(fadeDurationMillis)),
            ) {
                var isMiniAudioPlayerOnScreen by remember { mutableStateOf(false) }
                // The player leaves at once, because a fading one still takes taps. Its space stays
                // reserved until the exit transition ends, so that the owner keeps its size.
                when {
                    owner == null -> DisposableEffect(Unit) {
                        space.isReserved = isMiniAudioPlayerOnScreen
                        onDispose { space.isReserved = false }
                    }

                    !isInSelectionMode(owner) -> {
                        Box(modifier = Modifier.onSizeChanged { space.heightPx = it.height }) {
                            miniAudioPlayer(
                                Modifier
                                    .fillMaxWidth()
                                    .windowInsetsPadding(
                                        WindowInsets.displayCutout
                                            .only(WindowInsetsSides.Horizontal)
                                    ),
                            ) {
                                isMiniAudioPlayerOnScreen = it
                                space.isReserved = it
                                space.isOnScreen = it
                            }
                        }
                        DisposableEffect(Unit) {
                            onDispose {
                                space.isReserved = false
                                space.isOnScreen = false
                            }
                        }
                    }

                    else -> SideEffect { isMiniAudioPlayerOnScreen = false }
                }
            }
        }

        RequestStatusProgress(space = space, content = requestStatusProgress)
    }
}

/**
 * Places the request status progress bar at the bottom of the screen. While the mini audio
 * player is on screen, the progress bar is at the top edge of the mini audio player, as on the
 * home tabs, so that it does not cover the playback progress at the bottom edge.
 */
@Composable
private fun BoxScope.RequestStatusProgress(
    space: MiniAudioPlayerSpace,
    content: @Composable (modifier: Modifier) -> Unit,
) {
    val isOverMiniAudioPlayer = space.isOnScreen
    val sizeModifier = if (isOverMiniAudioPlayer) {
        Modifier.height(with(LocalDensity.current) { space.heightPx.toDp() })
    } else {
        Modifier
    }
    Box(modifier = Modifier.align(Alignment.BottomCenter).then(sizeModifier)) {
        content(
            if (isOverMiniAudioPlayer) {
                // The same horizontal insets as the mini audio player, which applies the bottom
                // navigation bar inset.
                Modifier.windowInsetsPadding(
                    WindowInsets.navigationBars
                        .union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Horizontal)
                )
            } else {
                Modifier.navigationBarsPadding()
            }
        )
    }
}

/**
 * Keeps each destination with the `withMiniAudioPlayer()` metadata, and each transparent
 * destination, above the mini audio player. It consumes the same height of the bottom window
 * insets, because the mini audio player applies the navigation bar inset.
 *
 * The space depends on the metadata of the destination and not on the top of the back stack, so
 * that a destination keeps its size while it fades in or out.
 */
private class MiniAudioPlayerSpaceNavEntryDecorator<T : Any>(
    space: MiniAudioPlayerSpace,
    selectingDestinations: Set<Any>,
) : NavEntryDecorator<T>(
    decorate = { entry ->
        if (entry.hasMiniAudioPlayer() || entry.metadata[TransparentMetadata.KEY] == true) {
            val hasSpace = space.isReserved && entry.contentKey !in selectingDestinations
            val height =
                with(LocalDensity.current) { if (hasSpace) space.heightPx.toDp() else 0.dp }
            // One box for both cases, so a change of the space does not recreate the destination.
            Box(
                modifier = Modifier
                    .padding(bottom = height)
                    .consumeWindowInsets(PaddingValues(bottom = height)),
                propagateMinConstraints = true,
            ) {
                entry.Content()
            }
        } else {
            // No box, because a bottom sheet puts its items in the column of the sheet.
            entry.Content()
        }
    },
)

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
