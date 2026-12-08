package mega.privacy.android.feature.mediaplayer.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class ClearFocusOnEnterEffectTest {

    // Enable touch mode, as on a phone, because outside touch mode the view moves a cleared focus
    // to the first focusable field again.
    private val touchModeRule = object : ExternalResource() {
        override fun before() {
            InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
        }
    }

    private val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(touchModeRule).around(composeTestRule)

    private var isPlayerShown by mutableStateOf(false)

    @Composable
    private fun SearchFieldBelow() {
        val focusRequester = remember { FocusRequester() }
        BasicTextField(
            value = "query",
            onValueChange = {},
            modifier = Modifier
                .focusRequester(focusRequester)
                .testTag(SEARCH_FIELD_TAG),
        )
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
    }

    private fun setContent() {
        composeTestRule.setContent {
            SearchFieldBelow()
            if (isPlayerShown) ClearFocusOnEnterEffect()
        }
    }

    @Test
    fun `test that ClearFocusOnEnterEffect clears the focus when both screens compose together`() {
        isPlayerShown = true
        setContent()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(SEARCH_FIELD_TAG).assertIsNotFocused()
    }

    @Test
    fun `test that ClearFocusOnEnterEffect clears the focus from a focused field when the player opens`() {
        setContent()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SEARCH_FIELD_TAG).assertIsFocused()

        isPlayerShown = true
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(SEARCH_FIELD_TAG).assertIsNotFocused()
    }
}

private const val SEARCH_FIELD_TAG = "clear_focus_on_enter_effect_test:search_field"
