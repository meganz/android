package mega.privacy.android.feature.pdfviewer.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Chrome visibility for the PDF viewer: it shows at the document top and hides on a fling at
 * [minHideFlingSpeed] px/s or faster. A drag or a slower fling does not change it, so that the
 * chrome stays while the user reads slowly down the page, as in Google's PDF viewer. A fast fling
 * that starts at the top hides the chrome even when the document cannot scroll, as in Google's PDF
 * viewer, but a fling that arrives at the top shows it. Fed manual scroll samples because the
 * barteksc PDFView does not dispatch Compose nested-scroll.
 */
@Stable
internal class PdfScrollToHideBehavior(private val minHideFlingSpeed: Float) {

    /**
     * @param atTop true when the document is at its top (derive from `!canScrollVertically(-1)`).
     * @param flingSpeed The release speed of the running fling in px/s, 0 for a drag or an
     *        animation.
     * @param suppressed true to ignore the sample (e.g. scrubbing or pinch-zooming).
     * @return desired visibility, or `null` when it does not change.
     */
    fun onScroll(atTop: Boolean, flingSpeed: Float, suppressed: Boolean): Boolean? {
        if (suppressed) return null
        if (flingSpeed < minHideFlingSpeed) {
            hasFlingLeftTop = false
            return if (atTop) true else null
        }
        if (!atTop) hasFlingLeftTop = true
        return atTop && hasFlingLeftTop
    }

    /** Whether the running fast fling had a sample away from the top. */
    private var hasFlingLeftTop = false
}

@Composable
internal fun rememberPdfScrollToHideBehavior(): PdfScrollToHideBehavior =
    with(LocalDensity.current) {
        val minHideFlingSpeed = MinHideFlingSpeedPerSecond.toPx()
        remember(minHideFlingSpeed) { PdfScrollToHideBehavior(minHideFlingSpeed) }
    }

/**
 * The fling speed, per second, that hides the chrome: above the release speed of a slow reading
 * drag, and below that of a flick.
 */
private val MinHideFlingSpeedPerSecond = 1000.dp
