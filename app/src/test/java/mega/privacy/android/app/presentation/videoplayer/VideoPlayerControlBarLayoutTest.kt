package mega.privacy.android.app.presentation.videoplayer

import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.view.isVisible
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.R
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Guards the one property the shuffle button must not break: while the shuffle feature flag is
 * off the button is gone, and the controls that were there before it keep the positions they had.
 *
 * Measured rather than eyeballed. The positions come out of a real measure/layout pass, so a
 * constraint wired to the wrong neighbour, or a gone view that still takes space, fails here
 * instead of on a device.
 */
@RunWith(RobolectricTestRunner::class)
class VideoPlayerControlBarLayoutTest {

    private val widthPx = 1080
    private val heightPx = 2400

    private fun layout(landscape: Boolean = false): View {
        val context = ContextThemeWrapper(
            RuntimeEnvironment.getApplication(),
            R.style.Theme_Mega,
        )
        val root = LayoutInflater.from(context)
            .inflate(R.layout.video_player_control_revamp, null, false)
        val w = if (landscape) heightPx else widthPx
        val h = if (landscape) widthPx else heightPx
        root.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, w, h)
        return root
    }

    private fun View.button(id: Int) = findViewById<View>(id)

    @Test
    fun `test that the shuffle button is gone by default`() {
        val root = layout()

        val shuffle = root.findViewById<ImageButton>(R.id.shuffle_toggle)

        // The layout, not the controller, is what a player with the flag off ever applies: the
        // controller never touches the button in that case.
        assertThat(shuffle).isNotNull()
        assertThat(shuffle.isVisible).isFalse()
        assertThat(shuffle.width).isEqualTo(0)
    }

    @Test
    fun `test that the other controls tile the full width while shuffle is gone`() {
        val root = layout()

        val ids = listOf(
            R.id.speed_playback,
            R.id.repeat_toggle,
            R.id.device_rotated,
            R.id.full_screen,
            R.id.more_option,
        )
        val bars = ids.map { root.button(it) }

        // A spread chain of five equal weights. A sixth member that still claimed a share would
        // shrink every one of these, which is exactly the regression this test exists for.
        val widths = bars.map { it.width }.toSet()
        assertThat(widths).hasSize(1)

        // Edge to edge, left to right, in the order the design lists them.
        // Against the row's own parent, not the root: they happen to be the same width today,
        // and a margin added to the row later would fail this for a reason unrelated to shuffle.
        val rowWidth = (bars.first().parent as View).width
        assertThat(bars.first().left).isEqualTo(0)
        assertThat(bars.last().right).isEqualTo(rowWidth)
        bars.zipWithNext().forEach { (left, right) ->
            assertThat(right.left).isEqualTo(left.right)
        }
    }

    @Test
    fun `test that shuffle sits between speed and repeat once it is shown`() {
        val root = layout()
        root.findViewById<ImageButton>(R.id.shuffle_toggle).isVisible = true
        root.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, widthPx, heightPx)

        val speed = root.button(R.id.speed_playback)
        val shuffle = root.button(R.id.shuffle_toggle)
        val repeat = root.button(R.id.repeat_toggle)

        // The design puts shuffle second, between the speed and repeat controls.
        assertThat(shuffle.left).isEqualTo(speed.right)
        assertThat(repeat.left).isEqualTo(shuffle.right)
        assertThat(shuffle.width).isGreaterThan(0)
    }

    @Config(qualifiers = "land")
    @Test
    fun `test that the landscape controls keep their positions while shuffle is gone`() {
        val root = layout(landscape = true)

        val speed = root.button(R.id.speed_playback)
        val repeat = root.button(R.id.repeat_toggle)
        val shuffle = root.findViewById<ImageButton>(R.id.shuffle_toggle)

        assertThat(shuffle.isVisible).isFalse()

        // Proves the landscape layout is the one under test: there speed_playback is a fixed
        // 52dp, while the portrait file gives it 0dp and a chain weight. Without this the test
        // would quietly pass against the portrait layout and assert nothing about landscape.
        val fiftyTwoDp = (52 * root.resources.displayMetrics.density).toInt()
        assertThat(speed.width).isEqualTo(fiftyTwoDp)

        // Landscape is a right-aligned sequence with 5dp gaps rather than a weighted chain. The
        // gap has to survive the gone button sitting between these two.
        val gapPx = (5 * root.resources.displayMetrics.density).toInt()
        assertThat(repeat.left - speed.right).isEqualTo(gapPx)
    }

    @Config(qualifiers = "land")
    @Test
    fun `test that shuffle sits between speed and repeat in landscape once it is shown`() {
        val root = layout(landscape = true)
        root.findViewById<ImageButton>(R.id.shuffle_toggle).isVisible = true
        root.measure(
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, heightPx, widthPx)

        val speed = root.button(R.id.speed_playback)
        val shuffle = root.button(R.id.shuffle_toggle)
        val repeat = root.button(R.id.repeat_toggle)

        // Landscape wires the row differently from portrait, so the order it produces has to be
        // asserted separately. A constraint pointed at the wrong neighbour passes the gone case
        // and only shows up here.
        val gapPx = (5 * root.resources.displayMetrics.density).toInt()
        assertThat(shuffle.left - speed.right).isEqualTo(gapPx)
        assertThat(repeat.left - shuffle.right).isEqualTo(gapPx)
    }
}
