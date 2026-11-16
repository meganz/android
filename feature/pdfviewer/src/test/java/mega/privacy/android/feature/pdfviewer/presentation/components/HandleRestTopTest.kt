package mega.privacy.android.feature.pdfviewer.presentation.components

import androidx.compose.ui.unit.Density
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.core.sharedcomponents.selection.SelectionHandleTouchTarget
import org.junit.jupiter.api.Test

class HandleRestTopTest {

    private val density = Density(1f)
    private val bottomInset = 40f

    @Test
    fun `test that handleRestTop keeps the handle at its anchor when the overlay is not measured`() {
        val top = with(density) { handleRestTop(top = 200f, overlayHeight = 0f, bottomInset) }

        assertThat(top).isEqualTo(200f)
    }

    @Test
    fun `test that handleRestTop keeps the handle at its anchor above the bottom inset`() {
        val top = with(density) { handleRestTop(top = 200f, overlayHeight = 1000f, bottomInset) }

        assertThat(top).isEqualTo(200f)
    }

    @Test
    fun `test that handleRestTop moves the handle above the bottom inset`() {
        val top = with(density) { handleRestTop(top = 990f, overlayHeight = 1000f, bottomInset) }

        assertThat(top).isEqualTo(1000f - 40f - SelectionHandleTouchTarget.value)
    }
}
