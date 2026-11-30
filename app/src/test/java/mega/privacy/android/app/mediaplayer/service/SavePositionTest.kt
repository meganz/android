package mega.privacy.android.app.mediaplayer.service

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackInfo
import mega.privacy.android.domain.entity.mediaplayer.MediaType
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

internal class SavePositionTest {

    @Test
    fun `test that playbackSnapshot returns the position of the current item`() {
        val player = player(duration = DURATION_MS, position = POSITION_MS)

        assertThat(playbackSnapshot(player, MEDIA_ID)).isEqualTo(
            MediaPlaybackInfo(
                mediaHandle = HANDLE,
                totalDuration = DURATION_MS,
                currentPosition = POSITION_MS,
                mediaType = MediaType.Video,
            )
        )
    }

    @Test
    fun `test that playbackSnapshot returns null for an item without a node handle`() {
        val player = player(duration = DURATION_MS, position = POSITION_MS)

        assertThat(playbackSnapshot(player, "external:content://video")).isNull()
    }

    @ParameterizedTest
    @ValueSource(longs = [C.TIME_UNSET, 0L])
    fun `test that playbackSnapshot returns null when the duration is not known`(duration: Long) {
        val player = player(duration = duration, position = POSITION_MS)

        assertThat(playbackSnapshot(player, MEDIA_ID)).isNull()
    }

    @Test
    fun `test that resumePositionAfterSave keeps a position in the middle of the item`() {
        assertThat(resumePositionAfterSave(info(position = POSITION_MS))).isEqualTo(POSITION_MS)
    }

    @ParameterizedTest
    @ValueSource(longs = [0L, 15_000L])
    fun `test that resumePositionAfterSave returns 0 at the start of the item`(position: Long) {
        assertThat(resumePositionAfterSave(info(position = position))).isEqualTo(0L)
    }

    @Test
    fun `test that resumePositionAfterSave keeps a position just past the start`() {
        assertThat(resumePositionAfterSave(info(position = 15_001L))).isEqualTo(15_001L)
    }

    @Test
    fun `test that resumePositionAfterSave returns 0 when the item is watched through`() {
        assertThat(resumePositionAfterSave(info(position = DURATION_MS - 1_999L))).isEqualTo(0L)
    }

    @Test
    fun `test that resumePositionAfterSave keeps a position 2 s before the end`() {
        val position = DURATION_MS - 2_000L

        assertThat(resumePositionAfterSave(info(position = position))).isEqualTo(position)
    }

    @Test
    fun `test that leftItemSnapshot keeps the tracked duration with the position left at`() {
        val tracked = MEDIA_ID to info(position = POSITION_MS)

        assertThat(leftItemSnapshot(tracked, MEDIA_ID, DURATION_MS - 500L))
            .isEqualTo(info(position = DURATION_MS - 500L))
    }

    @Test
    fun `test that leftItemSnapshot returns null when the tracked item is another one`() {
        val tracked = "5678" to info(position = POSITION_MS)

        assertThat(leftItemSnapshot(tracked, MEDIA_ID, POSITION_MS)).isNull()
    }

    @Test
    fun `test that leftItemSnapshot returns null when nothing was tracked`() {
        assertThat(leftItemSnapshot(null, MEDIA_ID, POSITION_MS)).isNull()
    }

    @Test
    fun `test that recentlyUsedVideo returns the name, duration and position of the item`() {
        val item = item(MEDIA_ID, NAME)
        val player = player(duration = DURATION_MS, position = POSITION_MS, item = item)

        assertThat(recentlyUsedVideo(player)).isEqualTo(
            RecentlyUsedVideo(
                handle = HANDLE,
                fileName = NAME,
                durationMs = DURATION_MS,
                positionMs = POSITION_MS,
            )
        )
    }

    @Test
    fun `test that recentlyUsedVideo returns null for an item without a node handle`() {
        val item = item("external:content://video", NAME)
        val player = player(duration = DURATION_MS, position = POSITION_MS, item = item)

        assertThat(recentlyUsedVideo(player)).isNull()
    }

    @Test
    fun `test that recentlyUsedVideo returns null when there is no current item`() {
        val player = player(duration = DURATION_MS, position = POSITION_MS, item = null)

        assertThat(recentlyUsedVideo(player)).isNull()
    }

