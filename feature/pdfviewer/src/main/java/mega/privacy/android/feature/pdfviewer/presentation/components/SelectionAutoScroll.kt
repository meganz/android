package mega.privacy.android.feature.pdfviewer.presentation.components

import androidx.compose.ui.unit.dp

/**
 * Scrolls the document while a selection handle is held in an edge zone of the PDF view.
 */
internal interface SelectionAutoScroller {

    /** Called once before the first step, so that a running fling does not fight the steps. */
    fun onStart()

    /**
     * Scrolls the document by [dy] pixels; a positive value moves towards the document end.
     *
     * @return The distance the document moved, in the same direction as [dy]; 0 at that end
     */
    fun scrollBy(dy: Float): Float

    /** Called once when the steps stop, so that the pages in view render at full quality. */
    fun onStop()
}

/**
 * The auto-scroll speed for a held handle, in pixels per second.
 * It is 0 outside the edge zones, and grows linearly with the depth into a zone up to
 * [maxSpeedPxPerSecond] at the viewport edge and beyond. It is negative in the top zone.
 * It is also 0 until the pointer is nearer to the edge than [dragStartY], so that a drag that
 * starts in a zone and moves away from the edge does not scroll the wrong way.
 */
internal fun autoScrollVelocity(
    pointerY: Float,
    dragStartY: Float,
    viewportTop: Float,
    viewportBottom: Float,
    edgeZonePx: Float,
    maxSpeedPxPerSecond: Float,
): Float {
    if (edgeZonePx <= 0f || viewportBottom <= viewportTop) return 0f
    val topDepth = viewportTop + edgeZonePx - pointerY
    val bottomDepth = pointerY - (viewportBottom - edgeZonePx)
    return when {
        topDepth > 0f && topDepth >= bottomDepth -> if (pointerY < dragStartY) {
            -maxSpeedPxPerSecond * (topDepth / edgeZonePx).coerceAtMost(1f)
        } else {
            0f
        }

        bottomDepth > 0f && pointerY > dragStartY ->
            maxSpeedPxPerSecond * (bottomDepth / edgeZonePx).coerceAtMost(1f)

        else -> 0f
    }
}

internal val AutoScrollEdgeZone = 48.dp
internal val AutoScrollMaxSpeedPerSecond = 800.dp
