package mega.privacy.android.feature.pdfviewer.presentation.components

import android.graphics.PointF
import android.graphics.RectF
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextPosition
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextSelection
import mega.privacy.android.feature.pdfviewer.presentation.model.SelectionDragAnchor
import mega.privacy.android.feature.pdfviewer.presentation.model.SelectionHandle
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PdfTextSelectionOverlayTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val firstSelection = PdfTextSelection(
        start = PdfTextPosition(0, 2),
        end = PdfTextPosition(0, 6),
        pageRects = mapOf(0 to listOf(RectF(10f, 30f, 60f, 20f))),
        startAnchor = PointF(10f, 20f),
        endAnchor = PointF(60f, 20f),
        pagesStart = PdfTextPosition(0, 0),
        pagesEnd = PdfTextPosition(0, 9),
    )
    private val startAnchor = Offset(100f, 300f)
    private val endAnchor = Offset(400f, 300f)

    private val geometry: MutableState<PdfSelectionGeometry?> =
        mutableStateOf(PdfSelectionGeometry(start = startAnchor, end = endAnchor))
    private val movedHandles = mutableListOf<Pair<SelectionHandle, Offset>>()
    private val movedAnchors = mutableListOf<SelectionDragAnchor?>()
    private val toolbar = FakeTextToolbar()
    private var copyRequests = 0
    private var selectAllRequests = 0
    private val scrollTicks = mutableIntStateOf(0)
    private val toolbarBounds = mutableStateOf(Rect(100f, 260f, 400f, 300f))
    private val isMovePending = mutableStateOf(false)
    private val scrollSteps = mutableListOf<Float>()
    private var autoScrollStarts = 0
    private var autoScrollStops = 0

    private val isOverlayShown = mutableStateOf(true)
    private val selection = mutableStateOf(firstSelection)
    private val contentPadding = mutableStateOf(PaddingValues())
    private val toolbarPadding = mutableStateOf<PaddingValues?>(null)

    // Whether the strip moves for the step with this number (from 1) and distance.
    private var stripMoves: (step: Int, dy: Float) -> Boolean = { _, _ -> false }

    // Whether a step that moves the strip is a scroll frame of the PDF view too, as on a device.
    private var stripStepTicks = false
    private val autoScroller = object : SelectionAutoScroller {
        override fun onStart() {
            autoScrollStarts++
        }

        override fun scrollBy(dy: Float): Float {
            scrollSteps += dy
            val moves = stripMoves(scrollSteps.size, dy)
            if (moves && stripStepTicks) scrollTicks.intValue++
            return if (moves) dy else 0f
        }

        override fun onStop() {
            autoScrollStops++
        }
    }

    private fun setContent(
        isSelected: Boolean = true,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        gestureInsets: WindowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp),
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalTextToolbar provides toolbar,
                LocalLayoutDirection provides layoutDirection,
            ) {
                Box(modifier = Modifier.fillMaxSize().testTag(PAGE_TAG)) {
                    if (isSelected && isOverlayShown.value) {
                        PdfTextSelectionOverlay(
                            selection = selection.value,
                            geometry = { geometry.value },
                            toolbarBounds = { toolbarBounds.value },
                            scrollTicks = { scrollTicks.intValue },
                            isMovePending = isMovePending.value,
                            onHandleMoved = { handle, anchor, position ->
                                movedHandles += handle to position
                                movedAnchors += anchor
                            },
                            onCopyRequested = { copyRequests++ },
                            onSelectAllRequested = { selectAllRequests++ },
                            autoScroller = autoScroller,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = contentPadding.value,
                            toolbarPadding = toolbarPadding.value ?: contentPadding.value,
                            gestureInsets = gestureInsets,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `test that handles are shown when a selection exists`() {
        setContent()

        val density = composeTestRule.density
        val startBounds = composeTestRule.onNodeWithTag(PDF_SELECTION_START_HANDLE_TAG)
            .fetchSemanticsNode().touchBoundsInRoot
        val endBounds = composeTestRule.onNodeWithTag(PDF_SELECTION_END_HANDLE_TAG)
            .fetchSemanticsNode().touchBoundsInRoot
        // A point inside the first and the last selected character, above the anchors.
        val (charInset, charRise) = with(density) { 4.dp.toPx() to 8.dp.toPx() }
        assertThat(startBounds.contains(startAnchor + Offset(charInset, -charRise))).isFalse()
        assertThat(endBounds.contains(endAnchor + Offset(-charInset, -charRise))).isFalse()
        val touchExpansion = with(density) { 2.dp.toPx() } + 1f
        assertThat(startBounds.top).isAtLeast(startAnchor.y - touchExpansion)
        assertThat(endBounds.top).isAtLeast(endAnchor.y - touchExpansion)
        assertHandlesHangFromAnchors()
    }

    @Test
    fun `test that handles hang from their anchors in a right-to-left layout`() {
        setContent(layoutDirection = LayoutDirection.Rtl)

        assertHandlesHangFromAnchors()
    }

    private fun scroll() {
        scrollTicks.intValue++
        Snapshot.sendApplyNotifications()
    }

    /** The start handle ends at its anchor, and the end handle starts at its anchor. */
    private fun assertHandlesHangFromAnchors() {
        val origin = composeTestRule.onNodeWithTag(PAGE_TAG).fetchSemanticsNode().boundsInRoot.topLeft
        val startBounds = composeTestRule.onNodeWithTag(PDF_SELECTION_START_HANDLE_TAG)
            .fetchSemanticsNode().boundsInRoot
        val endBounds = composeTestRule.onNodeWithTag(PDF_SELECTION_END_HANDLE_TAG)
            .fetchSemanticsNode().boundsInRoot
        assertThat(startBounds.right).isWithin(1f).of(origin.x + startAnchor.x)
        assertThat(startBounds.top).isWithin(1f).of(origin.y + startAnchor.y)
        assertThat(endBounds.left).isWithin(1f).of(origin.x + endAnchor.x)
        assertThat(endBounds.top).isWithin(1f).of(origin.y + endAnchor.y)
    }

    @Test
    fun `test that handles are hidden when there is no selection`() {
        setContent(isSelected = false)

        composeTestRule.onNodeWithTag(PDF_SELECTION_START_HANDLE_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(PDF_SELECTION_END_HANDLE_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that dragging the end handle reports the end handle`() {
        setContent()

        composeTestRule.onNodeWithTag(PDF_SELECTION_END_HANDLE_TAG).performTouchInput {
            down(center)
            moveBy(Offset(0f, 80f))
            moveBy(Offset(40f, 30f))
            up()
        }

        assertThat(movedHandles).isNotEmpty()
        assertThat(movedHandles.map { it.first }.distinct()).containsExactly(SelectionHandle.End)
        // The reported point moves with the finger from the anchor, not from the touch point.
        val first = movedHandles.first().second
        val last = movedHandles.last().second
        assertThat(last.x).isWithin(1f).of(endAnchor.x + 40f)
        assertThat(last.y - first.y).isWithin(1f).of(30f)
    }

    @Test
    fun `test that the reported point follows the finger while the handle moves`() {
        setContent()
        val endHandle = composeTestRule.onNodeWithTag(PDF_SELECTION_END_HANDLE_TAG)
        endHandle.performTouchInput {
            down(center)
            moveBy(Offset(0f, 80f))
        }
        val first = movedHandles.last().second

        // The selection grows and its anchor moves under the finger, as the ViewModel does.
        geometry.value = PdfSelectionGeometry(start = startAnchor, end = endAnchor + Offset(60f, 0f))
        composeTestRule.waitForIdle()
        endHandle.performTouchInput {
            moveBy(Offset(20f, 0f))
            up()
        }

        val last = movedHandles.last().second
        assertThat(last.x - first.x).isWithin(1f).of(20f)
        assertThat(last.y - first.y).isWithin(1f).of(0f)
    }

    @Test
    fun `test that dragging the start handle reports the start handle`() {
        setContent()

        composeTestRule.onNodeWithTag(PDF_SELECTION_START_HANDLE_TAG).performTouchInput {
            down(center)
            moveBy(Offset(0f, -80f))
            up()
        }

        assertThat(movedHandles).isNotEmpty()
        assertThat(movedHandles.map { it.first }.distinct()).containsExactly(SelectionHandle.Start)
    }

    @Test
    fun `test that a handle whose page is not displayed is hidden`() {
        geometry.value = PdfSelectionGeometry(start = null, end = endAnchor)
        setContent()

        composeTestRule.onNodeWithTag(PDF_SELECTION_START_HANDLE_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(PDF_SELECTION_END_HANDLE_TAG).assertExists()
    }

    @Test
    fun `test that the dragged handle stays composed when its anchor leaves the screen`() {
        setContent()
        val endHandle = composeTestRule.onNodeWithTag(PDF_SELECTION_END_HANDLE_TAG)
        endHandle.performTouchInput {
            down(center)
            moveBy(Offset(0f, 80f))
        }

        geometry.value = PdfSelectionGeometry(start = startAnchor, end = null)
        composeTestRule.waitForIdle()
        endHandle.assertExists()
        val movesBefore = movedHandles.size
        endHandle.performTouchInput {
            moveBy(Offset(0f, 40f))
            up()
        }

        assertThat(movedHandles.size).isGreaterThan(movesBefore)
        composeTestRule.onNodeWithTag(PDF_SELECTION_END_HANDLE_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the toolbar offers copy and select all for the selection`() {
        setContent()
        composeTestRule.waitForIdle()

        assertThat(toolbar.status).isEqualTo(TextToolbarStatus.Shown)
        assertThat(toolbar.rect).isNotNull()
        toolbar.onCopyRequested?.invoke()
        toolbar.onSelectAllRequested?.invoke()
        assertThat(copyRequests).isEqualTo(1)
        assertThat(selectAllRequests).isEqualTo(1)
    }

    @Test
    fun `test that the toolbar hides select all when the selection covers its pages`() {
        selection.value = firstSelection.copy(
            start = firstSelection.pagesStart,
            end = firstSelection.pagesEnd,
        )
        setContent()
        composeTestRule.waitForIdle()

        assertThat(toolbar.status).isEqualTo(TextToolbarStatus.Shown)
        assertThat(toolbar.onCopyRequested).isNotNull()
        assertThat(toolbar.onSelectAllRequested).isNull()
    }

    @Test
    fun `test that the toolbar shows select all when the selection stops covering its pages`() {
        selection.value = firstSelection.copy(
            start = firstSelection.pagesStart,
            end = firstSelection.pagesEnd,
        )
        setContent()
        composeTestRule.waitForIdle()

        selection.value = firstSelection
        composeTestRule.waitForIdle()

        assertThat(toolbar.status).isEqualTo(TextToolbarStatus.Shown)
        assertThat(toolbar.onSelectAllRequested).isNotNull()
    }

    @Test
    fun `test that the toolbar hides while the page scrolls and shows again after it settles`() {
        setContent()
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.autoAdvance = false

        scroll()
        composeTestRule.mainClock.advanceTimeBy(100)
        assertThat(toolbar.status).isEqualTo(TextToolbarStatus.Hidden)

        scroll()
        composeTestRule.mainClock.advanceTimeBy(200)
        assertThat(toolbar.status).isEqualTo(TextToolbarStatus.Hidden)

        composeTestRule.mainClock.advanceTimeBy(200)
        assertThat(toolbar.status).isEqualTo(TextToolbarStatus.Shown)
    }

    @Test
    fun `test that the toolbar shows again after an action that keeps the selection`() {
        setContent()
        composeTestRule.waitForIdle()

        // The system toolbar closes itself when an item is tapped.
        val onSelectAll = toolbar.onSelectAllRequested
        toolbar.hide()
        onSelectAll?.invoke()
        Snapshot.sendApplyNotifications()
        composeTestRule.mainClock.advanceTimeBy(200)

        assertThat(selectAllRequests).isEqualTo(1)
        assertThat(toolbar.status).isEqualTo(TextToolbarStatus.Shown)
    }

    @Test
    fun `test that the toolbar stays hidden after an action until the selection changes`() {
        setContent()
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.autoAdvance = false

        val onSelectAll = toolbar.onSelectAllRequested
        toolbar.hide()
        onSelectAll?.invoke()
        advanceFrames(2)
        val statusBeforeResult = toolbar.status
        selection.value = firstSelection.copy(start = PdfTextPosition(0, 0))
        toolbarBounds.value = Rect(20f, 200f, 400f, 300f)
        advanceFrames(3)

        assertThat(statusBeforeResult).isEqualTo(TextToolbarStatus.Hidden)
        assertThat(toolbar.status).isEqualTo(TextToolbarStatus.Shown)
        assertThat(toolbar.rect?.left).isWithin(1f).of(pageOrigin().x + 20f)
    }

    @Test
    fun `test that the toolbar stays hidden for a moment after an action that keeps the selection`() {
        setContent()
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.autoAdvance = false

        val onCopy = toolbar.onCopyRequested
        toolbar.hide()
        onCopy?.invoke()
        Snapshot.sendApplyNotifications()
        composeTestRule.mainClock.advanceTimeBy(100)
        val statusSoonAfter = toolbar.status
        composeTestRule.mainClock.advanceTimeBy(100)

        assertThat(statusSoonAfter).isEqualTo(TextToolbarStatus.Hidden)
        assertThat(toolbar.status).isEqualTo(TextToolbarStatus.Shown)
    }

    @Test
    fun `test that the toolbar is hidden while a handle move is pending`() {
        isMovePending.value = true
        setContent()
        composeTestRule.waitForIdle()
        val statusWhilePending = toolbar.status

        isMovePending.value = false
        composeTestRule.waitForIdle()

        assertThat(statusWhilePending).isEqualTo(TextToolbarStatus.Hidden)
        assertThat(toolbar.status).isEqualTo(TextToolbarStatus.Shown)
    }

    @Test
    fun `test that the toolbar moves when the selection bounds change without a scroll`() {
        setContent()
        composeTestRule.waitForIdle()

        toolbarBounds.value = Rect(100f, 380f, 400f, 420f)
        composeTestRule.waitForIdle()

        assertThat(toolbar.status).isEqualTo(TextToolbarStatus.Shown)
        assertThat(toolbar.rect?.bottom).isWithin(1f).of(pageOrigin().y + 420f)
    }

    @Test
    fun `test that the toolbar is hidden when the selection is only under the top bar`() {
        contentPadding.value = PaddingValues(top = 200.dp)
        toolbarBounds.value = Rect(100f, 20f, 400f, 60f)
        setContent()
        composeTestRule.waitForIdle()

        assertThat(toolbar.status).isEqualTo(TextToolbarStatus.Hidden)
    }

    @Test
    fun `test that the toolbar shows below a selection just under the top bar`() {
        val barHeight = with(composeTestRule.density) { 100.dp.toPx() }
        contentPadding.value = PaddingValues(top = 100.dp)
        toolbarBounds.value = Rect(100f, barHeight + 10f, 400f, barHeight + 50f)
        geometry.value = PdfSelectionGeometry(start = null, end = null)
        setContent()
        composeTestRule.waitForIdle()

        // A rect from the window top leaves no room above it, so the system places the toolbar below.
        assertThat(toolbar.status).isEqualTo(TextToolbarStatus.Shown)
        assertThat(toolbar.rect?.top).isWithin(1f).of(0f)
        assertThat(toolbar.rect?.bottom).isWithin(1f).of(pageOrigin().y + barHeight + 50f)
    }

    @Test
    fun `test that the toolbar keeps clear of the search bar below the content`() {
        toolbarPadding.value = PaddingValues(bottom = 120.dp)
        setContent()
        composeTestRule.waitForIdle()
        val searchBarTop = overlayHeight() - with(composeTestRule.density) { 120.dp.toPx() }
        toolbarBounds.value = Rect(100f, 300f, 400f, searchBarTop + 40f)
        composeTestRule.waitForIdle()

        assertThat(toolbar.rect?.bottom).isWithin(1f).of(pageOrigin().y + searchBarTop)
    }

    private fun pageOrigin() =
        composeTestRule.onNodeWithTag(PAGE_TAG).fetchSemanticsNode().boundsInRoot.topLeft

    @Test
    fun `test that the toolbar is hidden while a handle is dragged`() {
        setContent()

        composeTestRule.onNodeWithTag(PDF_SELECTION_END_HANDLE_TAG).performTouchInput {
            down(center)
            moveBy(Offset(0f, 80f))
        }
        composeTestRule.waitForIdle()

        assertThat(toolbar.status).isEqualTo(TextToolbarStatus.Hidden)
    }

    /**
     * Moves the finger on [tag] from its centre to [y] in overlay coordinates and keeps it down.
     * The frame clock then runs only through [advanceFrames].
     */
    private fun holdHandleAt(tag: String, y: Float) {
        composeTestRule.mainClock.autoAdvance = false
        val handleBounds = composeTestRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        val origin = composeTestRule.onNodeWithTag(PAGE_TAG).fetchSemanticsNode().boundsInRoot.topLeft
        composeTestRule.onNodeWithTag(tag).performTouchInput {
            down(center)
            dragInTwoSteps(Offset(0f, origin.y + y - handleBounds.center.y))
        }
        advanceFrames(1)
    }

    /**
     * The drag starts where the first step passes the touch slop, so that the second step moves
     * the finger from where the drag started.
     */
    private fun TouchInjectionScope.dragInTwoSteps(distance: Offset) {
        val slopStep = distance * (viewConfiguration.touchSlop + 1f) / distance.getDistance()
        moveBy(slopStep)
        moveBy(distance - slopStep)
    }

    private fun advanceFrames(count: Int) {
        repeat(count) {
            // State written by pointer input reaches composition only after the apply notification.
            Snapshot.sendApplyNotifications()
            composeTestRule.mainClock.advanceTimeByFrame()
        }
    }

    private fun overlayHeight() =
        composeTestRule.onNodeWithTag(PAGE_TAG).fetchSemanticsNode().size.height.toFloat()

    private fun inBottomZone() = overlayHeight() - with(composeTestRule.density) { 8.dp.toPx() }

    @Test
    fun `test that holding the end handle in the bottom zone scrolls down`() {
        stripMoves = { _, _ -> true }
        setContent()

        holdHandleAt(PDF_SELECTION_END_HANDLE_TAG, inBottomZone())
        advanceFrames(5)

        assertThat(scrollSteps).isNotEmpty()
        assertThat(scrollSteps.all { it > 0f }).isTrue()
        assertThat(autoScrollStarts).isEqualTo(1)
        assertThat(autoScrollStops).isEqualTo(0)
    }

    @Test
    fun `test that holding the start handle in the top zone scrolls up`() {
        stripMoves = { _, _ -> true }
        setContent()

        holdHandleAt(PDF_SELECTION_START_HANDLE_TAG, with(composeTestRule.density) { 8.dp.toPx() })
        advanceFrames(5)

        assertThat(scrollSteps).isNotEmpty()
        assertThat(scrollSteps.all { it < 0f }).isTrue()
        assertThat(autoScrollStarts).isEqualTo(1)
    }

    @Test
    fun `test that auto scroll re-reports the handle position after each step`() {
        stripMoves = { _, _ -> true }
        setContent()
        holdHandleAt(PDF_SELECTION_END_HANDLE_TAG, inBottomZone())
        val dragReport = movedHandles.last()
        val stepsBefore = scrollSteps.size
        val reportsBefore = movedHandles.size

        advanceFrames(5)

        val steps = scrollSteps.size - stepsBefore
        assertThat(steps).isAtLeast(4)
        val loopReports = movedHandles.drop(reportsBefore)
        assertThat(loopReports).hasSize(steps)
        // The finger does not move, so every step reports the point of the last drag event.
        assertThat(loopReports.distinct()).containsExactly(dragReport)
    }

    @Test
    fun `test that auto scroll stops when the handle leaves the zone`() {
        stripMoves = { _, _ -> true }
        setContent()
        holdHandleAt(PDF_SELECTION_END_HANDLE_TAG, inBottomZone())
        advanceFrames(3)

        composeTestRule.onNodeWithTag(PDF_SELECTION_END_HANDLE_TAG).performTouchInput {
            moveBy(Offset(0f, -overlayHeight() / 2))
        }
        advanceFrames(2)
        val steps = scrollSteps.size
        advanceFrames(5)

        assertThat(steps).isGreaterThan(0)
        assertThat(scrollSteps).hasSize(steps)
        assertThat(autoScrollStops).isEqualTo(1)
    }

    @Test
    fun `test that auto scroll stops when the finger lifts`() {
        stripMoves = { _, _ -> true }
        setContent()
        holdHandleAt(PDF_SELECTION_END_HANDLE_TAG, inBottomZone())
        advanceFrames(3)

        composeTestRule.onNodeWithTag(PDF_SELECTION_END_HANDLE_TAG).performTouchInput { up() }
        advanceFrames(2)
        val steps = scrollSteps.size
        advanceFrames(5)

        assertThat(steps).isGreaterThan(0)
        assertThat(scrollSteps).hasSize(steps)
        assertThat(autoScrollStops).isEqualTo(1)
    }

    @Test
    fun `test that auto scroll stops at the end of the document`() {
        stripMoves = { step, _ -> step <= 2 }
        setContent()

        holdHandleAt(PDF_SELECTION_END_HANDLE_TAG, inBottomZone())
        advanceFrames(10)

        // Two steps move the strip, and the third one finds it at the end.
        assertThat(scrollSteps).hasSize(3)
        assertThat(autoScrollStops).isEqualTo(1)
    }

    @Test
    fun `test that auto scroll does not restart while the finger moves inside the zone`() {
        stripMoves = { _, _ -> true }
        setContent()
        holdHandleAt(PDF_SELECTION_END_HANDLE_TAG, inBottomZone())

        repeat(3) {
            composeTestRule.onNodeWithTag(PDF_SELECTION_END_HANDLE_TAG).performTouchInput {
                moveBy(Offset(0f, 2f))
            }
            advanceFrames(2)
        }

        assertThat(scrollSteps.size).isAtLeast(4)
        assertThat(autoScrollStarts).isEqualTo(1)
        assertThat(autoScrollStops).isEqualTo(0)
    }

    @Test
    fun `test that auto scroll starts again in the other zone after the document end`() {
        stripMoves = { _, dy -> dy < 0f }
        setContent()
        holdHandleAt(PDF_SELECTION_END_HANDLE_TAG, inBottomZone())
        advanceFrames(3)
        assertThat(scrollSteps).hasSize(1)

        composeTestRule.onNodeWithTag(PDF_SELECTION_END_HANDLE_TAG).performTouchInput {
            moveBy(Offset(0f, 4f - inBottomZone()))
        }
        advanceFrames(5)

        assertThat(scrollSteps.size).isGreaterThan(2)
        assertThat(scrollSteps.drop(1).all { it < 0f }).isTrue()
        assertThat(autoScrollStarts).isEqualTo(2)
    }

    @Test
    fun `test that auto scroll stops when the selection is cleared`() {
        stripMoves = { _, _ -> true }
        setContent()
        holdHandleAt(PDF_SELECTION_END_HANDLE_TAG, inBottomZone())
        advanceFrames(3)

        isOverlayShown.value = false
        advanceFrames(2)
        val steps = scrollSteps.size
        advanceFrames(5)

        assertThat(steps).isGreaterThan(0)
        assertThat(scrollSteps).hasSize(steps)
        assertThat(autoScrollStops).isEqualTo(1)
    }

    @Test
    fun `test that the top zone starts below the bars that cover the overlay`() {
        stripMoves = { _, _ -> true }
        contentPadding.value = PaddingValues(top = 100.dp)
        setContent()

        holdHandleAt(PDF_SELECTION_START_HANDLE_TAG, with(composeTestRule.density) { 108.dp.toPx() })
        advanceFrames(5)

        assertThat(scrollSteps).isNotEmpty()
        assertThat(scrollSteps.all { it < 0f }).isTrue()
    }

    @Test
    fun `test that holding a handle on the top bar scrolls up`() {
        stripMoves = { _, _ -> true }
        contentPadding.value = PaddingValues(top = 100.dp)
        setContent()

        holdHandleAt(PDF_SELECTION_START_HANDLE_TAG, with(composeTestRule.density) { 50.dp.toPx() })
        advanceFrames(5)

        assertThat(scrollSteps).isNotEmpty()
        assertThat(scrollSteps.all { it < 0f }).isTrue()
    }

    @Test
    fun `test that the bottom zone ends above the bars that cover the overlay`() {
        stripMoves = { _, _ -> true }
        contentPadding.value = PaddingValues(bottom = 80.dp)
        setContent()

        holdHandleAt(
            PDF_SELECTION_END_HANDLE_TAG,
            overlayHeight() - with(composeTestRule.density) { 88.dp.toPx() },
        )
        advanceFrames(5)

        assertThat(scrollSteps).isNotEmpty()
        assertThat(scrollSteps.all { it > 0f }).isTrue()
    }

    @Test
    fun `test that the bottom zone ends above the search bar below the content`() {
        stripMoves = { _, _ -> true }
        toolbarPadding.value = PaddingValues(bottom = 120.dp)
        setContent()

        holdHandleAt(
            PDF_SELECTION_END_HANDLE_TAG,
            overlayHeight() - with(composeTestRule.density) { 128.dp.toPx() },
        )
        advanceFrames(5)

        assertThat(scrollSteps).isNotEmpty()
        assertThat(scrollSteps.all { it > 0f }).isTrue()
    }

    @Test
    fun `test that the bottom zone ends above the system gesture area`() {
        stripMoves = { _, _ -> true }
        setContent(gestureInsets = WindowInsets(0.dp, 0.dp, 0.dp, 40.dp))

        holdHandleAt(
            PDF_SELECTION_END_HANDLE_TAG,
            overlayHeight() - with(composeTestRule.density) { 56.dp.toPx() },
        )
        advanceFrames(5)

        assertThat(scrollSteps).isNotEmpty()
        assertThat(scrollSteps.all { it > 0f }).isTrue()
    }

    private fun handleBounds(tag: String): Rect {
        val origin = composeTestRule.onNodeWithTag(PAGE_TAG).fetchSemanticsNode().boundsInRoot.topLeft
        return composeTestRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            .translate(-origin)
    }

    @Test
    fun `test that the end handle rests above the system gesture area`() {
        setContent(gestureInsets = WindowInsets(0.dp, 0.dp, 0.dp, 40.dp))
        val density = composeTestRule.density
        geometry.value = PdfSelectionGeometry(
            start = startAnchor,
            end = Offset(endAnchor.x, overlayHeight() - with(density) { 10.dp.toPx() }),
        )
        composeTestRule.waitForIdle()

        assertThat(handleBounds(PDF_SELECTION_END_HANDLE_TAG).bottom)
            .isAtMost(overlayHeight() - with(density) { 40.dp.toPx() } + 1f)
    }

    @Test
    fun `test that the end handle rests above the search bar below the content`() {
        toolbarPadding.value = PaddingValues(bottom = 120.dp)
        setContent(gestureInsets = WindowInsets(0.dp, 0.dp, 0.dp, 40.dp))
        val density = composeTestRule.density
        geometry.value = PdfSelectionGeometry(
            start = startAnchor,
            end = Offset(endAnchor.x, overlayHeight() - with(density) { 60.dp.toPx() }),
        )
        composeTestRule.waitForIdle()

        assertThat(handleBounds(PDF_SELECTION_END_HANDLE_TAG).bottom)
            .isAtMost(overlayHeight() - with(density) { 120.dp.toPx() } + 1f)
    }

    @Test
    fun `test that a start handle in the top system gesture area stays at its anchor`() {
        setContent(gestureInsets = WindowInsets(0.dp, 30.dp, 0.dp, 0.dp))
        val density = composeTestRule.density
        geometry.value = PdfSelectionGeometry(
            start = Offset(startAnchor.x, with(density) { 10.dp.toPx() }),
            end = endAnchor,
        )
        composeTestRule.waitForIdle()

        assertThat(handleBounds(PDF_SELECTION_START_HANDLE_TAG).top)
            .isWithin(1f).of(with(density) { 10.dp.toPx() })
    }

    @Test
    fun `test that the toolbar shows beside the handles as well as the selection`() {
        setContent()
        composeTestRule.waitForIdle()

        val startBounds = handleBounds(PDF_SELECTION_START_HANDLE_TAG)
        val endBounds = handleBounds(PDF_SELECTION_END_HANDLE_TAG)
        val origin = composeTestRule.onNodeWithTag(PAGE_TAG).fetchSemanticsNode().boundsInRoot.topLeft
        val shown = toolbar.rect?.translate(-origin)
        assertThat(shown?.contains(startBounds.center)).isTrue()
        assertThat(shown?.contains(endBounds.center)).isTrue()
        assertThat(shown?.bottom).isWithin(1f).of(maxOf(startBounds.bottom, endBounds.bottom))
    }

    @Test
    fun `test that a handle drawn above the gesture area reports the point at its anchor during a drag`() {
        setContent(gestureInsets = WindowInsets(0.dp, 0.dp, 0.dp, 40.dp))
        val density = composeTestRule.density
        val anchor = Offset(endAnchor.x, overlayHeight() - with(density) { 10.dp.toPx() })
        geometry.value = PdfSelectionGeometry(start = startAnchor, end = anchor)
        composeTestRule.waitForIdle()
        val rise = with(density) { 2.dp.toPx() }
        val distance = with(density) { 200.dp.toPx() }
        var touchSlop = 0f

        composeTestRule.onNodeWithTag(PDF_SELECTION_END_HANDLE_TAG).performTouchInput {
            touchSlop = viewConfiguration.touchSlop
            down(center)
            dragInTwoSteps(Offset(0f, -distance))
        }
        composeTestRule.waitForIdle()

        // The reported point keeps its distance from where the finger touched down, so the
        // selection never jumps.
        assertThat(movedHandles.first().second.y).isWithin(1f).of(anchor.y - rise - touchSlop - 1f)
        assertThat(movedHandles.last().second.y).isWithin(1f).of(anchor.y - rise - distance)
    }

    @Test
    fun `test that auto scroll goes on when the bars hide during the drag`() {
        stripMoves = { _, _ -> true }
        contentPadding.value = PaddingValues(bottom = 80.dp)
        setContent()
        holdHandleAt(
            PDF_SELECTION_END_HANDLE_TAG,
            overlayHeight() - with(composeTestRule.density) { 88.dp.toPx() },
        )
        advanceFrames(3)

        contentPadding.value = PaddingValues()
        advanceFrames(2)
        val steps = scrollSteps.size
        advanceFrames(3)

        assertThat(steps).isGreaterThan(0)
        assertThat(scrollSteps.size).isGreaterThan(steps)
        assertThat(autoScrollStarts).isEqualTo(1)
        assertThat(autoScrollStops).isEqualTo(0)
    }

    /**
     * Puts the end anchor [anchorHeight] above the bottom, so that the end handle is in the
     * bottom zone, and drags the handle by [dy] from there.
     */
    private fun dragEndHandleFromBottomZone(anchorHeight: Dp, dy: Dp) {
        val density = composeTestRule.density
        geometry.value = PdfSelectionGeometry(
            start = startAnchor,
            end = Offset(endAnchor.x, overlayHeight() - with(density) { anchorHeight.toPx() }),
        )
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithTag(PDF_SELECTION_END_HANDLE_TAG).performTouchInput {
            down(center)
            dragInTwoSteps(Offset(0f, with(density) { dy.toPx() }))
        }
        advanceFrames(6)
    }

    @Test
    fun `test that auto scroll does not start when a handle in the zone moves away from the edge`() {
        stripMoves = { _, _ -> true }
        setContent()

        dragEndHandleFromBottomZone(anchorHeight = 40.dp, dy = (-24).dp)

        assertThat(movedHandles).isNotEmpty()
        assertThat(scrollSteps).isEmpty()
        assertThat(autoScrollStarts).isEqualTo(0)
    }

    @Test
    fun `test that auto scroll starts when a handle in the zone moves towards the edge`() {
        stripMoves = { _, _ -> true }
        setContent()

        dragEndHandleFromBottomZone(anchorHeight = 60.dp, dy = 24.dp)

        assertThat(scrollSteps).isNotEmpty()
        assertThat(scrollSteps.all { it > 0f }).isTrue()
    }

    /**
     * Drags the end handle and makes the selection swap as the ViewModel does when the end passes
     * the start: the start moves to [newStart] and the old start becomes the end.
     */
    private fun dragEndHandleAndSwap(newStart: Offset) {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithTag(PDF_SELECTION_END_HANDLE_TAG).performTouchInput {
            down(center)
            dragInTwoSteps(Offset(-80f, 0f))
        }
        advanceFrames(1)
        selection.value = firstSelection.copy(
            start = PdfTextPosition(0, 0),
            end = PdfTextPosition(0, 1),
        )
        geometry.value = PdfSelectionGeometry(start = newStart, end = startAnchor)
        advanceFrames(2)
    }

    @Test
    fun `test that the dragged handle shows and reports the start after the handles swap`() {
        setContent()
        val newStart = Offset(250f, 340f)

        dragEndHandleAndSwap(newStart)
        composeTestRule.onNodeWithTag(PDF_SELECTION_START_HANDLE_TAG).performTouchInput {
            moveBy(Offset(-4f, 0f))
        }
        advanceFrames(1)

        // The start handle ends at its anchor, and the end handle starts at the old start.
        val touchTarget = with(composeTestRule.density) { 44.dp.toPx() }
        val start = handleBounds(PDF_SELECTION_START_HANDLE_TAG)
        val end = handleBounds(PDF_SELECTION_END_HANDLE_TAG)
        assertThat(start.right).isWithin(1f).of(newStart.x)
        assertThat(start.left).isWithin(1f).of(newStart.x - touchTarget)
        assertThat(end.left).isWithin(1f).of(startAnchor.x)
        assertThat(movedHandles.last().first).isEqualTo(SelectionHandle.Start)
        // The end that the drag did not hold stays the anchor of every move.
        assertThat(movedAnchors.distinct())
            .containsExactly(SelectionDragAnchor(firstSelection.start, isStart = true))
    }

    @Test
    fun `test that auto scroll reports the start after the handles swap`() {
        stripMoves = { _, _ -> true }
        setContent()

        dragEndHandleAndSwap(Offset(250f, 340f))
        val reportsBefore = movedHandles.size
        // The finger is at the centre of the end handle, which hangs from y 300.
        val (fingerY, topZoneY) = with(composeTestRule.density) {
            300f + 22.dp.toPx() to 8.dp.toPx()
        }
        composeTestRule.onNodeWithTag(PDF_SELECTION_START_HANDLE_TAG).performTouchInput {
            moveBy(Offset(0f, topZoneY - fingerY))
        }
        advanceFrames(5)

        assertThat(scrollSteps).isNotEmpty()
        assertThat(scrollSteps.all { it < 0f }).isTrue()
        assertThat(movedHandles.drop(reportsBefore).map { it.first }.distinct())
            .containsExactly(SelectionHandle.Start)
    }

    /**
     * Drags [tag] from the centre of its handle to the finger height [fingerY], first sideways
     * past the touch slop when [isSidewaysFirst], else straight down, and lifts the finger.
     * Returns the last point that the drag reported.
     */
    private fun dragHandleToHeight(tag: String, fingerY: Float, isSidewaysFirst: Boolean): Offset {
        val handleCentre = composeTestRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.center
        val origin = composeTestRule.onNodeWithTag(PAGE_TAG).fetchSemanticsNode().boundsInRoot.topLeft
        composeTestRule.onNodeWithTag(tag).performTouchInput {
            val slopStep = viewConfiguration.touchSlop + 1f
            down(center)
            if (isSidewaysFirst) moveBy(Offset(slopStep, 0f))
            moveBy(Offset(0f, origin.y + fingerY - handleCentre.y))
            up()
        }
        composeTestRule.waitForIdle()
        return movedHandles.last().second
    }

    @Test
    fun `test that the start and the end handle report the same height for the same finger height`() {
        setContent()
        val fingerY = with(composeTestRule.density) { 100.dp.toPx() } + 300f

        val fromStart = dragHandleToHeight(
            PDF_SELECTION_START_HANDLE_TAG,
            fingerY,
            isSidewaysFirst = true,
        )
        val fromEnd = dragHandleToHeight(
            PDF_SELECTION_END_HANDLE_TAG,
            fingerY,
            isSidewaysFirst = false,
        )

        assertThat(fromStart.y).isWithin(0.5f).of(fromEnd.y)
    }

    @Test
    fun `test that both handles report from the middle of their line`() {
        setContent()
        geometry.value = PdfSelectionGeometry(
            start = startAnchor,
            end = endAnchor,
            startHit = Offset(startAnchor.x, 290f),
            endHit = Offset(endAnchor.x, 290f),
        )
        composeTestRule.waitForIdle()
        val fingerY = with(composeTestRule.density) { 100.dp.toPx() } + 300f
        val handleCentreY = handleBounds(PDF_SELECTION_START_HANDLE_TAG).center.y

        val fromStart = dragHandleToHeight(PDF_SELECTION_START_HANDLE_TAG, fingerY, true)
        val fromEnd = dragHandleToHeight(PDF_SELECTION_END_HANDLE_TAG, fingerY, false)

        assertThat(fromStart.y).isWithin(0.5f).of(290f + fingerY - handleCentreY)
        assertThat(fromEnd.y).isWithin(0.5f).of(fromStart.y)
    }

    @Test
    fun `test that a held handle reports its point again when the document scrolls under it`() {
        setContent()
        holdHandleAt(PDF_SELECTION_END_HANDLE_TAG, overlayHeight() / 2)
        val dragReport = movedHandles.last()
        val reportsBefore = movedHandles.size

        scroll()
        advanceFrames(1)
        scroll()
        advanceFrames(1)

        assertThat(movedHandles.drop(reportsBefore)).containsExactly(dragReport, dragReport)
    }

    @Test
    fun `test that a scroll reports no point when no handle is dragged`() {
        setContent()
        composeTestRule.waitForIdle()

        scroll()
        composeTestRule.waitForIdle()

        assertThat(movedHandles).isEmpty()
    }

    @Test
    fun `test that auto scroll reports each step once when the step is a scroll frame`() {
        stripMoves = { _, _ -> true }
        stripStepTicks = true
        setContent()
        holdHandleAt(PDF_SELECTION_END_HANDLE_TAG, inBottomZone())
        val stepsBefore = scrollSteps.size
        val reportsBefore = movedHandles.size

        advanceFrames(5)

        assertThat(movedHandles.size - reportsBefore).isEqualTo(scrollSteps.size - stepsBefore)
    }

    @Test
    fun `test that the other handle is ignored while a handle is dragged`() {
        stripMoves = { _, _ -> true }
        setContent()
        holdHandleAt(PDF_SELECTION_END_HANDLE_TAG, inBottomZone())
        advanceFrames(2)

        composeTestRule.onNodeWithTag(PDF_SELECTION_START_HANDLE_TAG).performTouchInput {
            down(SECOND_POINTER_ID, center)
            moveBy(SECOND_POINTER_ID, Offset(0f, -80f))
            up(SECOND_POINTER_ID)
        }
        advanceFrames(3)

        assertThat(movedHandles.map { it.first }.distinct()).containsExactly(SelectionHandle.End)
        assertThat(autoScrollStarts).isEqualTo(1)
        assertThat(autoScrollStops).isEqualTo(0)
    }

    private class FakeTextToolbar : TextToolbar {
        override var status: TextToolbarStatus = TextToolbarStatus.Hidden
        var rect: Rect? = null
        var onCopyRequested: (() -> Unit)? = null
        var onSelectAllRequested: (() -> Unit)? = null

        override fun showMenu(
            rect: Rect,
            onCopyRequested: (() -> Unit)?,
            onPasteRequested: (() -> Unit)?,
            onCutRequested: (() -> Unit)?,
            onSelectAllRequested: (() -> Unit)?,
        ) {
            status = TextToolbarStatus.Shown
            this.rect = rect
            this.onCopyRequested = onCopyRequested
            this.onSelectAllRequested = onSelectAllRequested
        }

        override fun hide() {
            status = TextToolbarStatus.Hidden
        }
    }

    private companion object {
        const val PAGE_TAG = "pdf_text_selection_overlay_test:page"
        const val SECOND_POINTER_ID = 1
    }
}
