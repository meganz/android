package mega.privacy.android.feature.pdfviewer.presentation.components

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/**
 * Unit tests for [PdfScrollToHideBehavior].
 */
class PdfScrollToHideBehaviorTest {

    private val underTest = PdfScrollToHideBehavior(minHideFlingSpeed = 2000f)

    @Test
    fun `test that the chrome shows at the top`() {
        assertThat(underTest.onScroll(atTop = true, flingSpeed = 0f, suppressed = false)).isTrue()
    }

    @Test
    fun `test that the chrome shows at the top on a slow fling`() {
        assertThat(underTest.onScroll(atTop = true, flingSpeed = 1999f, suppressed = false)).isTrue()
    }

    @Test
    fun `test that the chrome hides on a fast fling that starts at the top`() {
        underTest.onScroll(atTop = true, flingSpeed = 0f, suppressed = false)

        assertThat(underTest.onScroll(atTop = true, flingSpeed = 5000f, suppressed = false)).isFalse()
    }

    @Test
    fun `test that the chrome shows when a fast fling reaches the top`() {
        underTest.onScroll(atTop = false, flingSpeed = 5000f, suppressed = false)

        assertThat(underTest.onScroll(atTop = true, flingSpeed = 5000f, suppressed = false)).isTrue()
    }

    @Test
    fun `test that the chrome hides on a fast fling at the top after a fling reached the top`() {
        underTest.onScroll(atTop = false, flingSpeed = 5000f, suppressed = false)
        underTest.onScroll(atTop = true, flingSpeed = 5000f, suppressed = false)
        underTest.onScroll(atTop = true, flingSpeed = 0f, suppressed = false)

        assertThat(underTest.onScroll(atTop = true, flingSpeed = 5000f, suppressed = false)).isFalse()
    }

    @Test
    fun `test that the chrome hides on a fast fling away from the top`() {
        assertThat(underTest.onScroll(atTop = false, flingSpeed = 2000f, suppressed = false)).isFalse()
    }

    @Test
    fun `test that the chrome does not change on a slow fling away from the top`() {
        assertThat(underTest.onScroll(atTop = false, flingSpeed = 1999f, suppressed = false)).isNull()
    }

    @Test
    fun `test that the chrome does not change on a drag away from the top`() {
        assertThat(underTest.onScroll(atTop = false, flingSpeed = 0f, suppressed = false)).isNull()
    }

    @Test
    fun `test that a suppressed sample at the top is ignored`() {
        assertThat(underTest.onScroll(atTop = true, flingSpeed = 0f, suppressed = true)).isNull()
    }

    @Test
    fun `test that a suppressed fling away from the top is ignored`() {
        assertThat(underTest.onScroll(atTop = false, flingSpeed = 5000f, suppressed = true)).isNull()
    }
}
