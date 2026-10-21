package mega.privacy.android.core.sharedcomponents.image

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.size.Size
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SensitiveBlurTest {

    private val underTest = SensitiveBlurTransformation()

    @Test
    @Config(sdk = [30])
    fun `test that sensitiveBlur adds the blur transformation when the image is sensitive below API 31`() {
        val request = buildRequest(isSensitive = true)

        assertThat(request.transformations.single()).isInstanceOf(SensitiveBlurTransformation::class.java)
    }

    @Test
    @Config(sdk = [30])
    fun `test that sensitiveBlur adds no transformation when the image is not sensitive`() {
        val request = buildRequest(isSensitive = false)

        assertThat(request.transformations).isEmpty()
    }

    @Test
    @Config(sdk = [31])
    fun `test that sensitiveBlur adds no transformation on API 31`() {
        val request = buildRequest(isSensitive = true)

        assertThat(request.transformations).isEmpty()
    }

    @Test
    @Config(sdk = [30])
    fun `test that sensitiveBlur uses the same transformation for each request`() {
        val first = buildRequest(isSensitive = true)
        val second = buildRequest(isSensitive = true)

        assertThat(first.transformations.single()).isSameInstanceAs(second.transformations.single())
    }

    @Test
    fun `test that transform scales the longest side down to 24 px`() = runTest {
        val output = underTest.transform(solidBitmap(200, 100, Color.RED), Size.ORIGINAL)

        assertThat(output.width).isEqualTo(24)
        assertThat(output.height).isEqualTo(12)
    }

    @Test
    fun `test that transform does not scale up a small bitmap`() = runTest {
        val output = underTest.transform(solidBitmap(10, 6, Color.RED), Size.ORIGINAL)

        assertThat(output.width).isEqualTo(10)
        assertThat(output.height).isEqualTo(6)
    }

    @Test
    fun `test that transform keeps a uniform color unchanged`() = runTest {
        val output = underTest.transform(solidBitmap(48, 48, Color.RED), Size.ORIGINAL)

        assertThat(output.pixels().toSet()).containsExactly(Color.RED)
    }

    @Test
    fun `test that transform mixes the colors at a sharp edge`() = runTest {
        val input = createBitmap(48, 48).apply {
            setPixels(IntArray(48 * 48) { if (it % 48 < 24) Color.BLACK else Color.WHITE }, 0, 48, 0, 0, 48, 48)
        }

        val output = underTest.transform(input, Size.ORIGINAL)

        val edgePixel = output.getPixel(11, 12)
        assertThat(Color.red(edgePixel)).isGreaterThan(0)
        assertThat(Color.red(edgePixel)).isLessThan(255)
    }

    private fun buildRequest(isSensitive: Boolean) =
        ImageRequest.Builder(ApplicationProvider.getApplicationContext())
            .data("data")
            .sensitiveBlur(isSensitive)
            .build()

    private fun solidBitmap(width: Int, height: Int, color: Int) =
        createBitmap(width, height).apply { eraseColor(color) }

    private fun Bitmap.pixels() = IntArray(width * height).also {
        getPixels(it, 0, width, 0, 0, width, height)
    }
}
