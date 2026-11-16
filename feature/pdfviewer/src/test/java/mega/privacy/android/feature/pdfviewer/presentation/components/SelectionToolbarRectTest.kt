package mega.privacy.android.feature.pdfviewer.presentation.components

import androidx.compose.ui.geometry.Rect
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class SelectionToolbarRectTest {

    private fun rect(selection: Rect, vararg handles: Rect) = selectionToolbarRect(
        selection = selection,
        handles = handles.toList(),
        contentTop = CONTENT.top,
        contentBottom = CONTENT.bottom,
        windowTop = WINDOW_TOP,
        toolbarClearance = CLEARANCE,
    )

    @Test
    fun `test that selectionToolbarRect covers the selection and its handles`() {
        val selection = Rect(100f, 500f, 400f, 540f)
        val start = Rect(56f, 540f, 100f, 584f)
        val end = Rect(400f, 540f, 444f, 584f)

        assertThat(rect(selection, start, end)).isEqualTo(Rect(56f, 500f, 444f, 584f))
    }

    @Test
    fun `test that selectionToolbarRect covers the end handle below the last line`() {
        val selection = Rect(100f, 1000f, 400f, 1040f)
        val end = Rect(400f, 1040f, 444f, 1084f)

        assertThat(rect(selection, end)?.bottom).isEqualTo(1084f)
    }

    @Test
    fun `test that selectionToolbarRect clips the selection to the content area when it is under the bars`() {
        val selection = Rect(100f, 600f, 400f, 1950f)

        assertThat(rect(selection)).isEqualTo(Rect(100f, 600f, 400f, CONTENT.bottom))
    }

    @Test
    fun `test that selectionToolbarRect clips a handle that is under the bottom bar`() {
        val selection = Rect(100f, 500f, 400f, 1890f)
        val end = Rect(400f, 1890f, 444f, 1934f)

        assertThat(rect(selection, end)).isEqualTo(Rect(100f, 500f, 444f, 1900f))
    }

    @Test
    fun `test that selectionToolbarRect is null when the selection is only under the bars`() {
        val selection = Rect(100f, 10f, 400f, 150f)
        val start = Rect(56f, 150f, 100f, 194f)

        assertThat(rect(selection, start)).isNull()
    }

    @Test
    fun `test that selectionToolbarRect keeps the rect when the toolbar has room above it`() {
        val selection = Rect(100f, 600f, 400f, 640f)

        assertThat(rect(selection)).isEqualTo(selection)
    }

    @Test
    fun `test that selectionToolbarRect starts at the window top when the toolbar has room only below`() {
        val selection = Rect(100f, 220f, 400f, 260f)
        val end = Rect(400f, 260f, 444f, 304f)

        assertThat(rect(selection, end)).isEqualTo(Rect(100f, WINDOW_TOP, 444f, 304f))
    }

    @Test
    fun `test that selectionToolbarRect ends at the highest handle when the toolbar has no room above or below`() {
        val selection = Rect(100f, 30f, 400f, 2000f)
        val start = Rect(56f, 260f, 100f, 304f)

        assertThat(rect(selection, start)).isEqualTo(Rect(56f, WINDOW_TOP, 400f, 304f))
    }

    @Test
    fun `test that selectionToolbarRect ends under every handle near the highest one when the toolbar has no room`() {
        val selection = Rect(56f, 30f, 900f, 2000f)
        val start = Rect(56f, 260f, 100f, 304f)
        val end = Rect(800f, 290f, 844f, 334f)

        assertThat(rect(selection, start, end)).isEqualTo(Rect(56f, WINDOW_TOP, 900f, 334f))
    }

    @Test
    fun `test that selectionToolbarRect starts one toolbar below the content top when the selection is taller than the content`() {
        val selection = Rect(100f, 30f, 400f, 2000f)

        assertThat(rect(selection)).isEqualTo(
            Rect(100f, CONTENT.top + CLEARANCE, 400f, CONTENT.bottom)
        )
    }

    @Test
    fun `test that selectionToolbarRect starts one toolbar below the content top when no handle leaves room below it`() {
        val selection = Rect(100f, 30f, 400f, 2000f)
        val end = Rect(400f, 1820f, 444f, 1864f)

        assertThat(rect(selection, end)?.top).isEqualTo(CONTENT.top + CLEARANCE)
    }

    private companion object {
        const val WINDOW_TOP = -40f
        const val CLEARANCE = 150f
        val CONTENT = Rect(0f, 200f, 1080f, 1900f)
    }
}
