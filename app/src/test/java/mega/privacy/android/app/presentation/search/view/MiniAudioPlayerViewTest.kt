package mega.privacy.android.app.presentation.search.view

import android.app.Application
import android.view.ContextThemeWrapper
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.testing.TestLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.R
import mega.privacy.android.app.mediaplayer.miniplayer.MiniAudioPlayerController
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class MiniAudioPlayerViewTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var isDisplayed by mutableStateOf(true)

    @After
    fun tearDown() {
        MiniAudioPlayerController.notifyAudioPlayerPlaying(false)
    }

    private fun setContent(lifecycleOwner: LifecycleOwner? = null) {
        composeRule.setContent {
            val owner = lifecycleOwner ?: LocalLifecycleOwner.current
            // The layout of the view reads attributes of the app theme.
            val context = ContextThemeWrapper(LocalContext.current, R.style.Theme_Mega)
            CompositionLocalProvider(LocalContext provides context) {
                if (isDisplayed) {
                    MiniAudioPlayerView(lifecycleOwner = owner)
                }
            }
        }
    }

    @Test
    fun `test that the service connection is released when the view leaves the composition`() {
        setContent()
        composeRule.waitForIdle()
        MiniAudioPlayerController.notifyAudioPlayerPlaying(true)
        composeRule.waitForIdle()
        val application = shadowOf(ApplicationProvider.getApplicationContext<Application>())
        assertThat(application.boundServiceConnections).hasSize(1)

        isDisplayed = false
        composeRule.waitForIdle()

        assertThat(application.boundServiceConnections).isEmpty()
        assertThat(application.unboundServiceConnections).hasSize(1)
    }

    @Test
    fun `test that the view does not bind to the service again after it left the composition`() {
        setContent()
        composeRule.waitForIdle()
        isDisplayed = false
        composeRule.waitForIdle()

        MiniAudioPlayerController.notifyAudioPlayerPlaying(true)
        composeRule.waitForIdle()

        val application = shadowOf(ApplicationProvider.getApplicationContext<Application>())
        assertThat(application.boundServiceConnections).isEmpty()
    }

    @Test
    fun `test that the view leaves the composition without an error after its lifecycle was destroyed`() {
        val lifecycleOwner = TestLifecycleOwner(Lifecycle.State.RESUMED)
        setContent(lifecycleOwner)
        composeRule.waitForIdle()
        MiniAudioPlayerController.notifyAudioPlayerPlaying(true)
        composeRule.waitForIdle()
        composeRule.runOnUiThread { lifecycleOwner.currentState = Lifecycle.State.DESTROYED }
        composeRule.waitForIdle()

        isDisplayed = false
        composeRule.waitForIdle()

        val application = shadowOf(ApplicationProvider.getApplicationContext<Application>())
        assertThat(application.unboundServiceConnections).hasSize(1)
    }
}
