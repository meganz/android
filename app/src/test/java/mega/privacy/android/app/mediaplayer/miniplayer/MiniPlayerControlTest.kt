package mega.privacy.android.app.mediaplayer.miniplayer

import androidx.media3.common.Player
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MiniPlayerControlTest {

    @ParameterizedTest(name = "state {0}")
    @ValueSource(
        ints = [
            Player.STATE_IDLE,
            Player.STATE_BUFFERING,
            Player.STATE_READY,
            Player.STATE_ENDED,
        ]
    )
    fun `test that miniPlayerControlFor shows the loading indicator in every state while retrying`(
        playbackState: Int,
    ) {
        assertThat(miniPlayerControlFor(playbackState, true, false))
            .isEqualTo(MiniPlayerControl.Loading)
    }

    @ParameterizedTest(name = "state {0}")
    @ValueSource(
        ints = [
            Player.STATE_IDLE,
            Player.STATE_BUFFERING,
            Player.STATE_READY,
            Player.STATE_ENDED,
        ]
    )
    fun `test that miniPlayerControlFor shows the play pause button when the notification is dismissed`(
        playbackState: Int,
    ) {
        assertThat(miniPlayerControlFor(playbackState, true, true))
            .isEqualTo(MiniPlayerControl.PlayPause)
    }

    @ParameterizedTest(name = "state {0} -> {1}")
    @MethodSource("statesWithoutRetry")
    internal fun `test that miniPlayerControlFor follows the playback state when no retry is running`(
        playbackState: Int,
        expected: MiniPlayerControl,
    ) {
        assertThat(miniPlayerControlFor(playbackState, false, false)).isEqualTo(expected)
    }

    private fun statesWithoutRetry(): Stream<Arguments> = Stream.of(
        // The player is idle before it is prepared and after it is stopped, and nothing is
        // retrying, so the slot stays empty.
        Arguments.of(Player.STATE_IDLE, MiniPlayerControl.None),
        Arguments.of(Player.STATE_BUFFERING, MiniPlayerControl.Loading),
        Arguments.of(Player.STATE_READY, MiniPlayerControl.PlayPause),
        Arguments.of(Player.STATE_ENDED, MiniPlayerControl.PlayPause),
    )
}
