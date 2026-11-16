package mega.privacy.android.feature.pdfviewer.presentation.components

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class PageRequestTrackerTest {

    @Test
    fun `test that pageToShow returns a newly requested page`() {
        val underTest = PageRequestTracker(lastRequestedPage = 2)

        assertThat(underTest.pageToShow(requestedPage = 4, viewPage = 2)).isEqualTo(4)
    }

    @Test
    fun `test that pageToShow returns null when the view scrolled away from an unchanged request`() {
        val underTest = PageRequestTracker(lastRequestedPage = 8)

        assertThat(underTest.pageToShow(requestedPage = 8, viewPage = 9)).isNull()
        assertThat(underTest.pageToShow(requestedPage = 8, viewPage = 10)).isNull()
    }

    @Test
    fun `test that pageToShow returns null when the view already shows the requested page`() {
        val underTest = PageRequestTracker(lastRequestedPage = 8)

        assertThat(underTest.pageToShow(requestedPage = 9, viewPage = 9)).isNull()
    }

    @Test
    fun `test that pageToShow returns the page that the view left when it is requested again`() {
        val underTest = PageRequestTracker(lastRequestedPage = 8)
        underTest.pageToShow(requestedPage = 9, viewPage = 9)

        assertThat(underTest.pageToShow(requestedPage = 8, viewPage = 9)).isEqualTo(8)
    }
}
