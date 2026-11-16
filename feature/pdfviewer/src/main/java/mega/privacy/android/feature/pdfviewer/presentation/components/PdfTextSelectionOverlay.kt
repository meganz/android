package mega.privacy.android.feature.pdfviewer.presentation.components

import android.graphics.PointF
import android.graphics.RectF
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.sharedcomponents.selection.SelectionHandleTouchTarget
import mega.privacy.android.feature.pdfviewer.components.PdfPageTextSelectionColors
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextPosition
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextSelection
import mega.privacy.android.feature.pdfviewer.presentation.model.SelectionDragAnchor
import mega.privacy.android.feature.pdfviewer.presentation.model.SelectionHandle
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import mega.privacy.android.core.sharedcomponents.selection.SelectionHandle as SelectionHandleGlyph

/**
 * Where the selection handles hang, in view coordinates of the PDF view at the last draw.
 * A handle is null when its anchor is not inside the view. [startHit] and [endHit] are the
 * points that a drag of that handle starts from: the middle of its line, above the anchor.
 */
internal data class PdfSelectionGeometry(
    val start: Offset?,
    val end: Offset?,
    val startHit: Offset? = null,
    val endHit: Offset? = null,
)

/**
 * The draggable selection handles and the floating text toolbar, drawn over the PDF view.
 * Only the handles take pointer input, so that the PDF view keeps every other gesture.
 * [geometry] and [scrollTicks] are read outside composition, so that a scroll frame only
 * moves the handles in the layout phase.
 *
 * @param geometry Handle anchors in the coordinates of this overlay, which are those of the PDF view
 * @param toolbarBounds Bounds of the displayed part of the selection, in the same coordinates
 * @param scrollTicks Changes on every scroll or zoom frame; the toolbar hides until it settles
 * @param onHandleMoved The point to move the dragged handle to, in the same coordinates, with the
 *        end of the selection that the drag does not hold
 * @param autoScroller Scrolls the document while the dragged handle is held in an edge zone
 * @param isMovePending Whether a handle move is still being applied to [selection]
 * @param contentPadding The parts of this overlay that the app bars cover
 * @param toolbarPadding The parts of this overlay that the text toolbar must not cover: the app
 *        bars and the search bars. The handles rest and the bottom edge zone starts above its
 *        bottom, so that a held handle scrolls the selection end out from under the search bar.
 * @param gestureInsets The system gesture areas of the window, which this overlay fills. The edge
 *        zones start inside the larger of these insets and the paddings on each side.
 */
