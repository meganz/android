package mega.privacy.android.feature.mediaplayer.presentation.mapper

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Palette reads real pixels, so these run under Robolectric with bitmaps painted here rather
 * than with a mocked Palette.
 */
@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class ArtworkGlowColorMapperTest {

    private val underTest = ArtworkGlowColorMapper()

    @Test
    fun `test that invoke returns a colour close to the artwork when the artwork is one colour`() {
        val actual = underTest(solidBitmap(AndroidColor.rgb(0, 130, 214)))

        assertThat(actual).isNotNull()
        // Palette quantises, so the swatch is near the source colour rather than equal to it.
        assertThat(actual!!.blue).isGreaterThan(actual.red)
        assertThat(actual.blue).isGreaterThan(actual.green)
    }

    @Test
    fun `test that invoke returns null when the artwork is near white`() {
        // Palette filters out near-white swatches, so a pale cover gets no glow at all. That is
        // the same outcome the contrast guard aims for, reached one step earlier.
        assertThat(underTest(solidBitmap(AndroidColor.rgb(250, 250, 250)))).isNull()
    }

    @Test
    fun `test that invoke returns null when the artwork is black`() {
        // Palette rejects near-black swatches, which is the fallback the player relies on to
        // keep the plain brand gradient for a monochrome cover.
        assertThat(underTest(solidBitmap(AndroidColor.BLACK))).isNull()
    }

    @Test
    fun `test that invoke leaves the artwork usable`() {
        // The player keeps drawing the bitmap it handed over, so a copy made for Palette must
        // never be recycled in its place.
        val bitmap = solidBitmap(AndroidColor.rgb(0, 130, 214))

        underTest(bitmap)

        assertThat(bitmap.isRecycled).isFalse()
    }

    private fun solidBitmap(color: Int): Bitmap =
        Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
}