    @Test
    fun `test that recentlyUsedVideo uses an empty name when the item has no display title`() {
        val item = item(MEDIA_ID, null)
        val player = player(duration = DURATION_MS, position = POSITION_MS, item = item)

        assertThat(recentlyUsedVideo(player)?.fileName).isEmpty()
    }

    @ParameterizedTest
    @ValueSource(longs = [0L, 15_000L])
    fun `test that savesPeriodically skips a position at the start of the item`(position: Long) {
        assertThat(savesPeriodically(info(position = position))).isFalse()
    }

    @Test
    fun `test that savesPeriodically saves a position just past the start`() {
        assertThat(savesPeriodically(info(position = 15_001L))).isTrue()
    }

    @Test
    fun `test that isSnapshotToSave saves a new snapshot`() {
        val saved = isSnapshotToSave(
            info = info(position = POSITION_MS),
            lastSaved = info(position = POSITION_MS - 3_000L),
            isStartOfUnplayedItem = false,
        )

        assertThat(saved).isTrue()
    }

    @Test
    fun `test that isSnapshotToSave skips the snapshot that was saved last`() {
        val saved = isSnapshotToSave(
            info = info(position = POSITION_MS),
            lastSaved = info(position = POSITION_MS),
            isStartOfUnplayedItem = false,
        )

        assertThat(saved).isFalse()
    }

    @Test
    fun `test that isSnapshotToSave skips the start of an item that has not played`() {
        val saved = isSnapshotToSave(
            info = info(position = 5_000L),
            lastSaved = null,
            isStartOfUnplayedItem = true,
        )

        assertThat(saved).isFalse()
    }

    @ParameterizedTest
    @MethodSource("savedDiscontinuityReasons")
    fun `test that discontinuitySave saves the current item after a change in the same item`(
        reason: Int,
    ) {
        assertThat(discontinuitySave(oldIndex = 2, newIndex = 2, reason = reason))
            .isEqualTo(DiscontinuitySave.CurrentItem)
    }

    @ParameterizedTest
    @MethodSource("savedDiscontinuityReasons")
    fun `test that discontinuitySave saves the left item after a move to another item`(
        reason: Int,
    ) {
        assertThat(discontinuitySave(oldIndex = 2, newIndex = 3, reason = reason))
            .isEqualTo(DiscontinuitySave.LeftItem)
    }

    @ParameterizedTest
    @ValueSource(
        ints = [Player.DISCONTINUITY_REASON_INTERNAL, Player.DISCONTINUITY_REASON_SILENCE_SKIP]
    )
    fun `test that discontinuitySave saves nothing for the other reasons`(reason: Int) {
        assertThat(discontinuitySave(oldIndex = 2, newIndex = 3, reason = reason)).isNull()
        assertThat(discontinuitySave(oldIndex = 2, newIndex = 2, reason = reason)).isNull()
    }

    private fun item(mediaId: String, name: String?) = MediaItem.Builder()
        .setMediaId(mediaId)
        .apply {
            if (name != null) {
                setMediaMetadata(MediaMetadata.Builder().setDisplayTitle(name).build())
            }
        }
        .build()

    private fun player(duration: Long, position: Long, item: MediaItem?) = mock<Player> {
        on { this.duration } doReturn duration
        on { currentPosition } doReturn position
        on { currentMediaItem } doReturn item
    }

    private fun player(duration: Long, position: Long) = mock<Player> {
        on { this.duration } doReturn duration
        on { currentPosition } doReturn position
    }

    private fun info(position: Long) = MediaPlaybackInfo(
        mediaHandle = HANDLE,
        totalDuration = DURATION_MS,
        currentPosition = position,
        mediaType = MediaType.Video,
    )

    private companion object {
        const val HANDLE = 1234L
        const val MEDIA_ID = "1234"
        const val DURATION_MS = 600_000L
        const val POSITION_MS = 90_000L
        const val NAME = "video.mp4"

        @JvmStatic
        fun savedDiscontinuityReasons() = listOf(
            Player.DISCONTINUITY_REASON_SEEK,
            Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT,
            Player.DISCONTINUITY_REASON_AUTO_TRANSITION,
            Player.DISCONTINUITY_REASON_SKIP,
            Player.DISCONTINUITY_REASON_REMOVE,
        )
    }
}