@Composable
internal fun PdfTextSelectionOverlay(
    selection: PdfTextSelection,
    geometry: () -> PdfSelectionGeometry?,
    toolbarBounds: () -> Rect?,
    scrollTicks: () -> Int,
    onHandleMoved: (
        handle: SelectionHandle,
        anchor: SelectionDragAnchor?,
        position: Offset,
    ) -> Unit,
    onCopyRequested: () -> Unit,
    onSelectAllRequested: () -> Unit,
    autoScroller: SelectionAutoScroller,
    modifier: Modifier = Modifier,
    isMovePending: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(),
    toolbarPadding: PaddingValues = contentPadding,
    gestureInsets: WindowInsets = WindowInsets.systemGestures,
) {
    val overlayCoordinates = remember { mutableStateOf<LayoutCoordinates?>(null) }
    var overlayHeight by remember { mutableFloatStateOf(0f) }
    var draggedHandle by remember { mutableStateOf<SelectionHandle?>(null) }
    var dragPointer by remember { mutableStateOf<HandleDragPointer?>(null) }
    // The end that the dragged handle does not hold, as the drag started. When the finger passes
    // its caret, the handles swap, and the caret stays at the other side of the selection.
    var dragOtherEnd by remember { mutableStateOf<SelectionDragAnchor?>(null) }
    val dragInsets = remember { DragInsets() }
    val autoScrollActivity = remember { AutoScrollActivity() }
    val color = PdfPageTextSelectionColors.handleColor
    val handleBottomInset = with(LocalDensity.current) {
        handleBottomInset(toolbarPadding, gestureInsets)
    }
    val currentSelection by rememberUpdatedState(selection)
    val heldRole = {
        draggedHandle?.let { dragged ->
            heldRoleOf(currentSelection, otherEnd = dragOtherEnd, dragged = dragged)
        }
    }
    // A stale anchor is taken again from the selection, at the end that the finger does not hold.
    val currentDragAnchor = {
        dragOtherEnd?.takeIf { it.isAnchorOf(currentSelection) } ?: draggedHandle?.let { dragged ->
            if (dragged == SelectionHandle.End) {
                SelectionDragAnchor(currentSelection.start, isStart = true)
            } else {
                SelectionDragAnchor(currentSelection.end, isStart = false)
            }.also { dragOtherEnd = it }
        }
    }

    // The geometry is in absolute view pixels, so the handles must not mirror in right-to-left.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier.onGloballyPositioned {
                overlayCoordinates.value = it
                overlayHeight = it.size.height.toFloat()
            }
        ) {
            SelectionHandle.entries.forEach { handle ->
                key(handle) {
                    val held = heldRole()
                    PdfSelectionHandle(
                        handle = handle,
                        role = when {
                            held == null -> handle
                            handle == draggedHandle -> held
                            else -> held.other()
                        },
                        heldRole = heldRole,
                        geometry = geometry,
                        overlayCoordinates = overlayCoordinates,
                        overlayHeight = { overlayHeight },
                        bottomInset = handleBottomInset,
                        isDragged = draggedHandle == handle,
                        color = color,
                        onDragStart = {
                            val isFree = draggedHandle == null || draggedHandle == handle
                            if (isFree && draggedHandle == null) {
                                dragOtherEnd = if (handle == SelectionHandle.End) {
                                    SelectionDragAnchor(currentSelection.start, isStart = true)
                                } else {
                                    SelectionDragAnchor(currentSelection.end, isStart = false)
                                }
                            }
                            if (isFree) {
                                draggedHandle = handle
                                dragInsets.reset()
                            }
                            isFree
                        },
                        onDragStop = {
                            if (draggedHandle == handle) {
                                draggedHandle = null
                                dragPointer = null
                                dragOtherEnd = null
                            }
                        },
                        onHandleMoved = { role, position ->
                            onHandleMoved(role, currentDragAnchor(), position)
                        },
                        onPointerMoved = { dragPointer = it },
                    )
                }
            }
        }
    }

    SelectionAutoScrollEffect(
        draggedHandle = draggedHandle,
        heldRole = heldRole,
        dragPointer = { dragPointer },
        overlayHeight = { overlayHeight },
        contentPadding = contentPadding,
        toolbarPadding = toolbarPadding,
        gestureInsets = gestureInsets,
        dragInsets = dragInsets,
        autoScroller = autoScroller,
        autoScrollActivity = autoScrollActivity,
        onHandleMoved = { role, position ->
            onHandleMoved(role, currentDragAnchor(), position)
        },
    )

    val currentScrollTicks by rememberUpdatedState(scrollTicks)
    val currentOnHandleMoved by rememberUpdatedState(onHandleMoved)
    // A second finger or a fling can move the document under a handle that the finger holds still,
    // so the point is reported again on each scroll frame. The auto scroll reports its own steps.
    LaunchedEffect(draggedHandle) {
        val handle = draggedHandle ?: return@LaunchedEffect
        snapshotFlow { currentScrollTicks() }.drop(1).collect {
            if (autoScrollActivity.isScrolling) return@collect
            val pointer = dragPointer ?: return@collect
            currentOnHandleMoved(heldRole() ?: handle, currentDragAnchor(), pointer.sample)
        }
    }

    PdfSelectionToolbarEffect(
        selection = selection,
        isDragging = draggedHandle != null,
        isMovePending = isMovePending,
        toolbarBounds = toolbarBounds,
        geometry = geometry,
        overlayHeight = { overlayHeight },
        toolbarPadding = toolbarPadding,
        gestureInsets = gestureInsets,
        overlayCoordinates = overlayCoordinates,
        scrollTicks = scrollTicks,
        onCopyRequested = onCopyRequested,
        onSelectAllRequested = onSelectAllRequested,
    )
}

/**
 * The end of the selection that the finger holds while it drags [dragged]: the handles have
 * swapped once the selection lies on the other side of the caret of [otherEnd]. An [otherEnd]
 * that is not at an end of [selection] (see [isAnchorOf]) gives [dragged].
 */
