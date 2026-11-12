package mega.privacy.android.feature.pdfviewer.presentation.components

import android.graphics.PointF
import android.graphics.RectF
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextPosition
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextSelection
import mega.privacy.android.feature.pdfviewer.presentation.model.SelectionHandle
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PdfTextSelectionOverlayTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val selection = PdfTextSelection(
        start = PdfTextPosition(0, 2),
        end = PdfTextPosition(0, 6),
        pageRects = mapOf(0 to listOf(RectF(10f, 30f, 60f, 20f))),
        startAnchor = PointF(10f, 20f),
        endAnchor = PointF(60f, 20f),
    )
    private val startAnchor = Offset(100f, 300f)
    private val endAnchor = Offset(400f, 300f)

    private val geometry: MutableState<PdfSelectionGeometry?> =
        mutableStateOf(PdfSelectionGeometry(start = startAnchor, end = endAnchor))
    private val movedHandles = mutableListOf<Pair<SelectionHandle, Offset>>()
    private val toolbar = FakeTextToolbar()
    private var copyRequests = 0
    private var selectAllRequests = 0
    private val scrollTicks = mutableIntStateOf(0)
    private val toolbarBounds = Rect(100f, 260f, 400f, 300f)

    private fun setContent(
        isSelected: Boolean = true,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalTextToolbar provides toolbar,
                LocalLayoutDirection provides layoutDirection,
            ) {
                Box(modifier = Modifier.fillMaxSize().testTag(PAGE_TAG)) {
                    if (isSelected) {
                        PdfTextSelectionOverlay(
                            selection = selection,
                            geometry = { geometry.value },
                            toolbarBounds = { toolbarBounds },
                            scrollTicks = { scrollTicks.intValue },
                            onHandleMoved = { handle, position -> movedHandles += handle to position },
                            onCopyRequested = { copyRequests++ },
                            onSelectAllRequested = { selectAllRequests++ },
                            modifier = Modifier.fillMaxSize(),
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
        // The bounds move into root coordinates, so only their size is checked.
        assertThat(toolbar.rect?.size).isEqualTo(Rect(100f, 260f, 400f, 300f).size)
        toolbar.onCopyRequested?.invoke()
        toolbar.onSelectAllRequested?.invoke()
        assertThat(copyRequests).isEqualTo(1)
        assertThat(selectAllRequests).isEqualTo(1)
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
        composeTestRule.waitForIdle()

        assertThat(selectAllRequests).isEqualTo(1)
        assertThat(toolbar.status).isEqualTo(TextToolbarStatus.Shown)
    }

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
    }
}
