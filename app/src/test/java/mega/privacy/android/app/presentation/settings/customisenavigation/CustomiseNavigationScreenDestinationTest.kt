package mega.privacy.android.app.presentation.settings.customisenavigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.presentation.settings.SettingsActivity
import mega.privacy.android.app.presentation.settings.SettingsFragment
import mega.privacy.android.app.presentation.settings.model.customiseNavigationTargetPreference
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.CustomiseNavigationNavKey
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.verifyNoMoreInteractions
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class CustomiseNavigationScreenDestinationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val navigationHandler = mock<NavigationHandler>()

    private val lifecycleOwner = object : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply {
            currentState = Lifecycle.State.RESUMED
        }
        override val lifecycle: Lifecycle = registry
    }

    private lateinit var exit: () -> Unit

    @Test
    fun `test that exit opens settings without changing the back stack when returnToSettings is true`() {
        setContent(CustomiseNavigationNavKey(returnToSettings = true))

        composeRule.runOnIdle { exit() }

        val started = shadowOf(composeRule.activity).nextStartedActivity
        assertThat(started.component?.className).isEqualTo(SettingsActivity::class.java.name)
        assertThat(started.getStringExtra(SettingsFragment.INITIAL_PREFERENCE))
            .isEqualTo(customiseNavigationTargetPreference.preferenceId)
        verifyNoInteractions(navigationHandler)
    }

    @Test
    fun `test that exit removes the key when the screen stops after settings opens`() {
        val key = CustomiseNavigationNavKey(returnToSettings = true)
        setContent(key)

        composeRule.runOnIdle { exit() }
        stopScreen()

        verify(navigationHandler).remove(key)
        verifyNoMoreInteractions(navigationHandler)
    }

    @Test
    fun `test that exit removes the key when the screen resumes without stopping after settings opens`() {
        val key = CustomiseNavigationNavKey(returnToSettings = true)
        setContent(key)

        composeRule.runOnIdle { exit() }
        composeRule.runOnIdle { lifecycleOwner.registry.currentState = Lifecycle.State.STARTED }
        composeRule.runOnIdle { lifecycleOwner.registry.currentState = Lifecycle.State.RESUMED }
        composeRule.waitForIdle()

        verify(navigationHandler).remove(key)
        verifyNoMoreInteractions(navigationHandler)
    }

    @Test
    fun `test that exit opens settings only once when called twice`() {
        setContent(CustomiseNavigationNavKey(returnToSettings = true))

        composeRule.runOnIdle {
            exit()
            exit()
        }

        val shadowActivity = shadowOf(composeRule.activity)
        assertThat(shadowActivity.nextStartedActivity).isNotNull()
        assertThat(shadowActivity.nextStartedActivity).isNull()
    }

    @Test
    fun `test that exit opens settings again when the same composition resumes after stop`() {
        setContent(CustomiseNavigationNavKey(returnToSettings = true))
        val shadowActivity = shadowOf(composeRule.activity)
        composeRule.runOnIdle { exit() }
        assertThat(shadowActivity.nextStartedActivity).isNotNull()
        stopScreen()

        composeRule.runOnIdle { lifecycleOwner.registry.currentState = Lifecycle.State.RESUMED }
        composeRule.runOnIdle { exit() }

        assertThat(shadowActivity.nextStartedActivity).isNotNull()
    }

    @Test
    fun `test that the key is not removed when the screen stops without exit`() {
        setContent(CustomiseNavigationNavKey(returnToSettings = true))

        stopScreen()

        verifyNoInteractions(navigationHandler)
    }

    @Test
    fun `test that exit navigates back when returnToSettings is false`() {
        setContent(CustomiseNavigationNavKey())

        composeRule.runOnIdle { exit() }

        verify(navigationHandler).back()
        verifyNoMoreInteractions(navigationHandler)
        assertThat(shadowOf(composeRule.activity).nextStartedActivity).isNull()
    }

    private fun setContent(key: CustomiseNavigationNavKey) {
        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                exit = rememberExitCustomiseNavigation(key, navigationHandler)
            }
        }
    }

    private fun stopScreen() {
        composeRule.runOnIdle { lifecycleOwner.registry.currentState = Lifecycle.State.CREATED }
        composeRule.waitForIdle()
    }
}