internal fun heldRoleOf(
    selection: PdfTextSelection,
    otherEnd: SelectionDragAnchor?,
    dragged: SelectionHandle,
): SelectionHandle = when {
    otherEnd == null || !otherEnd.isAnchorOf(selection) -> dragged
    otherEnd.isStart && selection.end < otherEnd.position -> SelectionHandle.Start
    otherEnd.isStart -> SelectionHandle.End
    selection.start > otherEnd.position -> SelectionHandle.End
    else -> SelectionHandle.Start
}

/**
 * Whether the caret of this anchor can be an end of [selection]: at its start or past its end
 * for an anchor that was the start, and the reverse for one that was the end. It is not when the
 * drag started before a move of the previous drag reached the selection.
 */
internal fun SelectionDragAnchor.isAnchorOf(selection: PdfTextSelection): Boolean =
    if (isStart) {
        selection.start == position || selection.end < position
    } else {
        selection.end == position || selection.start > position
    }

private fun SelectionHandle.other() =
    if (this == SelectionHandle.Start) SelectionHandle.End else SelectionHandle.Start

/**
 * One handle node. [handle] keeps the node and its drag, and [role] is the end of the selection
 * that it shows and moves, which differs from [handle] after the handles swap during a drag.
 */
@Composable
private fun PdfSelectionHandle(
    handle: SelectionHandle,
    role: SelectionHandle,
    heldRole: () -> SelectionHandle?,
    geometry: () -> PdfSelectionGeometry?,
    overlayCoordinates: State<LayoutCoordinates?>,
    overlayHeight: () -> Float,
    bottomInset: Float,
    isDragged: Boolean,
    color: Color,
    onDragStart: () -> Boolean,
    onDragStop: () -> Unit,
    onHandleMoved: (SelectionHandle, Offset) -> Unit,
    onPointerMoved: (HandleDragPointer) -> Unit,
) {
    val isStart = role == SelectionHandle.Start
    val currentIsStart by rememberUpdatedState(isStart)
    val currentBottomInset by rememberUpdatedState(bottomInset)
    val currentHeldRole by rememberUpdatedState(heldRole)
    val currentGeometry by rememberUpdatedState(geometry)
    val currentOnHandleMoved by rememberUpdatedState(onHandleMoved)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragStop by rememberUpdatedState(onDragStop)
    val currentOnPointerMoved by rememberUpdatedState(onPointerMoved)
    val anchor = { currentGeometry()?.let { if (currentIsStart) it.start else it.end } }
    val risePx = with(LocalDensity.current) { HandleSampleRise.toPx() }
    // Without a line, the point slightly above the anchor is inside the character, because the
    // anchor is on its bottom edge.
    val hitPoint = {
        currentGeometry()?.let { if (currentIsStart) it.startHit else it.endHit }
            ?: anchor()?.let { it - Offset(0f, risePx) }
    }
    val isDisplayed by remember { derivedStateOf { anchor() != null } }
    // The dragged handle stays composed at the finger when its page scrolls away, because
    // removing the node would cancel the drag.
    if (!isDisplayed && !isDragged) return

    var fingerPosition by remember { mutableStateOf(Offset.Zero) }
    var grabPoint by remember { mutableStateOf(Offset.Zero) }
    var anchorToFinger by remember { mutableStateOf(Offset.Zero) }
    var handleCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var downPosition by remember { mutableStateOf<Offset?>(null) }

    Box(
        modifier = Modifier
            .offset {
                val topLeft = anchor()?.let { handleTopLeft(currentIsStart, it) }
                    ?: (fingerPosition - grabPoint)
                val restTop = handleRestTop(topLeft.y, overlayHeight(), currentBottomInset)
                IntOffset(topLeft.x.roundToInt(), restTop.roundToInt())
            }
            .size(SelectionHandleTouchTarget)
            .onGloballyPositioned { handleCoordinates = it }
            // The drag starts only past the touch slop, after the finger moved in some direction,
            // so the offset to the hit point is taken from where the finger touched down.
            .pointerInput(handle) {
                awaitEachGesture {
                    downPosition = awaitFirstDown(requireUnconsumed = false).position
                }
            }
            .pointerInput(handle) {
                var isActive = false
                var dragStart = Offset.Zero

                // The finger is tracked in overlay coordinates, because the handle node moves
                // under the finger whenever the selection changes.
                fun toOverlay(position: Offset): Offset? {
                    val overlay = overlayCoordinates.value?.takeIf { it.isAttached } ?: return null
                    val node = handleCoordinates?.takeIf { it.isAttached } ?: return null
                    return overlay.localPositionOf(node, position)
                }

                fun stopDrag() {
                    if (isActive) {
                        isActive = false
                        currentOnDragStop()
                    }
                }

                detectDragGestures(
                    onDragStart = { position ->
                        val finger = toOverlay(position) ?: return@detectDragGestures
                        dragStart = finger
                        // One handle moves at a time, so a second finger on the other handle
                        // must not take over the selection or the auto scroll.
                        isActive = currentOnDragStart()
                        if (!isActive) return@detectDragGestures
                        fingerPosition = finger
                        grabPoint = position
                        val touchDown = downPosition?.let { toOverlay(it) } ?: finger
                        anchorToFinger = (hitPoint() ?: touchDown) - touchDown
                    },
                    onDrag = { change, _ ->
                        if (!isActive) return@detectDragGestures
                        change.consume()
                        val finger = toOverlay(change.position) ?: return@detectDragGestures
                        fingerPosition = finger
                        val sample = finger + anchorToFinger
                        currentOnPointerMoved(
                            HandleDragPointer(finger = finger, sample = sample, start = dragStart)
                        )
                        currentOnHandleMoved(currentHeldRole() ?: handle, sample)
                    },
                    onDragEnd = { stopDrag() },
                    onDragCancel = { stopDrag() },
                )
            }
            .testTag(if (isStart) PDF_SELECTION_START_HANDLE_TAG else PDF_SELECTION_END_HANDLE_TAG),
        contentAlignment = if (isStart) Alignment.TopEnd else Alignment.TopStart,
    ) {
        SelectionHandleGlyph(isStart = isStart, color = color)
    }
}

