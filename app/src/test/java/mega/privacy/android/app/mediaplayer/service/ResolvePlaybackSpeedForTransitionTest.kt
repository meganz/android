package mega.privacy.android.app.mediaplayer.service

import androidx.media3.common.Player
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows

/**
 * Covers which speed [resolvePlaybackSpeedForTransition] asks for on a media item transition.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ResolvePlaybackSpeedForTransitionTest {

    @Test
    fun `test that resolvePlaybackSpeedForTransition returns the stored speed`() = runTest {
        val speed = resolvePlaybackSpeedForTransition(
            reason = Player.MEDIA_ITEM_TRANSITION_REASON_AUTO,
            handle = HANDLE,
            isPhaseTwoEnabled = { true },
            getStoredSpeed = { 1.5f },
        )

        assertThat(speed).isEqualTo(1.5f)
    }

    @Test
    fun `test that resolvePlaybackSpeedForTransition returns null when the flag is off`() = runTest {
        var storeWasRead = false

        val speed = resolvePlaybackSpeedForTransition(
            reason = Player.MEDIA_ITEM_TRANSITION_REASON_AUTO,
            handle = HANDLE,
            isPhaseTwoEnabled = { false },
            getStoredSpeed = { storeWasRead = true; 1.5f },
        )

        assertThat(speed).isNull()
        assertThat(storeWasRead).isFalse()
    }

    @Test
    fun `test that resolvePlaybackSpeedForTransition returns null when the track repeats`() =
        runTest {
            var flagWasRead = false

            val speed = resolvePlaybackSpeedForTransition(
                reason = Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT,
                handle = HANDLE,
                isPhaseTwoEnabled = { flagWasRead = true; true },
                getStoredSpeed = { 1.5f },
            )

            assertThat(speed).isNull()
            assertThat(flagWasRead).isFalse()
        }

    @Test
    fun `test that resolvePlaybackSpeedForTransition returns the default speed when the store fails`() =
        runTest {
            val speed = resolvePlaybackSpeedForTransition(
                reason = Player.MEDIA_ITEM_TRANSITION_REASON_AUTO,
                handle = HANDLE,
                isPhaseTwoEnabled = { true },
                getStoredSpeed = { throw IllegalStateException("database unavailable") },
            )

            assertThat(speed).isEqualTo(1f)
        }

    @Test
    fun `test that resolvePlaybackSpeedForTransition rethrows a cancellation`() = runTest {
        assertThrows<CancellationException> {
            resolvePlaybackSpeedForTransition(
                reason = Player.MEDIA_ITEM_TRANSITION_REASON_AUTO,
                handle = HANDLE,
                isPhaseTwoEnabled = { true },
                getStoredSpeed = { throw CancellationException("cancelled") },
            )
        }
    }

    private companion object {
        const val HANDLE = 123456L
    }
}
