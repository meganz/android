package mega.privacy.android.feature.mediaplayer.videoplayer.presentation

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class FillScaleTest {

    @Test
    fun `test that fillScale zooms a picture fitted to the width until it covers the height`() {
        assertThat(fillScale(1080, 2400, pictureWidth = 1080, pictureHeight = 452))
            .isWithin(0.0001f)
            .of(2400f / 452f)
    }

    @Test
    fun `test that fillScale zooms a picture fitted to the height until it covers the width`() {
        assertThat(fillScale(2400, 1080, pictureWidth = 608, pictureHeight = 1080))
            .isWithin(0.0001f)
            .of(2400f / 608f)
    }

    @Test
    fun `test that fillScale leaves a picture that already covers the container as it is`() {
        assertThat(fillScale(1080, 2400, pictureWidth = 1080, pictureHeight = 2400)).isEqualTo(1f)
    }

    @Test
    fun `test that fillScale leaves the picture as it is before it has a size`() {
        assertThat(fillScale(1080, 2400, pictureWidth = 0, pictureHeight = 0)).isEqualTo(1f)
    }
}
