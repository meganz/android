package mega.privacy.android.feature.clouddrive.presentation.search

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.nodecomponents.action.MultiNodeActionHandler
import mega.privacy.android.navigation.contract.state.LocalMiniAudioPlayer
import mega.privacy.android.navigation.contract.state.MiniAudioPlayerSlot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.Q])
class SearchBottomBarTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `test that the mini audio player is displayed when not in selection mode`() {
        setupBottomBar(isInSelectionMode = false, miniAudioPlayer = StandInMiniAudioPlayer)

        composeRule.onNodeWithTag(MINI_AUDIO_PLAYER_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the mini audio player is not displayed when in selection mode`() {
        setupBottomBar(isInSelectionMode = true, miniAudioPlayer = StandInMiniAudioPlayer)

        composeRule.onNodeWithTag(MINI_AUDIO_PLAYER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the bottom bar measures zero when the mini audio player and the actions are absent`() {
        // The no-op slot is what a host provides while no audio plays. The scaffold insets the
        // content by the navigation bar only while the bar measures 0x0, so a width of its own
        // would cost the search results that inset.
        setupBottomBar(isInSelectionMode = false)

        val bounds = composeRule.onNodeWithTag(BOTTOM_BAR_WRAPPER_TAG).getBoundsInRoot()
        assertThat((bounds.right - bounds.left).value).isEqualTo(0f)
        assertThat((bounds.bottom - bounds.top).value).isEqualTo(0f)
    }

    private fun setupBottomBar(
        isInSelectionMode: Boolean,
        miniAudioPlayer: MiniAudioPlayerSlot = NoOpMiniAudioPlayer,
    ) {
        composeRule.setContent {
            AndroidThemeForPreviews {
                CompositionLocalProvider(LocalMiniAudioPlayer provides miniAudioPlayer) {
                    Box(Modifier.testTag(BOTTOM_BAR_WRAPPER_TAG)) {
                        SearchBottomBar(
                            isInSelectionMode = isInSelectionMode,
                            availableActions = emptyList(),
                            visibleActions = emptyList(),
                            multiNodeActionHandler = MultiNodeActionHandler { _, _ -> },
                            selectedNodes = emptyList(),
                            isSelecting = false,
                        )
                    }
                }
            }
        }
    }
}

/** Matches the default of [LocalMiniAudioPlayer], which a host leaves in place while no audio plays. */
private val NoOpMiniAudioPlayer: MiniAudioPlayerSlot = { _, _ -> }

/** Given a height, so that asserting it is displayed also proves the bar lays it out. */
private val StandInMiniAudioPlayer: MiniAudioPlayerSlot = { modifier, _ ->
    Box(modifier.height(MINI_AUDIO_PLAYER_HEIGHT).testTag(MINI_AUDIO_PLAYER_TAG))
}

private const val MINI_AUDIO_PLAYER_TAG = "search_bottom_bar:mini_audio_player"
private const val BOTTOM_BAR_WRAPPER_TAG = "search_bottom_bar:wrapper"
private val MINI_AUDIO_PLAYER_HEIGHT = 64.dp
