package mega.privacy.android.app.presentation.security.check

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.material.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.MutableStateFlow
import mega.privacy.android.feature.passcode.check.PasscodeCheckViewModel
import mega.privacy.android.feature.passcode.check.model.PasscodeCheckState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub

@RunWith(AndroidJUnit4::class)
class PasscodeContainerTest {
    @get:Rule
    var composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val passcodeCheckViewModel = mock<PasscodeCheckViewModel>()

    @Test
    fun `test that content is shown if passcode is not locked`() {
        passcodeCheckViewModel.stub {
            on { state }.thenReturn(MutableStateFlow(PasscodeCheckState.UnLocked))
        }

        val expected = "Expected"
        composeTestRule.setContent {
            PasscodeContainer(
                passcodeUI = {},
                viewModel = passcodeCheckViewModel,
                content = { Text(expected) },
            )
        }

        composeTestRule.onNodeWithText(expected).assertIsDisplayed()
    }


    @Test
    fun `test that passcode dialog is displayed when locked`() {
        passcodeCheckViewModel.stub {
            on { state }.thenReturn(MutableStateFlow(PasscodeCheckState.Locked))
        }

        val expected = "Expected"

        composeTestRule.setContent {
            PasscodeContainer(
                passcodeUI = { Text(expected) },
                viewModel = passcodeCheckViewModel,
            ) {}
        }

        composeTestRule.onNodeWithText(expected).assertIsDisplayed()
    }

    @Test
    fun `test that passcode dialog is not displayed when unlocked`() {
        passcodeCheckViewModel.stub {
            on { state }.thenReturn(MutableStateFlow(PasscodeCheckState.UnLocked))
        }

        val notExpected = "Not Expected"

        composeTestRule.setContent {
            PasscodeContainer(
                passcodeUI = { Text(notExpected) },
                viewModel = passcodeCheckViewModel,
            ) {}
        }

        composeTestRule.onNodeWithText(notExpected).assertDoesNotExist()
    }

    @Test
    fun `test that loading is displayed while loading`() {
        passcodeCheckViewModel.stub {
            on { state }.thenReturn(MutableStateFlow(PasscodeCheckState.Loading))
        }

        val expected = "Expected"
        composeTestRule.setContent {
            PasscodeContainer(
                passcodeUI = {},
                viewModel = passcodeCheckViewModel,
                loading = { Text(expected) },
            )
        }

        composeTestRule.onNodeWithText(expected).assertIsDisplayed()
    }

    @Test
    fun `test that nothing is displayed while loading if no loading defined`() {
        passcodeCheckViewModel.stub {
            on { state }.thenReturn(MutableStateFlow(PasscodeCheckState.Loading))
        }

        val expected = "Expected"
        composeTestRule.setContent {
            PasscodeContainer(
                passcodeUI = {},
                viewModel = passcodeCheckViewModel,
                content = { Text(expected) },
            )
        }

        composeTestRule.onNodeWithText(expected).assertDoesNotExist()
    }

    @Test
    fun `test that content saveable state is restored when passcode unlocks after lock`() {
        val state = MutableStateFlow<PasscodeCheckState>(PasscodeCheckState.UnLocked)
        passcodeCheckViewModel.stub {
            on { this.state }.thenReturn(state)
        }

        composeTestRule.setContent {
            PasscodeContainer(
                passcodeUI = { Text("Locked") },
                viewModel = passcodeCheckViewModel,
            ) {
                var count by rememberSaveable { mutableIntStateOf(0) }
                Text(
                    text = "Count: $count",
                    modifier = Modifier.clickable { count++ },
                )
            }
        }

        composeTestRule.onNodeWithText("Count: 0").performClick()
        composeTestRule.onNodeWithText("Count: 1").assertIsDisplayed()

        state.value = PasscodeCheckState.Locked
        composeTestRule.onNodeWithText("Locked").assertIsDisplayed()
        composeTestRule.onNodeWithText("Count: 1").assertDoesNotExist()

        state.value = PasscodeCheckState.UnLocked
        composeTestRule.onNodeWithText("Count: 1").assertIsDisplayed()
    }
}