package mega.privacy.android.app.mediaplayer.service

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * Covers which branch [applyVideoSources] picks, and the index it lands on.
 *
 * These ran against `VideoMediaControllerFacade` until the queue moved into `VideoPlayerService`
 * (AND-25631). The logic went with it unchanged, so the cases come too rather than being lost with
 * the facade copy.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ApplyVideoSourcesTest {

    // Rebuilt per test: the class is PER_CLASS, so a mock held in an initialiser would carry its
    // stubs and its recorded calls into every later test.
    private lateinit var player: Player

    @BeforeEach
    fun setUp() {
        player = mock()
    }

    private fun mediaItem(mediaId: String) = MediaItem.Builder().setMediaId(mediaId).build()

    @Test
    fun `test that applyVideoSources prepares the player with the queue`() {
        val items = listOf(mediaItem("1"), mediaItem("2"))

        applyVideoSources(player, items, 1)

        // Preparing before the items are set would prepare the previous one, or nothing at all.
        val inOrder = inOrder(player)
        inOrder.verify(player).setMediaItems(items, 1, 0L)
        inOrder.verify(player).prepare()
    }

    @Test
    fun `test that applyVideoSources starts the item at the given position`() {
        val items = listOf(mediaItem("1"), mediaItem("2"))

        applyVideoSources(player, items, 1, START_POSITION_MS)

        verify(player).setMediaItems(items, 1, START_POSITION_MS)
    }

    @Test
    fun `test that applyVideoSources starts from the beginning when the start index is clamped`() {
        val items = listOf(mediaItem("1"), mediaItem("2"))

        applyVideoSources(player, items, 7, START_POSITION_MS)

        verify(player).setMediaItems(items, 1, 0L)
    }

    @Test
    fun `test that applyVideoSources ignores an empty queue`() {
        applyVideoSources(player, emptyList(), 0)

        // An empty queue says the sibling search came back with nothing, not that the video the
        // user opened should stop.
        verify(player, never()).setMediaItems(any<List<MediaItem>>(), any(), any())
        verify(player, never()).prepare()
    }

    @Test
    fun `test that applyVideoSources clamps a start index outside the queue`() {
        val items = listOf(mediaItem("1"), mediaItem("2"))

        applyVideoSources(player, items, 7)

        verify(player).setMediaItems(items, 1, 0L)
    }

    @Test
    fun `test that applyVideoSources clamps a negative start index to the first item`() {
        val items = listOf(mediaItem("1"), mediaItem("2"))

        applyVideoSources(player, items, -1)

        // The clamp has two sides; only testing the upper one lets the lower regress unseen.
        verify(player).setMediaItems(items, 0, 0L)
    }

    @Test
    fun `test that applyVideoSources grows the queue around the item already playing`() {
        whenever(player.mediaItemCount).thenReturn(1)
        whenever(player.currentMediaItem).thenReturn(mediaItem("2"))
        whenever(player.playbackState).thenReturn(Player.STATE_READY)
        val items = listOf(mediaItem("1"), mediaItem("2"), mediaItem("3"))

        applyVideoSources(player, items, 1)

        // setMediaItems resets the player to idle even when it lands on the item already on
        // screen, which costs a visible re-buffer.
        verify(player, never()).setMediaItems(any<List<MediaItem>>(), any(), any())
        verify(player).addMediaItems(0, items.subList(0, 1))
        verify(player).addMediaItems(2, items.subList(2, 3))
    }

    @Test
    fun `test that applyVideoSources replaces the queue when the player is on a different item`() {
        whenever(player.mediaItemCount).thenReturn(1)
        whenever(player.currentMediaItem).thenReturn(mediaItem("9"))
        whenever(player.playbackState).thenReturn(Player.STATE_READY)
        val items = listOf(mediaItem("1"), mediaItem("2"))

        applyVideoSources(player, items, 0)

        verify(player).setMediaItems(items, 0, 0L)
        verify(player, never()).addMediaItems(any<Int>(), any<List<MediaItem>>())
    }

    @Test
    fun `test that applyVideoSources replaces the queue when the player has not prepared the item`() {
        whenever(player.mediaItemCount).thenReturn(1)
        whenever(player.currentMediaItem).thenReturn(mediaItem("1"))
        whenever(player.playbackState).thenReturn(Player.STATE_IDLE)
        val items = listOf(mediaItem("1"), mediaItem("2"))

        applyVideoSources(player, items, 0)

        // Growing an idle timeline leaves the player idle: nothing would ever prepare it.
        verify(player).setMediaItems(items, 0, 0L)
    }

    private companion object {
        const val START_POSITION_MS = 90_000L
    }
}