/**
 * The finger of a handle drag, the point it reports and where the drag started, in overlay
 * coordinates.
 */
private data class HandleDragPointer(val finger: Offset, val sample: Offset, val start: Offset)

/**
 * The largest top and bottom insets since the drag started, in pixels. The bars hide when the
 * document scrolls away from its top, and a zone that follows them moves away from a finger that
 * holds still, which stops the auto scroll.
 */
private class DragInsets {
    var top = 0f
        private set
    var bottom = 0f
        private set

    fun reset() {
        top = 0f
        bottom = 0f
    }

    fun include(top: Float, bottom: Float) {
        this.top = maxOf(this.top, top)
        this.bottom = maxOf(this.bottom, bottom)
    }
}

/** Whether the auto scroll loop runs, so that a scroll frame of its own step is not reported twice. */
private class AutoScrollActivity {
    var isScrolling = false
}

/**
 * Scrolls the document every frame while the finger of [draggedHandle] is in an edge zone of the
 * overlay, and reports the unchanged [HandleDragPointer.sample] after each step, so that the
 * selection extends under a finger that does not move.
 */
@Composable
private fun SelectionAutoScrollEffect(
    draggedHandle: SelectionHandle?,
    heldRole: () -> SelectionHandle?,
    dragPointer: () -> HandleDragPointer?,
    overlayHeight: () -> Float,
    contentPadding: PaddingValues,
    toolbarPadding: PaddingValues,
    gestureInsets: WindowInsets,
    dragInsets: DragInsets,
    autoScroller: SelectionAutoScroller,
    autoScrollActivity: AutoScrollActivity,
    onHandleMoved: (SelectionHandle, Offset) -> Unit,
) {
    val density = LocalDensity.current
    val edgeZonePx = with(density) { AutoScrollEdgeZone.toPx() }
    val maxSpeedPx = with(density) { AutoScrollMaxSpeedPerSecond.toPx() }
    val currentDragPointer by rememberUpdatedState(dragPointer)
    val currentOverlayHeight by rememberUpdatedState(overlayHeight)
    val currentContentPadding by rememberUpdatedState(contentPadding)
    val currentToolbarPadding by rememberUpdatedState(toolbarPadding)
    val currentGestureInsets by rememberUpdatedState(gestureInsets)
    val currentAutoScroller by rememberUpdatedState(autoScroller)
    val currentOnHandleMoved by rememberUpdatedState(onHandleMoved)
    val currentHeldRole by rememberUpdatedState(heldRole)
    val velocity = {
        currentDragPointer()?.let { pointer ->
            // The zones start at the visible content, so that the finger reaches them above the
            // bottom bars, the search results bar and the system gesture area, and below the top
            // bars.
            dragInsets.include(
                top = maxOf(
                    with(density) { currentContentPadding.calculateTopPadding().toPx() },
                    currentGestureInsets.getTop(density).toFloat(),
                ),
                bottom = maxOf(
                    with(density) { currentContentPadding.calculateBottomPadding().toPx() },
                    with(density) { currentToolbarPadding.calculateBottomPadding().toPx() },
                    currentGestureInsets.getBottom(density).toFloat(),
                ),
            )
            autoScrollVelocity(
                pointerY = pointer.finger.y,
                dragStartY = pointer.start.y,
                viewportTop = dragInsets.top,
                viewportBottom = currentOverlayHeight() - dragInsets.bottom,
                edgeZonePx = edgeZonePx,
                maxSpeedPxPerSecond = maxSpeedPx,
            )
        } ?: 0f
    }
    // Keyed on the scroll direction, not on every pointer move, so that the loop does not
    // restart on each drag event but does restart in the other zone after a document end.
    val direction by remember(edgeZonePx, maxSpeedPx) {
        derivedStateOf { sign(velocity()) }
    }

    LaunchedEffect(draggedHandle, direction) {
        val handle = draggedHandle
        if (handle == null || direction == 0f) return@LaunchedEffect
        currentAutoScroller.onStart()
        autoScrollActivity.isScrolling = true
        try {
            var previousFrameNanos = withFrameNanos { it }
            var pendingDy = 0f
            while (true) {
                val frameNanos = withFrameNanos { it }
                val pointer = currentDragPointer() ?: break
                val speed = velocity()
                if (speed == 0f) break
                // A late frame must not jump the document by a large part of the screen.
                val elapsedNanos = (frameNanos - previousFrameNanos).coerceAtMost(MAX_FRAME_NANOS)
                pendingDy += speed * elapsedNanos / NANOS_PER_SECOND
                previousFrameNanos = frameNanos
                // A step under one pixel waits for the next frame, because it can be lost at a
                // large strip offset and then looks like the document end.
                if (abs(pendingDy) < MIN_AUTO_SCROLL_STEP_PX) continue
                val moved = currentAutoScroller.scrollBy(pendingDy)
                pendingDy = 0f
                if (moved == 0f) break
                currentOnHandleMoved(currentHeldRole() ?: handle, pointer.sample)
            }
        } finally {
            autoScrollActivity.isScrolling = false
            currentAutoScroller.onStop()
        }
    }
}

