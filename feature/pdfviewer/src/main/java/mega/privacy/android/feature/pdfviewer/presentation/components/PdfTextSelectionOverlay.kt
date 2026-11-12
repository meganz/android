package mega.privacy.android.feature.pdfviewer.presentation.components

import android.graphics.PointF
import android.graphics.RectF
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.sharedcomponents.selection.SelectionHandleTouchTarget
import mega.privacy.android.feature.pdfviewer.components.PdfPageTextSelectionColors
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextPosition
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextSelection
import mega.privacy.android.feature.pdfviewer.presentation.model.SelectionHandle
import kotlin.math.roundToInt
import mega.privacy.android.core.sharedcomponents.selection.SelectionHandle as SelectionHandleGlyph

/**
 * Where the selection handles hang, in view coordinates of the PDF view at the last draw.
 * A handle is null when its anchor is not inside the view.
 */
internal data class PdfSelectionGeometry(
    val start: Offset?,
    val end: Offset?,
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
 * @param onHandleMoved The point to move the dragged handle to, in the same coordinates
 */
@Composable
internal fun PdfTextSelectionOverlay(
    selection: PdfTextSelection,
    geometry: () -> PdfSelectionGeometry?,
    toolbarBounds: () -> Rect?,
    scrollTicks: () -> Int,
    onHandleMoved: (handle: SelectionHandle, position: Offset) -> Unit,
    onCopyRequested: () -> Unit,
    onSelectAllRequested: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val overlayCoordinates = remember { mutableStateOf<LayoutCoordinates?>(null) }
    var draggedHandle by remember { mutableStateOf<SelectionHandle?>(null) }
    val color = PdfPageTextSelectionColors.handleColor

    // The geometry is in absolute view pixels, so the handles must not mirror in right-to-left.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(modifier = modifier.onGloballyPositioned { overlayCoordinates.value = it }) {
            SelectionHandle.entries.forEach { handle ->
                key(handle) {
                    PdfSelectionHandle(
                        handle = handle,
                        geometry = geometry,
                        overlayCoordinates = overlayCoordinates,
                        isDragged = draggedHandle == handle,
                        color = color,
                        onDragStateChange = { isDragging ->
                            if (isDragging) {
                                draggedHandle = handle
                            } else if (draggedHandle == handle) {
                                draggedHandle = null
                            }
                        },
                        onHandleMoved = onHandleMoved,
                    )
                }
            }
        }
    }

    PdfSelectionToolbarEffect(
        selection = selection,
        isDragging = draggedHandle != null,
        toolbarBounds = toolbarBounds,
        overlayCoordinates = overlayCoordinates,
        scrollTicks = scrollTicks,
        onCopyRequested = onCopyRequested,
        onSelectAllRequested = onSelectAllRequested,
    )
}

@Composable
private fun PdfSelectionHandle(
    handle: SelectionHandle,
    geometry: () -> PdfSelectionGeometry?,
    overlayCoordinates: State<LayoutCoordinates?>,
    isDragged: Boolean,
    color: Color,
    onDragStateChange: (Boolean) -> Unit,
    onHandleMoved: (SelectionHandle, Offset) -> Unit,
) {
    val isStart = handle == SelectionHandle.Start
    val currentGeometry by rememberUpdatedState(geometry)
    val currentOnHandleMoved by rememberUpdatedState(onHandleMoved)
    val currentOnDragStateChange by rememberUpdatedState(onDragStateChange)
    val anchor = { currentGeometry()?.let { if (isStart) it.start else it.end } }
    val isDisplayed by remember { derivedStateOf { anchor() != null } }
    // The dragged handle stays composed at the finger when its page scrolls away, because
    // removing the node would cancel the drag.
    if (!isDisplayed && !isDragged) return

    var fingerPosition by remember { mutableStateOf(Offset.Zero) }
    var grabPoint by remember { mutableStateOf(Offset.Zero) }
    var anchorToFinger by remember { mutableStateOf(Offset.Zero) }
    var handleCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Box(
        modifier = Modifier
            .offset {
                val topLeft = anchor()?.let { point ->
                    if (isStart) point - Offset(SelectionHandleTouchTarget.toPx(), 0f) else point
                } ?: (fingerPosition - grabPoint)
                IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt())
            }
            .size(SelectionHandleTouchTarget)
            .onGloballyPositioned { handleCoordinates = it }
            .pointerInput(handle) {
                // The finger is tracked in overlay coordinates, because the handle node moves
                // under the finger whenever the selection changes.
                fun toOverlay(position: Offset): Offset? {
                    val overlay = overlayCoordinates.value?.takeIf { it.isAttached } ?: return null
                    val node = handleCoordinates?.takeIf { it.isAttached } ?: return null
                    return overlay.localPositionOf(node, position)
                }

                detectDragGestures(
                    onDragStart = { position ->
                        val finger = toOverlay(position) ?: return@detectDragGestures
                        fingerPosition = finger
                        grabPoint = position
                        anchorToFinger = (anchor() ?: finger) - finger
                        currentOnDragStateChange(true)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val finger = toOverlay(change.position) ?: return@detectDragGestures
                        fingerPosition = finger
                        // The anchor is on the bottom edge of the character, so a point slightly
                        // above it is inside the character.
                        val rise = Offset(0f, HandleSampleRise.toPx())
                        currentOnHandleMoved(handle, finger + anchorToFinger - rise)
                    },
                    onDragEnd = { currentOnDragStateChange(false) },
                    onDragCancel = { currentOnDragStateChange(false) },
                )
            }
            .testTag(if (isStart) PDF_SELECTION_START_HANDLE_TAG else PDF_SELECTION_END_HANDLE_TAG),
        contentAlignment = if (isStart) Alignment.TopEnd else Alignment.TopStart,
    ) {
        SelectionHandleGlyph(isStart = isStart, color = color)
    }
}

