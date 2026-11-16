package mega.privacy.android.feature.pdfviewer.presentation.model

import android.graphics.RectF
import kotlin.math.abs

/**
 * A handle point on no character, moved to ([x], [y]) inside the text line [line], in PDF points.
 * [along] is below 0 before the low end of the line on its axis, above 0 past its high end, and
 * 0 within it. [isPastText] is true when the point is outside the band of the line by half a
 * line, or by its distance along, and no line of the column is on its side; [isBeforeText] when,
 * in addition, that side comes first in content order. [isHorizontal]: lines run along x.
 */
internal data class LineSnap(
    val line: Int,
    val isHorizontal: Boolean,
    val x: Float,
    val y: Float,
    val along: Float,
    val isPastText: Boolean,
    val isBeforeText: Boolean,
)

/**
 * The text lines of a page from its text rects in content order: consecutive rects that share a
 * band across the line join into one line, because PDFium splits a line where the font changes.
 */
internal fun textLinesOf(rects: List<RectF>): List<RectF> {
    val isHorizontal = isHorizontalPage(rects)
    val lines = mutableListOf<RectF>()
    for (rect in rects.map { it.normalised() }) {
        val last = lines.lastOrNull()
        if (last != null && sharesBand(last, rect, isHorizontal)) {
            lines[lines.lastIndex] = RectF().apply {
                left = minOf(last.left, rect.left)
                bottom = minOf(last.bottom, rect.bottom)
                right = maxOf(last.right, rect.right)
                top = maxOf(last.top, rect.top)
            }
        } else {
            lines += rect
        }
    }
    return lines
}

/**
 * Moves a point onto the text line beside it. The candidates are the lines of the column under
 * the point: those that overlap, along the line, the nearest line that spans the point. Of these,
 * the line whose band is nearest wins, so a short line beside the point beats a long line above.
 * [lines] are in content order, as [textLinesOf] gives them, with y upwards.
 */
internal fun snapToLine(lines: List<RectF>, x: Float, y: Float): LineSnap? {
    if (lines.isEmpty()) return null
    val frame = Frame(isHorizontal = isHorizontalPage(lines))
    val along = frame.along(x, y)
    val across = frame.across(x, y)
    val indices = lines.indices
    // Beside every line, for example in a page margin, the column is the one nearest along.
    val column = indices
        .filter { along in frame.alongRange(lines[it]) }
        .minByOrNull { distance(across, frame.acrossRange(lines[it])) }
        ?: indices.minWith(
            compareBy(
                { distance(along, frame.alongRange(lines[it])) },
                { distance(across, frame.acrossRange(lines[it])) },
            )
        )
    val columnRange = frame.alongRange(lines[column])
    val candidates = indices.filter { lines[it].overlapsAlong(columnRange, frame) }
    val lineIndex = candidates.minWith(
        compareBy(
            { distance(across, frame.acrossRange(lines[it])) },
            { distance(along, frame.alongRange(lines[it])) },
        )
    )
    val line = lines[lineIndex]
    val alongRange = frame.alongRange(line)
    val acrossRange = frame.acrossRange(line)
    val acrossOffset = signedDistance(across, acrossRange)
    // A point beside an outer line, less than half a line outside its band, is beside the line,
    // so that it snaps to the near line end. Further out it is past the text wherever it is
    // along the line, because the two handles reach a margin at points that differ along it.
    val alongOffset = signedDistance(along, alongRange)
    val besideLimit = minOf(abs(alongOffset), (acrossRange.endInclusive - acrossRange.start) / 2)
    val isPastText = acrossOffset != 0f && abs(acrossOffset) >= besideLimit &&
        candidates.none { other ->
            signedDistance(frame.centreAcross(lines[other]), acrossRange) * acrossOffset > 0f
        }
    // Most steps from one line to the next in content order go the way that the text reads, so
    // turned text needs no glyph angle, and a header drawn last does not turn the page around.
    // Without such steps, for example on a page of one line, the text is taken as upright.
    val steps = candidates.zipWithNext { a, b ->
        frame.centreAcross(lines[b]) - frame.centreAcross(lines[a])
    }
    val downSteps = steps.count { it < 0f }
    val upSteps = steps.count { it > 0f }
    val isOnFirstSide = if (downSteps == upSteps) {
        acrossOffset > 0f
    } else {
        (acrossOffset > 0f) == (downSteps > upSteps)
    }
    val (snappedX, snappedY) = frame.point(
        along = along.coerceIn(alongRange.start, alongRange.endInclusive),
        across = (acrossRange.start + acrossRange.endInclusive) / 2,
    )
    return LineSnap(
        line = lineIndex,
        isHorizontal = frame.isHorizontal,
        x = snappedX,
        y = snappedY,
        along = alongOffset,
        isPastText = isPastText,
        isBeforeText = isPastText && isOnFirstSide,
    )
}