/**
 * Shows the system text toolbar over the selection. It hides while a handle is dragged or its move
 * is pending and while the document scrolls, and shows again [TOOLBAR_SHOW_DELAY_MS] after the
 * last scroll frame. It moves when the selection bounds or the bars change without a scroll.
 */
@Composable
private fun PdfSelectionToolbarEffect(
    selection: PdfTextSelection,
    isDragging: Boolean,
    isMovePending: Boolean,
    toolbarBounds: () -> Rect?,
    geometry: () -> PdfSelectionGeometry?,
    overlayHeight: () -> Float,
    toolbarPadding: PaddingValues,
    gestureInsets: WindowInsets,
    overlayCoordinates: State<LayoutCoordinates?>,
    scrollTicks: () -> Int,
    onCopyRequested: () -> Unit,
    onSelectAllRequested: () -> Unit,
) {
    val textToolbar = LocalTextToolbar.current
    val currentToolbarBounds by rememberUpdatedState(toolbarBounds)
    val currentGeometry by rememberUpdatedState(geometry)
    val currentOverlayHeight by rememberUpdatedState(overlayHeight)
    val currentToolbarPadding by rememberUpdatedState(toolbarPadding)
    val currentGestureInsets by rememberUpdatedState(gestureInsets)
    val density = LocalDensity.current
    val currentScrollTicks by rememberUpdatedState(scrollTicks)
    val currentOnCopyRequested by rememberUpdatedState(onCopyRequested)
    val currentOnSelectAllRequested by rememberUpdatedState(onSelectAllRequested)
    // The system toolbar closes itself on every action. An action that leaves the selection
    // unchanged must show it again.
    var toolbarActions by remember { mutableIntStateOf(0) }
    // The selection that an action was tapped on. The ViewModel replaces it a moment later or not
    // at all, so the toolbar waits instead of showing again beside the old selection.
    var actionSelection by remember { mutableStateOf<PdfTextSelection?>(null) }
    // In root coordinates, or null when no selected text is in the content area.
    val placement = placement@{
        val coordinates = overlayCoordinates.value?.takeIf { it.isAttached } ?: return@placement null
        val bounds = currentToolbarBounds() ?: return@placement null
        val origin = coordinates.positionInRoot()
        with(density) {
            val padding = currentToolbarPadding
            val insets = currentGestureInsets
            val height = currentOverlayHeight()
            val handles = currentGeometry()?.let { anchors ->
                listOfNotNull(anchors.start?.let { true to it }, anchors.end?.let { false to it })
            }.orEmpty().map { (isStart, anchor) ->
                val topLeft = handleTopLeft(isStart, anchor)
                val top = handleRestTop(topLeft.y, height, handleBottomInset(padding, insets))
                val size = SelectionHandleTouchTarget.toPx()
                Rect(Offset(topLeft.x, top), Size(size, size))
            }
            selectionToolbarRect(
                selection = bounds,
                handles = handles,
                contentTop = maxOf(
                    padding.calculateTopPadding().toPx(),
                    insets.getTop(this).toFloat(),
                ),
                contentBottom = height - maxOf(
                    padding.calculateBottomPadding().toPx(),
                    insets.getBottom(this).toFloat(),
                ),
                windowTop = -origin.y,
                toolbarClearance = SelectionToolbarClearance.toPx(),
            )?.translate(origin)
        }
    }

    LaunchedEffect(selection, isDragging || isMovePending, textToolbar, toolbarActions) {
        if (isDragging || isMovePending) {
            textToolbar.hide()
            return@LaunchedEffect
        }
        if (actionSelection === selection) {
            delay(TOOLBAR_ACTION_SETTLE_MS)
            actionSelection = null
        }
        // A new overlay is positioned after this effect starts.
        snapshotFlow { overlayCoordinates.value }.filterNotNull().first()
        var isFirst = true
        snapshotFlow { currentScrollTicks() }.collectLatest { ticks ->
            if (!isFirst) {
                textToolbar.hide()
                delay(TOOLBAR_SHOW_DELAY_MS)
            }
            isFirst = false
            // Pages that render, or bars that show or hide, change the bounds without a scroll.
            snapshotFlow { placement() }.collect { rect ->
                // A scroll frame that is not collected yet hides the toolbar, so it must not show.
                if (currentScrollTicks() != ticks) return@collect
                if (rect == null) {
                    textToolbar.hide()
                    return@collect
                }
                textToolbar.showMenu(
                    rect = rect,
                    onCopyRequested = {
                        actionSelection = selection
                        toolbarActions++
                        currentOnCopyRequested()
                    },
                    onSelectAllRequested = {
                        actionSelection = selection
                        toolbarActions++
                        currentOnSelectAllRequested()
                    }.takeUnless { selection.coversWholePages },
                )
            }
        }
    }

    DisposableEffect(textToolbar) {
        onDispose { textToolbar.hide() }
    }
}

