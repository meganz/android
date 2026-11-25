package mega.privacy.android.app.mediaplayer.service

import androidx.media3.common.Player
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ShuffleSettingTest {

    private lateinit var player: Player

    @BeforeEach
    fun setUp() {
        player = mock()
    }

    private fun playerWith(itemCount: Int, shuffled: Boolean) {
        whenever(player.mediaItemCount).thenReturn(itemCount)
        whenever(player.shuffleModeEnabled).thenReturn(shuffled)
    }

    @ParameterizedTest(name = "setting {0}, {1} items, shuffled {2} -> {3}")
    @CsvSource(
        "true, 3, false, true",
        "true, 5, false, true",
        "true, 2, true, false",
        "true, 1, true, false",
        "false, 5, true, false",
    )
    fun `test that applyShuffleSetting sets the shuffle mode the setting and the queue call for`(
        setting: Boolean,
        itemCount: Int,
        shuffled: Boolean,
        expected: Boolean,
    ) {
        playerWith(itemCount, shuffled)

        applyShuffleSetting(player, setting)

        verify(player).shuffleModeEnabled = expected
    }

    @ParameterizedTest(name = "setting {0}, {1} items, shuffled {2}")
    @CsvSource(
        "true, 5, true",
        "false, 5, false",
        "false, 2, false",
        "true, 2, false",
    )
    fun `test that applyShuffleSetting leaves a player that already matches`(
        setting: Boolean,
        itemCount: Int,
        shuffled: Boolean,
    ) {
        playerWith(itemCount, shuffled)

        applyShuffleSetting(player, setting)

        verify(player, never()).shuffleModeEnabled = any()
    }

    @Test
    fun `test that applyShuffleSetting does nothing before the setting is read`() {
        playerWith(itemCount = 5, shuffled = false)

        applyShuffleSetting(player, null)

        verify(player, never()).shuffleModeEnabled = any()
    }

    @Test
    fun `test that applyShuffleSetting does nothing while the player holds no queue`() {
        playerWith(itemCount = 0, shuffled = true)

        applyShuffleSetting(player, false)

        verify(player, never()).shuffleModeEnabled = any()
    }

    @ParameterizedTest(name = "enabled {0}, saved {1}")
    @CsvSource("true, false", "false, true", "true, ")
    fun `test that shuffleSettingToSave saves a change the user made`(
        enabled: Boolean,
        saved: Boolean?,
    ) {
        playerWith(itemCount = 5, shuffled = enabled)

        assertThat(shuffleSettingToSave(player, enabled, saved)).isEqualTo(enabled)
    }

    @Test
    fun `test that shuffleSettingToSave keeps the setting when a short queue turns shuffle off`() {
        playerWith(itemCount = 2, shuffled = false)

        assertThat(shuffleSettingToSave(player, enabled = false, setting = true)).isNull()
    }

    @Test
    fun `test that shuffleSettingToSave saves nothing when the setting already matches`() {
        playerWith(itemCount = 5, shuffled = true)

        assertThat(shuffleSettingToSave(player, enabled = true, setting = true)).isNull()
    }
}