/**
 * The point that a handle drag starts from, for an anchor at ([anchorX], [anchorY]) and the
 * [lines] of its page, both in view coordinates: the middle of the line that holds the anchor
 * across the text, and the anchor itself along it. Null when there is no line.
 */
internal fun lineMiddleAt(lines: List<RectF>, anchorX: Float, anchorY: Float): Pair<Float, Float>? {
    // The list order is content order, which is not the order on screen on every page.
    val line = lines.minByOrNull { line ->
        val left = minOf(line.left, line.right)
        val right = maxOf(line.left, line.right)
        val top = minOf(line.top, line.bottom)
        val bottom = maxOf(line.top, line.bottom)
        maxOf(left - anchorX, 0f, anchorX - right) + maxOf(top - anchorY, 0f, anchorY - bottom)
    } ?: return null
    return if (isHorizontalPage(lines)) {
        anchorX to (line.top + line.bottom) / 2
    } else {
        (line.left + line.right) / 2 to anchorY
    }
}

/** The axes of a page: along its lines and across them. */
private class Frame(val isHorizontal: Boolean) {
    fun along(x: Float, y: Float) = if (isHorizontal) x else y
    fun across(x: Float, y: Float) = if (isHorizontal) y else x
    fun alongRange(rect: RectF) =
        if (isHorizontal) rect.left..rect.right else rect.bottom..rect.top

    fun acrossRange(rect: RectF) =
        if (isHorizontal) rect.bottom..rect.top else rect.left..rect.right

    fun centreAcross(rect: RectF) = acrossRange(rect).let { (it.start + it.endInclusive) / 2 }
    fun point(along: Float, across: Float) =
        if (isHorizontal) along to across else across to along
}

private fun RectF.overlapsAlong(range: ClosedFloatingPointRange<Float>, frame: Frame): Boolean {
    val own = frame.alongRange(this)
    return own.start <= range.endInclusive && range.start <= own.endInclusive
}

/** Most text runs along the x axis, and a page of turned text runs along the y axis. */
private fun isHorizontalPage(rects: List<RectF>): Boolean =
    rects.count { abs(it.right - it.left) >= abs(it.top - it.bottom) } * 2 >= rects.size

private fun sharesBand(a: RectF, b: RectF, isHorizontal: Boolean): Boolean {
    val frame = Frame(isHorizontal)
    val first = frame.acrossRange(a)
    val second = frame.acrossRange(b)
    val overlap = minOf(first.endInclusive, second.endInclusive) - maxOf(first.start, second.start)
    val smaller = minOf(
        first.endInclusive - first.start,
        second.endInclusive - second.start,
    )
    return overlap > 0f && overlap >= smaller / 2
}

private fun RectF.normalised() = RectF().also {
    it.left = minOf(left, right)
    it.right = maxOf(left, right)
    it.bottom = minOf(top, bottom)
    it.top = maxOf(top, bottom)
}

private fun distance(value: Float, range: ClosedFloatingPointRange<Float>) =
    abs(signedDistance(value, range))

private fun signedDistance(value: Float, range: ClosedFloatingPointRange<Float>): Float = when {
    value < range.start -> value - range.start
    value > range.endInclusive -> value - range.endInclusive
    else -> 0f
}
