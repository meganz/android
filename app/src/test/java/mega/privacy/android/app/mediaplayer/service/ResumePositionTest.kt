package mega.privacy.android.app.mediaplayer.service

import androidx.media3.common.Player
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

internal class ResumePositionTest {

    @Test
    fun `test that videoHandleOf returns the handle of a node item`() {
        assertThat(videoHandleOf("1234")).isEqualTo(1234L)
    }

    @Test
    fun `test that videoHandleOf returns a negative handle`() {
        // Local files are keyed by a hash of their name, which can be negative.
        assertThat(videoHandleOf("-42")).isEqualTo(-42L)
    }

    @ParameterizedTest
    @ValueSource(strings = ["external:content://video", "-1", ""])
    fun `test that videoHandleOf returns null when the item has no handle`(mediaId: String) {
        assertThat(videoHandleOf(mediaId)).isNull()
    }

    @Test
    fun `test that videoHandleOf returns null when there is no media id`() {
        assertThat(videoHandleOf(null)).isNull()
    }

    @Test
    fun `test that seekToSavedPosition seeks to the saved position`() {
        val player = mock<Player>()

        val held = seekToSavedPosition(player, MEDIA_ID, mapOf(MEDIA_ID to POSITION_MS))

        assertThat(held).isTrue()
        verify(player).seekTo(POSITION_MS)
    }

    @Test
    fun `test that seekToSavedPosition does not seek when the item has no saved position`() {
        val player = mock<Player>()

        val held = seekToSavedPosition(player, MEDIA_ID, mapOf(MEDIA_ID to 0L))

        assertThat(held).isTrue()
        verify(player, never()).seekTo(any())
    }

    @Test
    fun `test that seekToSavedPosition returns false when the item has not been read`() {
        val player = mock<Player>()

        val held = seekToSavedPosition(player, MEDIA_ID, mapOf(OTHER_MEDIA_ID to POSITION_MS))

        assertThat(held).isFalse()
        verify(player, never()).seekTo(any())
    }

    @Test
    fun `test that readOrderAround reads outward from the current item`() {
        assertThat(readOrderAround(index = 2, size = 5)).containsExactly(2, 3, 1, 4, 0).inOrder()
    }

    @Test
    fun `test that readOrderAround reads forward from the first item`() {
        assertThat(readOrderAround(index = 0, size = 3)).containsExactly(0, 1, 2).inOrder()
    }

    @Test
    fun `test that readOrderAround reads backward from the last item`() {
        assertThat(readOrderAround(index = 2, size = 3)).containsExactly(2, 1, 0).inOrder()
    }

    @Test
    fun `test that readOrderAround clamps an index outside the queue`() {
        assertThat(readOrderAround(index = 9, size = 3)).containsExactly(2, 1, 0).inOrder()
    }

    @Test
    fun `test that readOrderAround returns nothing for an empty queue`() {
        assertThat(readOrderAround(index = 0, size = 0)).isEmpty()
    }

    private companion object {
        const val MEDIA_ID = "1234"
        const val OTHER_MEDIA_ID = "5678"
        const val POSITION_MS = 90_000L
    }
}
