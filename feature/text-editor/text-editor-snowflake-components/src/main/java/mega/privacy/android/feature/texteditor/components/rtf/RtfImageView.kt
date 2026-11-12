package mega.privacy.android.feature.texteditor.components.rtf

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.coerceAtMost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mega.privacy.android.feature.texteditor.components.MarkdownColors

/**
 * A picture of an [RtfDocument]. The picture is decoded off the main thread, at a resolution
 * that fits the window, and shown at the size the file gives, or at its own size when the file
 * gives none, never wider than the space it has. A picture that cannot be shown or decoded
 * shows [placeholder] in a box.
 */
@Composable
internal fun RtfImageView(
    image: RtfBlock.Image,
    colors: MarkdownColors,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val data = image.data
    val windowWidthPx = LocalWindowInfo.current.containerSize.width
    val decoded = when {
        data == null -> DecodedPicture.Failed
        // A Compose preview and a screenshot test render only the first frame, so in inspection
        // mode the picture is decoded synchronously during composition.
        LocalInspectionMode.current -> remember(data) { decode(data.bytes, windowWidthPx) }
        else -> produceState<DecodedPicture>(DecodedPicture.Loading, data, windowWidthPx) {
            value = withContext(Dispatchers.Default) { decode(data.bytes, windowWidthPx) }
        }.value
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = PictureSpacing),
    ) {
        when (val picture = decoded) {
            // The space of the picture is kept while it decodes, so that the text does not move.
            DecodedPicture.Loading -> if (image.widthTwips > 0 && image.heightTwips > 0) {
                Box(
                    Modifier.size(
                        width = twipsToDp(image.widthTwips).coerceAtMost(MaxPictureSize),
                        height = twipsToDp(image.heightTwips).coerceAtMost(MaxPictureSize),
                    )
                )
            }

            DecodedPicture.Failed -> Text(
                text = placeholder,
                style = MaterialTheme.typography.bodySmall,
                color = colors.text,
                modifier = Modifier
                    .testTag(RTF_IMAGE_PLACEHOLDER_TAG)
                    .border(1.dp, colors.divider, RoundedCornerShape(4.dp))
                    .padding(PlaceholderPadding),
            )

            is DecodedPicture.Loaded -> {
                val bitmap = picture.bitmap
                val width = if (image.widthTwips > 0) {
                    twipsToDp(image.widthTwips)
                } else {
                    with(LocalDensity.current) { picture.sourceWidthPx.toDp() }
                }.coerceAtMost(MaxPictureSize)
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .testTag(RTF_IMAGE_TAG)
                        .width(width)
                        .aspectRatio(bitmap.width.toFloat() / bitmap.height),
                )
            }
        }
    }
}

private sealed interface DecodedPicture {
    data object Loading : DecodedPicture
    data object Failed : DecodedPicture

    /** @property sourceWidthPx the width of the picture before it was sampled down */
    class Loaded(val bitmap: ImageBitmap, val sourceWidthPx: Int) : DecodedPicture
}

/**
 * Decodes [bytes]. The picture is sampled down by a power of two while the result stays at
 * least [maxWidthPx] wide, and then until it has at most [MAX_DECODED_PIXELS] pixels, so that
 * the bitmap does not use memory for pixels that the screen cannot show. Returns
 * [DecodedPicture.Failed] for a picture that is more than [MAX_ASPECT_RATIO] times longer on
 * one side than on the other, because Compose cannot measure a layout of that length.
 */
private fun decode(bytes: ByteArray, maxWidthPx: Int): DecodedPicture {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val width = bounds.outWidth
    val height = bounds.outHeight
    if (width <= 0 || height <= 0) return DecodedPicture.Failed
    if (width / height > MAX_ASPECT_RATIO || height / width > MAX_ASPECT_RATIO) return DecodedPicture.Failed
    var sampleSize = 1
    while (maxWidthPx > 0 && width / (sampleSize * 2) >= maxWidthPx) sampleSize *= 2
    while ((width / sampleSize).toLong() * (height / sampleSize) > MAX_DECODED_PIXELS) sampleSize *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val bitmap = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) }.getOrNull()
        ?: return DecodedPicture.Failed
    return DecodedPicture.Loaded(bitmap.asImageBitmap(), width)
}

internal const val RTF_IMAGE_TAG = "rtf_preview:image"
internal const val RTF_IMAGE_PLACEHOLDER_TAG = "rtf_preview:image_placeholder"

/**
 * The largest decoded picture, in pixels: 32 MB as ARGB_8888 (4 bytes per pixel). The value
 * must stay below 100 MB, because a canvas does not draw a larger bitmap.
 */
private const val MAX_DECODED_PIXELS = 8_000_000L
private const val MAX_ASPECT_RATIO = 100

private val MaxPictureSize = 2112.dp
private val PictureSpacing = 4.dp
private val PlaceholderPadding = 12.dp