/** The top-left of a handle that hangs from [anchor]: the start handle ends at it. */
private fun Density.handleTopLeft(isStart: Boolean, anchor: Offset): Offset =
    if (isStart) anchor - Offset(SelectionHandleTouchTarget.toPx(), 0f) else anchor

/**
 * The top of a handle kept just clear of [bottomInset] at the bottom of the overlay (see
 * [handleBottomInset]). At the top, the status bar pull does not start on a handle in the content,
 * so the handle stays at its anchor. Before the overlay is measured, [overlayHeight] is 0, and the
 * handle stays at its anchor so that it is not placed above the overlay for the first frame.
 */
internal fun Density.handleRestTop(top: Float, overlayHeight: Float, bottomInset: Float) =
    if (overlayHeight <= 0f) {
        top
    } else {
        minOf(top, overlayHeight - bottomInset - SelectionHandleTouchTarget.toPx())
    }

/**
 * The part of the bottom of the overlay that a handle must not rest on, in pixels: the system
 * gesture area, where a grab starts the system gesture instead of a drag, and the search results
 * bar in [toolbarPadding], which covers the handle.
 */
private fun Density.handleBottomInset(toolbarPadding: PaddingValues, gestureInsets: WindowInsets) =
    maxOf(gestureInsets.getBottom(this).toFloat(), toolbarPadding.calculateBottomPadding().toPx())

