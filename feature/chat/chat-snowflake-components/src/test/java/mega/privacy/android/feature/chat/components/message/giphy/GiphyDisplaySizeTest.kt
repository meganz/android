package mega.privacy.android.feature.chat.components.message.giphy

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class GiphyDisplaySizeTest {

    @Test
    fun `test that giphyDisplaySize scales down to the max width keeping the aspect ratio`() {
        assertThat(giphyDisplaySize(width = 480, height = 270)).isEqualTo(DpSize(256.dp, 144.dp))
    }

    @Test
    fun `test that giphyDisplaySize keeps the size when narrower than the max width`() {
        assertThat(giphyDisplaySize(width = 200, height = 100)).isEqualTo(DpSize(200.dp, 100.dp))
    }

    @Test
    fun `test that giphyDisplaySize returns a square when width is 0`() {
        assertThat(giphyDisplaySize(width = 0, height = 200)).isEqualTo(DpSize(256.dp, 256.dp))
    }

    @Test
    fun `test that giphyDisplaySize returns a square when width is negative`() {
        assertThat(giphyDisplaySize(width = -100, height = 200)).isEqualTo(DpSize(256.dp, 256.dp))
    }

    @Test
    fun `test that giphyDisplaySize returns a square when height is not positive`() {
        assertThat(giphyDisplaySize(width = 200, height = 0)).isEqualTo(DpSize(256.dp, 256.dp))
        assertThat(giphyDisplaySize(width = 200, height = -100)).isEqualTo(DpSize(256.dp, 256.dp))
    }

    @Test
    fun `test that giphyDisplaySize caps the height when height is huge`() {
        assertThat(giphyDisplaySize(width = 256, height = Int.MAX_VALUE))
            .isEqualTo(DpSize(256.dp, 1024.dp))
    }

    @Test
    fun `test that giphyDisplaySize keeps a height of at least 1 when the giphy is very wide`() {
        assertThat(giphyDisplaySize(width = 100_000, height = 1)).isEqualTo(DpSize(256.dp, 1.dp))
    }
}
