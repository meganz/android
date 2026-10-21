package mega.privacy.android.core.sharedcomponents.image

import android.graphics.Bitmap
import android.os.Build
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.size.Size
import coil3.transform.Transformation
import kotlin.math.roundToInt

/**
 * Blurs the image below API 31, where `Modifier.blur` has no effect. Use it together with
 * `Modifier.blur`, which blurs on API 31 and higher.
 *
 * @param isSensitive true if the image must be blurred.
 */
fun ImageRequest.Builder.sensitiveBlur(isSensitive: Boolean): ImageRequest.Builder =
    if (isSensitive && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        transformations(sensitiveBlurTransformation)
    } else {
        this
    }

// Shared so that requests rebuilt on recomposition stay equal and Coil does not reload them.
private val sensitiveBlurTransformation = SensitiveBlurTransformation()

/**
 * Scales the bitmap down to [TARGET_SIZE_PX] and applies [PASS_COUNT] box blur passes.
 */
internal class SensitiveBlurTransformation : Transformation() {

    override val cacheKey = "SensitiveBlurTransformation-$TARGET_SIZE_PX-$RADIUS_PX-$PASS_COUNT"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        // getPixels() fails on a hardware bitmap.
        val source = if (input.config == Bitmap.Config.HARDWARE) {
            input.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            input
        }
        val scale = minOf(1f, TARGET_SIZE_PX.toFloat() / maxOf(source.width, source.height))
        val width = (source.width * scale).roundToInt().coerceAtLeast(1)
        val height = (source.height * scale).roundToInt().coerceAtLeast(1)
        val pixels = IntArray(width * height)
        source.scale(width, height).getPixels(pixels, 0, width, 0, 0, width, height)

        val buffer = IntArray(pixels.size)
        repeat(PASS_COUNT) {
            blurLines(pixels, buffer, height, width, width, 1)
            blurLines(buffer, pixels, width, height, 1, width)
        }

        return createBitmap(width, height).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    private fun blurLines(
        source: IntArray,
        target: IntArray,
        lineCount: Int,
        lineLength: Int,
        lineStep: Int,
        pixelStep: Int,
    ) {
        val windowSize = 2 * RADIUS_PX + 1
        for (line in 0 until lineCount) {
            val lineStart = line * lineStep
            for (position in 0 until lineLength) {
                var alpha = 0
                var red = 0
                var green = 0
                var blue = 0
                for (offset in -RADIUS_PX..RADIUS_PX) {
                    val neighbour = (position + offset).coerceIn(0, lineLength - 1)
                    val color = source[lineStart + neighbour * pixelStep]
                    alpha += color ushr 24
                    red += (color shr 16) and 0xFF
                    green += (color shr 8) and 0xFF
                    blue += color and 0xFF
                }
                target[lineStart + position * pixelStep] = ((alpha / windowSize) shl 24) or
                        ((red / windowSize) shl 16) or
                        ((green / windowSize) shl 8) or
                        (blue / windowSize)
            }
        }
    }

    private companion object {
        const val TARGET_SIZE_PX = 24
        const val RADIUS_PX = 2
        const val PASS_COUNT = 3
    }
}
