package mega.privacy.android.app.mediaplayer.service

import androidx.media3.common.Player
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

/**
 * Covers how [applyPlaybackSpeedIfStillCurrent] guards the speed it was given.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ApplyPlaybackSpeedIfStillCurrentTest {

    private lateinit var player: Player

    @BeforeEach
    fun setUp() {
        player = mock()
    }

    @Test
    fun `test that applyPlaybackSpeedIfStillCurrent sets the speed when the track is still current`() {
        applyPlaybackSpeedIfStillCurrent(
            player = player,
            targetHandle = HANDLE,
            currentHandle = HANDLE,
            speed = 1.5f,
        )

        verify(player).setPlaybackSpeed(1.5f)
    }

    @Test
    fun `test that applyPlaybackSpeedIfStillCurrent does nothing when another track became current`() {
        applyPlaybackSpeedIfStillCurrent(
            player = player,
            targetHandle = HANDLE,
            currentHandle = 999L,
            speed = 1.5f,
        )

        verify(player, never()).setPlaybackSpeed(any())
    }

    @Test
    fun `test that applyPlaybackSpeedIfStillCurrent does nothing when no track is current`() {
        applyPlaybackSpeedIfStillCurrent(
            player = player,
            targetHandle = HANDLE,
            currentHandle = null,
            speed = 1.5f,
        )

        verify(player, never()).setPlaybackSpeed(any())
    }

    @Test
    fun `test that applyPlaybackSpeedIfStillCurrent raises a speed the player would reject`() {
        applyPlaybackSpeedIfStillCurrent(
            player = player,
            targetHandle = HANDLE,
            currentHandle = HANDLE,
            speed = 0f,
        )

        verify(player).setPlaybackSpeed(0.5f)
    }

    @Test
    fun `test that applyPlaybackSpeedIfStillCurrent lowers a speed above the range`() {
        applyPlaybackSpeedIfStillCurrent(
            player = player,
            targetHandle = HANDLE,
            currentHandle = HANDLE,
            speed = 50f,
        )

        verify(player).setPlaybackSpeed(2f)
    }

    private companion object {
        const val HANDLE = 123456L
    }
}