/**
 * The rect that the text toolbar shows beside, or null when no selected text is between
 * [contentTop] and [contentBottom]. The system shows the toolbar above the rect when the window
 * has room there, else below it. So the rect is the selection and its handles when the toolbar
 * fits above them in the content, starts at [windowTop] when it fits only below them, ends under
 * the highest handles when it fits only under them, and else starts one toolbar below
 * [contentTop], so that the toolbar sits just under the top bar.
 */
internal fun selectionToolbarRect(
    selection: Rect,
    handles: List<Rect>,
    contentTop: Float,
    contentBottom: Float,
    windowTop: Float,
    toolbarClearance: Float,
): Rect? {
    fun Rect.inContent() = copy(top = maxOf(top, contentTop), bottom = minOf(bottom, contentBottom))
        .takeUnless { it.top >= it.bottom }
    val visibleSelection = selection.inContent() ?: return null
    val visibleHandles = handles.mapNotNull { it.inContent() }
    val rect = visibleHandles.fold(visibleSelection) { union, handle -> union.union(handle) }
    fun hasRoomBelow(bottom: Float) = contentBottom - bottom >= toolbarClearance
    if (rect.top - contentTop >= toolbarClearance) return rect
    if (hasRoomBelow(rect.bottom)) return rect.copy(top = windowTop)
    // The toolbar under the highest handle must not cover another handle beside it.
    val handlesBottom = visibleHandles.minByOrNull { it.top }?.let { highest ->
        visibleHandles.filter { it.top < highest.bottom + toolbarClearance }.maxOf { it.bottom }
    }
    if (handlesBottom != null && hasRoomBelow(handlesBottom)) {
        return rect.copy(top = windowTop, bottom = handlesBottom)
    }
    val top = contentTop + toolbarClearance
    return rect.copy(top = top, bottom = maxOf(rect.bottom, top))
}

private fun Rect.union(other: Rect) = Rect(
    left = minOf(left, other.left),
    top = minOf(top, other.top),
    right = maxOf(right, other.right),
    bottom = maxOf(bottom, other.bottom),
)

@CombinedThemePreviews
@Composable
private fun PdfTextSelectionOverlayPreview() {
    AndroidThemeForPreviews {
        val (start, end) = with(LocalDensity.current) {
            Offset(40.dp.toPx(), 80.dp.toPx()) to Offset(240.dp.toPx(), 80.dp.toPx())
        }
        Box(
            modifier = Modifier
                .size(width = 320.dp, height = 160.dp)
                .background(Color.White)
        ) {
            Box(
                modifier = Modifier
                    .offset(x = 40.dp, y = 60.dp)
                    .size(width = 200.dp, height = 20.dp)
                    .background(PdfPageTextSelectionColors.backgroundColor)
            )
            PdfTextSelectionOverlay(
                selection = PdfTextSelection(
                    start = PdfTextPosition(0, 0),
                    end = PdfTextPosition(0, 4),
                    pageRects = mapOf(0 to listOf(RectF())),
                    startAnchor = PointF(),
                    endAnchor = PointF(),
                    pagesStart = PdfTextPosition(0, 0),
                    pagesEnd = PdfTextPosition(0, 9),
                ),
                geometry = { PdfSelectionGeometry(start = start, end = end) },
                toolbarBounds = { null },
                scrollTicks = { 0 },
                onHandleMoved = { _, _, _ -> },
                onCopyRequested = {},
                onSelectAllRequested = {},
                autoScroller = remember {
                    object : SelectionAutoScroller {
                        override fun onStart() = Unit
                        override fun scrollBy(dy: Float) = 0f
                        override fun onStop() = Unit
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private val HandleSampleRise = 2.dp
private val SelectionToolbarClearance = 64.dp
private const val TOOLBAR_SHOW_DELAY_MS = 300L
private const val TOOLBAR_ACTION_SETTLE_MS = 150L
private const val NANOS_PER_SECOND = 1_000_000_000f
private const val MIN_AUTO_SCROLL_STEP_PX = 1f
private const val MAX_FRAME_NANOS = 50_000_000L

internal const val PDF_SELECTION_START_HANDLE_TAG = "pdf_viewer:selection_handle_start"
internal const val PDF_SELECTION_END_HANDLE_TAG = "pdf_viewer:selection_handle_end"