/**
 * Shows the system text toolbar over the selection. It hides while a handle is dragged and while
 * the document scrolls, and shows again [TOOLBAR_SHOW_DELAY_MS] after the last scroll frame.
 */
@Composable
private fun PdfSelectionToolbarEffect(
    selection: PdfTextSelection,
    isDragging: Boolean,
    toolbarBounds: () -> Rect?,
    overlayCoordinates: State<LayoutCoordinates?>,
    scrollTicks: () -> Int,
    onCopyRequested: () -> Unit,
    onSelectAllRequested: () -> Unit,
) {
    val textToolbar = LocalTextToolbar.current
    val currentToolbarBounds by rememberUpdatedState(toolbarBounds)
    val currentScrollTicks by rememberUpdatedState(scrollTicks)
    val currentOnCopyRequested by rememberUpdatedState(onCopyRequested)
    val currentOnSelectAllRequested by rememberUpdatedState(onSelectAllRequested)
    // The system toolbar closes itself on every action. An action that leaves the selection
    // unchanged, such as Select all on a page that is already selected, must show it again.
    var toolbarActions by remember { mutableIntStateOf(0) }

    LaunchedEffect(selection, isDragging, textToolbar, toolbarActions) {
        if (isDragging) {
            textToolbar.hide()
            return@LaunchedEffect
        }
        // A new overlay is positioned after this effect starts.
        snapshotFlow { overlayCoordinates.value }.filterNotNull().first()
        var isFirst = true
        snapshotFlow { currentScrollTicks() }.collectLatest {
            if (!isFirst) {
                textToolbar.hide()
                delay(TOOLBAR_SHOW_DELAY_MS)
            }
            isFirst = false
            val bounds = currentToolbarBounds() ?: run {
                textToolbar.hide()
                // Waits for the selection to be drawn in view, for example after a reload.
                snapshotFlow { currentToolbarBounds() }.filterNotNull().first()
            }
            val origin = overlayCoordinates.value?.takeIf { it.isAttached }?.positionInRoot()
                ?: return@collectLatest
            textToolbar.showMenu(
                rect = bounds.translate(origin),
                onCopyRequested = {
                    toolbarActions++
                    currentOnCopyRequested()
                },
                onSelectAllRequested = {
                    toolbarActions++
                    currentOnSelectAllRequested()
                },
            )
        }
    }

    DisposableEffect(textToolbar) {
        onDispose { textToolbar.hide() }
    }
}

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
                ),
                geometry = { PdfSelectionGeometry(start = start, end = end) },
                toolbarBounds = { null },
                scrollTicks = { 0 },
                onHandleMoved = { _, _ -> },
                onCopyRequested = {},
                onSelectAllRequested = {},
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private val HandleSampleRise = 2.dp
private const val TOOLBAR_SHOW_DELAY_MS = 300L

internal const val PDF_SELECTION_START_HANDLE_TAG = "pdf_viewer:selection_handle_start"
internal const val PDF_SELECTION_END_HANDLE_TAG = "pdf_viewer:selection_handle_end"
