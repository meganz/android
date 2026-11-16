package mega.privacy.android.feature.pdfviewer.presentation.model

import android.graphics.RectF
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import kotlin.math.abs

class PdfTextLineSnapTest {

    /**
     * A ragged paragraph in text coordinates: two long lines, then two short ones, 20 points
     * apart, turned by [rotation] degrees counter-clockwise into PDF points.
     */
    private fun raggedLines(rotation: Int) = listOf(
        textRect(rotation, 0f, 0f, 500f, 10f),
        textRect(rotation, 0f, -20f, 500f, -10f),
        textRect(rotation, 0f, -40f, 120f, -30f),
        textRect(rotation, 0f, -60f, 100f, -50f),
    )

    private fun textRect(rotation: Int, left: Float, bottom: Float, right: Float, top: Float): RectF {
        val (x1, y1) = turn(rotation, left, bottom)
        val (x2, y2) = turn(rotation, right, top)
        return rect(minOf(x1, x2), minOf(y1, y2), maxOf(x1, x2), maxOf(y1, y2))
    }

    private fun rect(left: Float, bottom: Float, right: Float, top: Float) = RectF().apply {
        this.left = left
        this.bottom = bottom
        this.right = right
        this.top = top
    }

    private fun turn(rotation: Int, x: Float, y: Float): Pair<Float, Float> = when (rotation) {
        90 -> -y to x
        180 -> -x to -y
        270 -> y to -x
        else -> x to y
    }

    private fun snap(rotation: Int, lines: List<RectF>, textX: Float, textY: Float): LineSnap? {
        val (x, y) = turn(rotation, textX, textY)
        return snapToLine(lines, x, y)
    }

    @ParameterizedTest(name = "rotation {0}")
    @ValueSource(ints = [0, 90, 180, 270])
    fun `test that snapToLine takes the short line beside the point over the long line above`(
        rotation: Int,
    ) {
        val result = snap(rotation, raggedLines(rotation), textX = 300f, textY = -35f)

        assertThat(result?.line).isEqualTo(2)
        assertThat(result?.isPastText).isFalse()
        val (x, y) = turn(rotation, 120f, -35f)
        assertThat(result?.x).isWithin(0.01f).of(x)
        assertThat(result?.y).isWithin(0.01f).of(y)
    }

    @ParameterizedTest(name = "rotation {0}")
    @ValueSource(ints = [0, 90, 180, 270])
    fun `test that snapToLine keeps the point on the last line when it is below all text`(
        rotation: Int,
    ) {
        val result = snap(rotation, raggedLines(rotation), textX = 60f, textY = -120f)

        assertThat(result?.line).isEqualTo(3)
        assertThat(result?.isPastText).isTrue()
        assertThat(result?.isBeforeText).isFalse()
        val (x, y) = turn(rotation, 60f, -55f)
        assertThat(result?.x).isWithin(0.01f).of(x)
        assertThat(result?.y).isWithin(0.01f).of(y)
    }

    @ParameterizedTest(name = "rotation {0}")
    @ValueSource(ints = [0, 90, 180, 270])
    fun `test that snapToLine marks a point above the first line as before the text`(
        rotation: Int,
    ) {
        val result = snap(rotation, raggedLines(rotation), textX = 250f, textY = 60f)

        assertThat(result?.line).isEqualTo(0)
        assertThat(result?.isPastText).isTrue()
        assertThat(result?.isBeforeText).isTrue()
    }

    @ParameterizedTest(name = "rotation {0}")
    @ValueSource(ints = [0, 90, 180, 270])
    fun `test that snapToLine puts a margin point just below the last line beside that line`(
        rotation: Int,
    ) {
        val result = snap(rotation, raggedLines(rotation), textX = -30f, textY = -63f)

        assertThat(result?.line).isEqualTo(3)
        assertThat(result?.isPastText).isFalse()
        assertThat(result?.along?.let { abs(it) }).isEqualTo(30f)
    }

    @ParameterizedTest(name = "rotation {0}")
    @ValueSource(ints = [0, 90, 180, 270])
    fun `test that snapToLine decides past the last line by the distance below it and not by the margin`(
        rotation: Int,
    ) {
        val nearText = snap(rotation, raggedLines(rotation), textX = -5f, textY = -70f)
        val farInMargin = snap(rotation, raggedLines(rotation), textX = -200f, textY = -70f)

        assertThat(nearText?.isPastText).isTrue()
        assertThat(farInMargin?.isPastText).isTrue()
        assertThat(farInMargin?.line).isEqualTo(nearText?.line)
    }

    @ParameterizedTest(name = "rotation {0}")
    @ValueSource(ints = [0, 90, 180, 270])
    fun `test that snapToLine puts a margin point far below the last line past the text`(
        rotation: Int,
    ) {
        val result = snap(rotation, raggedLines(rotation), textX = -10f, textY = -100f)

        assertThat(result?.line).isEqualTo(3)
        assertThat(result?.isPastText).isTrue()
        assertThat(result?.along?.let { abs(it) }).isEqualTo(10f)
    }

