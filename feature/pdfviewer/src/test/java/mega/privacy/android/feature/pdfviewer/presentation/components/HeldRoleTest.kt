package mega.privacy.android.feature.pdfviewer.presentation.components

import android.graphics.PointF
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextPosition
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextSelection
import mega.privacy.android.feature.pdfviewer.presentation.model.SelectionDragAnchor
import mega.privacy.android.feature.pdfviewer.presentation.model.SelectionHandle
import org.junit.jupiter.api.Test

class HeldRoleTest {

    private fun selection(start: Int, end: Int) = PdfTextSelection(
        start = PdfTextPosition(0, start),
        end = PdfTextPosition(0, end),
        pageRects = emptyMap(),
        startAnchor = PointF(),
        endAnchor = PointF(),
        pagesStart = PdfTextPosition(0, 0),
        pagesEnd = PdfTextPosition(0, 9),
    )

    private val startAnchor = SelectionDragAnchor(PdfTextPosition(0, 5), isStart = true)
    private val endAnchor = SelectionDragAnchor(PdfTextPosition(0, 5), isStart = false)

    @Test
    fun `test that heldRoleOf gives the end until the selection passes an anchor that was the start`() {
        assertThat(heldRoleOf(selection(5, 8), startAnchor, SelectionHandle.End))
            .isEqualTo(SelectionHandle.End)
        assertThat(heldRoleOf(selection(2, 4), startAnchor, SelectionHandle.End))
            .isEqualTo(SelectionHandle.Start)
    }

    @Test
    fun `test that heldRoleOf gives the start until the selection passes an anchor that was the end`() {
        assertThat(heldRoleOf(selection(2, 5), endAnchor, SelectionHandle.Start))
            .isEqualTo(SelectionHandle.Start)
        assertThat(heldRoleOf(selection(6, 9), endAnchor, SelectionHandle.Start))
            .isEqualTo(SelectionHandle.End)
    }

    @Test
    fun `test that heldRoleOf gives the dragged handle when the anchor is not an end of the selection`() {
        assertThat(heldRoleOf(selection(3, 8), startAnchor, SelectionHandle.End))
            .isEqualTo(SelectionHandle.End)
        assertThat(heldRoleOf(selection(3, 8), endAnchor, SelectionHandle.Start))
            .isEqualTo(SelectionHandle.Start)
        assertThat(endAnchor.isAnchorOf(selection(3, 8))).isFalse()
    }
}
