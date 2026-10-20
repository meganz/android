package mega.privacy.android.feature.mediaplayer.presentation.mapper

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import javax.inject.Inject

/**
 * Picks the colour the player tints its background with for the track that is playing.
 *
 * Palette generation is blocking and scales the bitmap down itself, so callers must invoke this
 * off the main thread.
 */
class ArtworkGlowColorMapper @Inject constructor() {

    /**
     * @param bitmap the artwork of the current track. It is left untouched, and is still usable
     * after this returns.
     * @return the colour to tint with, or `null` when the artwork has no colour worth using.
     * Palette rejects near-black and near-white swatches, so a monochrome cover returns `null`
     * and the caller must fall back to the plain brand gradient.
     */
    operator fun invoke(bitmap: Bitmap): Color? {
        val readable = bitmap.readablePixelsOrNull() ?: return null
        try {
            val palette = Palette.from(readable).generate()
            // Vibrant first, because the glow must read as a colour rather than as a lighter
            // patch of the background. Dominant is the last resort: on a cover with one flat
            // colour it is the only swatch Palette returns.
            val swatch = palette.vibrantSwatch
                ?: palette.lightVibrantSwatch
                ?: palette.darkVibrantSwatch
                ?: palette.mutedSwatch
                ?: palette.dominantSwatch
                ?: return null
            return Color(swatch.rgb)
        } finally {
            if (readable !== bitmap) {
                readable.recycle()
            }
        }
    }

    /**
     * Returns a bitmap whose pixels Palette can read.
     *
     * The image loader decodes into a hardware bitmap, which keeps its pixels on the GPU and
     * throws from `getPixels`. Copying is the only way to reach them, so this returns a short
     * lived software copy for that case and the original otherwise. Palette scales whatever it
     * is given down to about 112x112 before reading, so the copy is read once and dropped.
     */
    private fun Bitmap.readablePixelsOrNull(): Bitmap? =
        if (config == Bitmap.Config.HARDWARE) {
            copy(Bitmap.Config.ARGB_8888, false)
        } else {
            this
        }
}
