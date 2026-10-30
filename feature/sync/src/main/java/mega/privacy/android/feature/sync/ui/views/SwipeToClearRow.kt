package mega.privacy.android.feature.sync.ui.views

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.surface.BoxSurface
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.theme.supportColor
import mega.android.core.ui.theme.surfaceColor
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.SupportColor
import mega.privacy.android.icon.pack.IconPack
import kotlin.math.abs

/**
 * A row that the user clears with an end-to-start swipe. A swipe commits only after the row was
 * dragged past 30% of its width, with a haptic tick when the threshold is crossed.
 *
 * Screen readers get [clearActionLabel] as a custom action that calls [onClear], so the gesture
 * is not the only way. [content] must not be clickable and must apply the modifier it receives to
 * its root, so that the action sits on the node that holds the row text.
 *
 * @param onSwipeCleared runs only for the gesture, before [onClear]; the caller reports analytics here
 */
@Composable
internal fun SwipeToClearRow(
    clearActionLabel: String,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    onSwipeCleared: () -> Unit = {},
    content: @Composable (Modifier) -> Unit,
) {
    val currentOnClear by rememberUpdatedState(onClear)
    val currentOnSwipeCleared by rememberUpdatedState(onSwipeCleared)
    val thresholdPx = remember { mutableFloatStateOf(Float.MAX_VALUE) }
    val stateRef = remember { Ref<SwipeToDismissBoxState>() }
    // Set before the reset snap and cleared by the haptic collector when it sees the snap, because
    // snapshotFlow emits after snapTo returns and a flag cleared by the reset itself is too early.
    val resetting = remember { Ref<Boolean>().apply { value = false } }

    // The deprecated constructor is the only public API that can veto a velocity dismissal, which
    // otherwise commits a fling from any offset. Its positional threshold is ignored, so the
    // threshold is measured with onSizeChanged and checked on the real offset.
    // The state is not saved, because a restored dismissed value makes SwipeToDismissBox call
    // onDismiss again without a gesture.
    val density = LocalDensity.current
    val positionalThreshold = SwipeToDismissBoxDefaults.positionalThreshold
    val state = remember {
        @Suppress("DEPRECATION")
        SwipeToDismissBoxState(
            initialValue = SwipeToDismissBoxValue.Settled,
            density = density,
            confirmValueChange = { value ->
                value == SwipeToDismissBoxValue.Settled ||
                        abs(currentOffset(stateRef)) >= thresholdPx.floatValue
            },
            positionalThreshold = positionalThreshold,
        )
    }
    stateRef.value = state

    val thresholdCrossed by remember {
        derivedStateOf { abs(currentOffset(stateRef)) >= thresholdPx.floatValue }
    }

    val dismissingEndToStart by remember {
        derivedStateOf { state.dismissDirection == SwipeToDismissBoxValue.EndToStart }
    }

    val hapticFeedback = LocalHapticFeedback.current
    LaunchedEffect(state, hapticFeedback) {
        snapshotFlow { thresholdCrossed }
            .drop(1)
            .collect { crossed ->
                if (resetting.value == true) {
                    if (!crossed) resetting.value = false
                } else {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }
    }

    val scope = rememberCoroutineScope()
    val onDismiss: (SwipeToDismissBoxValue) -> Unit = remember(state) {
        { direction ->
            if (direction == SwipeToDismissBoxValue.EndToStart) {
                scope.launch {
                    currentOnSwipeCleared()
                    currentOnClear()
                    // A failed clear keeps the row in the list; without the reset it stays hidden.
                    delay(CLEAR_RESET_DELAY)
                    resetting.value = thresholdCrossed
                    state.snapTo(SwipeToDismissBoxValue.Settled)
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        SwipeToDismissBox(
            state = state,
            backgroundContent = {
                if (dismissingEndToStart) {
                    SwipeToClearBackground(thresholdCrossed = thresholdCrossed)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TEST_TAG_SWIPE_TO_CLEAR_ROW)
                .onSizeChanged { size ->
                    thresholdPx.floatValue = size.width * DISMISS_THRESHOLD_FRACTION
                },
            enableDismissFromStartToEnd = false,
            enableDismissFromEndToStart = true,
            onDismiss = onDismiss,
        ) {
            BoxSurface(
                surfaceColor = SurfaceColor.PageBackground,
                modifier = Modifier.fillMaxWidth(),
            ) {
                // A content root that sets mergeDescendants keeps the row text in its own merged
                // node, so an action on this swipe node would not be on the node that holds the
                // text. The action goes on the content root instead.
                content(
                    Modifier.semantics(mergeDescendants = true) {
                        customActions = listOf(
                            CustomAccessibilityAction(clearActionLabel) {
                                currentOnClear()
                                true
                            }
                        )
                    }
                )
            }
        }
    }
}

/** The area behind a swiped row: neutral while the drag is short, red when a release clears the row. */
@Composable
internal fun SwipeToClearBackground(
    thresholdCrossed: Boolean,
    modifier: Modifier = Modifier,
) {
    val backgroundColor by animateColorAsState(
        targetValue = if (thresholdCrossed) {
            supportColor(SupportColor.Error)
        } else {
            surfaceColor(SurfaceColor.Surface3)
        },
        label = "swipeToClearBackground",
    )
    MegaIcon(
        imageVector = IconPack.Medium.Thin.Outline.Eraser,
        contentDescription = null,
        tint = if (thresholdCrossed) IconColor.Inverse else IconColor.Secondary,
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
            .wrapContentSize(Alignment.CenterEnd)
            .padding(12.dp),
    )
}

private fun currentOffset(stateRef: Ref<SwipeToDismissBoxState>): Float =
    stateRef.value?.let { runCatching { it.requireOffset() }.getOrNull() } ?: 0f

/** On the full-width swipe node inside the outer Box, never on the caller's modifier. */
internal const val TEST_TAG_SWIPE_TO_CLEAR_ROW = "swipe_to_clear_row"

private const val DISMISS_THRESHOLD_FRACTION = 0.3f
private const val CLEAR_RESET_DELAY = 1_500L
