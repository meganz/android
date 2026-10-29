package mega.privacy.android.app.mediaplayer.service

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

/**
 * Covers how [expandQueueAroundCurrentItem] grows the fast-start placeholder into the full queue.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ExpandQueueAroundCurrentItemTest {

    // Rebuilt per test: the class is PER_CLASS, so a mock held in an initialiser would carry its
    // recorded calls into every later test.
    private lateinit var player: Player

    @BeforeEach
    fun setUp() {
        player = mock()
    }

    private fun mediaItem(mediaId: String, durationMs: Long? = null) = MediaItem.Builder()
        .setMediaId(mediaId)
        .setMediaMetadata(MediaMetadata.Builder().setDurationMs(durationMs).build())
        .build()

    @Test
    fun `test that expandQueueAroundCurrentItem replaces the placeholder with the resolved item`() {
        val resolved = mediaItem("current", durationMs = 188_000L)
        val items = listOf(mediaItem("before"), resolved, mediaItem("after"))

        expandQueueAroundCurrentItem(player, items, 1)

        verify(player).replaceMediaItem(0, resolved)
    }

    @Test
    fun `test that expandQueueAroundCurrentItem replaces the placeholder before the queue grows`() {
        val items = listOf(mediaItem("before"), mediaItem("current"), mediaItem("after"))

        expandQueueAroundCurrentItem(player, items, 1)

        // The placeholder sits at index 0 only while it is the single item, so a replacement
        // after the queue has grown would land on another item.
        val inOrder = inOrder(player)
        inOrder.verify(player).replaceMediaItem(eq(0), any<MediaItem>())
        inOrder.verify(player).addMediaItems(eq(0), any<List<MediaItem>>())
    }

    @Test
    fun `test that expandQueueAroundCurrentItem inserts the items around the current one`() {
        val items = List(4) { mediaItem("item$it") }

        expandQueueAroundCurrentItem(player, items, 2)

        verify(player).addMediaItems(0, items.subList(0, 2))
        verify(player).addMediaItems(3, items.subList(3, 4))
    }

    @Test
    fun `test that expandQueueAroundCurrentItem adds nothing before a current item that is first`() {
        val items = listOf(mediaItem("current"), mediaItem("after"))

        expandQueueAroundCurrentItem(player, items, 0)

        verify(player, never()).addMediaItems(eq(0), any<List<MediaItem>>())
        verify(player).addMediaItems(1, items.subList(1, 2))
    }

    @Test
    fun `test that expandQueueAroundCurrentItem adds nothing after a current item that is last`() {
        val items = listOf(mediaItem("before"), mediaItem("current"))

        expandQueueAroundCurrentItem(player, items, 1)

        verify(player).addMediaItems(0, items.subList(0, 1))
        verify(player, never()).addMediaItems(eq(2), any<List<MediaItem>>())
    }

    @Test
    fun `test that expandQueueAroundCurrentItem adds nothing when the current item is the queue`() {
        val only = mediaItem("current", durationMs = 95_000L)

        expandQueueAroundCurrentItem(player, listOf(only), 0)

        verify(player).replaceMediaItem(0, only)
        verify(player, never()).addMediaItems(any<Int>(), any<List<MediaItem>>())
    }
}
