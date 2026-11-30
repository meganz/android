package mega.privacy.android.feature.mediaplayer.videoplayer.navigation

import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerOrientation
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.spy
import org.mockito.kotlin.whenever
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class RequestedOrientationEffectTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private var orientation by mutableStateOf<VideoPlayerOrientation?>(null)
    private var isPlayerShown by mutableStateOf(true)

    private val lifecycle = mock<Lifecycle>()
    private lateinit var activity: ComponentActivity

    @Before
    fun setUp() {
        activity = spy(composeTestRule.activity)
        whenever(activity.lifecycle).thenReturn(lifecycle)
        setLifecycleState(Lifecycle.State.RESUMED)
    }

    private fun setLifecycleState(state: Lifecycle.State) {
        whenever(lifecycle.currentState).thenReturn(state)
    }

    private fun setEffect() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivity provides activity) {
                if (isPlayerShown) RequestedOrientationEffect(orientation)
            }
        }
    }

    @Test
    fun `test that RequestedOrientationEffect leaves the orientation alone until one is picked`() {
        setEffect()
        composeTestRule.waitForIdle()

        assertThat(activity.requestedOrientation)
            .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
    }

    @Test
    fun `test that RequestedOrientationEffect locks the activity to the picked orientation`() {
        setEffect()

        orientation = VideoPlayerOrientation.Landscape
        composeTestRule.waitForIdle()
        assertThat(activity.requestedOrientation)
            .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)

        orientation = VideoPlayerOrientation.Portrait
        composeTestRule.waitForIdle()
        assertThat(activity.requestedOrientation)
            .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
    }

    @Test
    fun `test that RequestedOrientationEffect restores the previous orientation when the player closes`() {
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        setEffect()
        orientation = VideoPlayerOrientation.Landscape
        composeTestRule.waitForIdle()

        isPlayerShown = false
        composeTestRule.waitForIdle()

        assertThat(activity.requestedOrientation)
            .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT)
    }

    @Test
    fun `test that RequestedOrientationEffect keeps the lock while the activity is destroyed`() {
        setEffect()
        orientation = VideoPlayerOrientation.Landscape
        composeTestRule.waitForIdle()

        setLifecycleState(Lifecycle.State.DESTROYED)
        isPlayerShown = false
        composeTestRule.waitForIdle()

        assertThat(activity.requestedOrientation)
            .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
    }

    @Test
    fun `test that RequestedOrientationEffect restores the original orientation after a recreation`() {
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent {
            CompositionLocalProvider(LocalActivity provides activity) {
                if (isPlayerShown) RequestedOrientationEffect(orientation)
            }
        }
        orientation = VideoPlayerOrientation.Landscape
        composeTestRule.waitForIdle()

        setLifecycleState(Lifecycle.State.DESTROYED)
        restorationTester.emulateSavedInstanceStateRestore()
        setLifecycleState(Lifecycle.State.RESUMED)
        isPlayerShown = false
        composeTestRule.waitForIdle()

        assertThat(activity.requestedOrientation)
            .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT)
    }
}
