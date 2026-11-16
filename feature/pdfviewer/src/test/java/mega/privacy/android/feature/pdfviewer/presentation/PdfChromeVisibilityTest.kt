package mega.privacy.android.feature.pdfviewer.presentation

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class PdfChromeVisibilityTest {

    private val appBarsHidden = PdfChromeVisibility(
        areAppBarsVisible = false,
        areSystemBarsVisible = true,
    )

    @Test
    fun `test that afterTap hides only the app bars when they are shown`() {
        assertThat(PdfChromeVisibility.Shown.afterTap()).isEqualTo(appBarsHidden)
    }

    @Test
    fun `test that afterTap shows all the chrome when the app bars are hidden`() {
        assertThat(appBarsHidden.afterTap()).isEqualTo(PdfChromeVisibility.Shown)
        assertThat(PdfChromeVisibility.Hidden.afterTap()).isEqualTo(PdfChromeVisibility.Shown)
    }

    @Test
    fun `test that afterScroll hides only the app bars`() {
        assertThat(PdfChromeVisibility.Shown.afterScroll(visible = false)).isEqualTo(appBarsHidden)
    }

    @Test
    fun `test that afterScroll keeps hidden system bars hidden`() {
        assertThat(PdfChromeVisibility.Hidden.afterScroll(visible = false))
            .isEqualTo(PdfChromeVisibility.Hidden)
    }

    @Test
    fun `test that afterScroll shows all the chrome`() {
        assertThat(PdfChromeVisibility.Hidden.afterScroll(visible = true))
            .isEqualTo(PdfChromeVisibility.Shown)
        assertThat(appBarsHidden.afterScroll(visible = true)).isEqualTo(PdfChromeVisibility.Shown)
    }

    @Test
    fun `test that afterSystemBarsDelay hides the system bars when the app bars are hidden`() {
        assertThat(appBarsHidden.afterSystemBarsDelay()).isEqualTo(PdfChromeVisibility.Hidden)
    }

    @Test
    fun `test that afterSystemBarsDelay keeps the system bars when the app bars are shown`() {
        assertThat(PdfChromeVisibility.Shown.afterSystemBarsDelay())
            .isEqualTo(PdfChromeVisibility.Shown)
    }

    @Test
    fun `test that isSystemBarsHidePending is true only while the app bars alone are hidden`() {
        assertThat(appBarsHidden.isSystemBarsHidePending).isTrue()
        assertThat(PdfChromeVisibility.Shown.isSystemBarsHidePending).isFalse()
        assertThat(PdfChromeVisibility.Hidden.isSystemBarsHidePending).isFalse()
    }
}
