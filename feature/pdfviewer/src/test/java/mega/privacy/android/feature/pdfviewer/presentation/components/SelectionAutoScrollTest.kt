package mega.privacy.android.feature.pdfviewer.presentation.components

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class SelectionAutoScrollTest {

    private fun velocity(pointerY: Float, dragStartY: Float = MIDDLE) = autoScrollVelocity(
        pointerY = pointerY,
        dragStartY = dragStartY,
        viewportTop = VIEWPORT_TOP,
        viewportBottom = VIEWPORT_BOTTOM,
        edgeZonePx = EDGE_ZONE,
        maxSpeedPxPerSecond = MAX_SPEED,
    )

    @Test
    fun `test that autoScrollVelocity is zero outside the edge zones`() {
        assertThat(velocity(VIEWPORT_TOP + EDGE_ZONE)).isEqualTo(0f)
        assertThat(velocity(500f)).isEqualTo(0f)
        assertThat(velocity(VIEWPORT_BOTTOM - EDGE_ZONE)).isEqualTo(0f)
    }

    @Test
    fun `test that autoScrollVelocity is negative in the top zone`() {
        assertThat(velocity(VIEWPORT_TOP + EDGE_ZONE - 1f)).isLessThan(0f)
        assertThat(velocity(VIEWPORT_TOP + 10f)).isLessThan(0f)
    }

    @Test
    fun `test that autoScrollVelocity is positive in the bottom zone`() {
        assertThat(velocity(VIEWPORT_BOTTOM - EDGE_ZONE + 1f)).isGreaterThan(0f)
        assertThat(velocity(VIEWPORT_BOTTOM - 10f)).isGreaterThan(0f)
    }

    @Test
    fun `test that autoScrollVelocity grows with the depth into the zone`() {
        assertThat(velocity(VIEWPORT_BOTTOM - EDGE_ZONE / 4)).isWithin(0.01f).of(MAX_SPEED * 3 / 4)
        assertThat(velocity(VIEWPORT_BOTTOM - EDGE_ZONE / 2)).isWithin(0.01f).of(MAX_SPEED / 2)
        assertThat(velocity(VIEWPORT_TOP + EDGE_ZONE / 2)).isWithin(0.01f).of(-MAX_SPEED / 2)
        assertThat(velocity(VIEWPORT_TOP + EDGE_ZONE / 4)).isWithin(0.01f).of(-MAX_SPEED * 3 / 4)
        assertThat(velocity(VIEWPORT_BOTTOM)).isWithin(0.01f).of(MAX_SPEED)
        assertThat(velocity(VIEWPORT_TOP)).isWithin(0.01f).of(-MAX_SPEED)
    }

    @Test
    fun `test that autoScrollVelocity is capped at the maximum speed beyond the edge`() {
        assertThat(velocity(VIEWPORT_BOTTOM + 500f)).isEqualTo(MAX_SPEED)
        assertThat(velocity(VIEWPORT_TOP - 500f)).isEqualTo(-MAX_SPEED)
    }

    @Test
    fun `test that autoScrollVelocity is zero in a zone until the pointer is deeper than the drag start`() {
        val inBottomZone = VIEWPORT_BOTTOM - EDGE_ZONE / 2
        val inTopZone = VIEWPORT_TOP + EDGE_ZONE / 2

        assertThat(velocity(inBottomZone, dragStartY = inBottomZone)).isEqualTo(0f)
        assertThat(velocity(inBottomZone, dragStartY = inBottomZone + 10f)).isEqualTo(0f)
        assertThat(velocity(inBottomZone, dragStartY = inBottomZone - 10f)).isGreaterThan(0f)
        assertThat(velocity(inTopZone, dragStartY = inTopZone)).isEqualTo(0f)
        assertThat(velocity(inTopZone, dragStartY = inTopZone - 10f)).isEqualTo(0f)
        assertThat(velocity(inTopZone, dragStartY = inTopZone + 10f)).isLessThan(0f)
    }

    private companion object {
        const val MIDDLE = 600f
        const val VIEWPORT_TOP = 100f
        const val VIEWPORT_BOTTOM = 1100f
        const val EDGE_ZONE = 100f
        const val MAX_SPEED = 3000f
    }
}