    @Test
    fun `test that snapToLine does not mark a point between paragraphs as past the text`() {
        val lines = listOf(
            rect(0f, 0f, 500f, 10f),
            rect(0f, -60f, 500f, -50f),
        )

        val result = snapToLine(lines, 250f, -15f)

        assertThat(result?.line).isEqualTo(0)
        assertThat(result?.isPastText).isFalse()
    }

    @Test
    fun `test that snapToLine stays in the column of the point`() {
        val firstColumn = (0 until 3).map { rect(0f, -it * 20f, 250f, -it * 20f + 10f) }
        val secondColumn = (0 until 6).map { rect(300f, -it * 20f, 550f, -it * 20f + 10f) }

        val result = snapToLine(firstColumn + secondColumn, 100f, -75f)

        assertThat(result?.line).isEqualTo(2)
        assertThat(result?.isPastText).isTrue()
    }

    @Test
    fun `test that snapToLine keeps the sides of the text when a header comes last in content order`() {
        val body = (0 until 4).map { rect(0f, -it * 20f, 500f, -it * 20f + 10f) }
        val header = rect(0f, 80f, 500f, 90f)

        val belowLastLine = snapToLine(body + header, 250f, -100f)
        val aboveHeader = snapToLine(body + header, 250f, 150f)

        assertThat(belowLastLine?.line).isEqualTo(3)
        assertThat(belowLastLine?.isBeforeText).isFalse()
        assertThat(aboveHeader?.line).isEqualTo(4)
        assertThat(aboveHeader?.isBeforeText).isTrue()
    }

    @Test
    fun `test that snapToLine keeps the sides of the text when a footer comes first in content order`() {
        val footer = rect(0f, -200f, 500f, -190f)
        val body = (0 until 4).map { rect(0f, -it * 20f, 500f, -it * 20f + 10f) }

        val aboveFirstLine = snapToLine(listOf(footer) + body, 250f, 50f)

        assertThat(aboveFirstLine?.line).isEqualTo(1)
        assertThat(aboveFirstLine?.isBeforeText).isTrue()
    }

    @Test
    fun `test that snapToLine stays in the column nearest along when the point is beside every line`() {
        val firstColumn = (0 until 3).map { rect(0f, -it * 20f, 250f, -it * 20f + 10f) }
        val secondColumn = listOf(rect(300f, 0f, 550f, 10f), rect(300f, -40f, 550f, -30f))

        val result = snapToLine(firstColumn + secondColumn, 600f, -15f)

        assertThat(result?.line).isEqualTo(3)
    }

    @Test
    fun `test that snapToLine reports the side of the line when the point is beyond its end`() {
        val lines = listOf(rect(100f, 0f, 300f, 10f))

        assertThat(snapToLine(lines, 20f, 5f)?.along).isEqualTo(-80f)
        assertThat(snapToLine(lines, 350f, 5f)?.along).isEqualTo(50f)
        assertThat(snapToLine(lines, 200f, 5f)?.along).isEqualTo(0f)
    }

    @Test
    fun `test that snapToLine returns null when the page has no text`() {
        assertThat(snapToLine(emptyList(), 0f, 0f)).isNull()
    }

    @Test
    fun `test that lineMiddleAt keeps the anchor along a horizontal line and takes the middle across it`() {
        // View coordinates: y grows downwards, so a line runs from its top to its bottom.
        val lines = listOf(rect(0f, 100f, 300f, 120f), rect(0f, 140f, 300f, 160f))

        assertThat(lineMiddleAt(lines, 50f, 120f)).isEqualTo(50f to 110f)
    }

    @Test
    fun `test that lineMiddleAt keeps the anchor along a vertical line and takes the middle across it`() {
        // A page with /Rotate 90 shows its lines as columns.
        val lines = listOf(rect(140f, 0f, 160f, 300f), rect(100f, 0f, 120f, 300f))

        assertThat(lineMiddleAt(lines, 120f, 50f)).isEqualTo(110f to 50f)
    }

    @Test
    fun `test that lineMiddleAt takes the line that holds the anchor and not the first or last line`() {
        val lines = listOf(
            rect(0f, 100f, 300f, 120f),
            rect(0f, 140f, 300f, 160f),
            rect(0f, 180f, 300f, 200f),
        )

        assertThat(lineMiddleAt(lines, 50f, 160f)).isEqualTo(50f to 150f)
        assertThat(lineMiddleAt(lines.reversed(), 50f, 160f)).isEqualTo(50f to 150f)
    }

    @Test
    fun `test that lineMiddleAt takes the nearest line when no line holds the anchor`() {
        val lines = listOf(rect(0f, 100f, 300f, 120f), rect(0f, 140f, 300f, 160f))

        assertThat(lineMiddleAt(lines, 50f, 165f)).isEqualTo(50f to 150f)
        assertThat(lineMiddleAt(emptyList(), 50f, 165f)).isNull()
    }

    @Test
    fun `test that textLinesOf joins consecutive rects of one line`() {
        val lines = textLinesOf(
            listOf(
                rect(0f, 0f, 100f, 10f),
                rect(100f, 1f, 160f, 9f),
                rect(0f, -20f, 100f, -10f),
            )
        )

        assertThat(lines).hasSize(2)
        assertThat(lines[0].right).isEqualTo(160f)
        assertThat(lines[1].bottom).isEqualTo(-20f)
    }
}
