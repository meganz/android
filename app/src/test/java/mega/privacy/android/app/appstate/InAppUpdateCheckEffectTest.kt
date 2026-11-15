package mega.privacy.android.app.appstate

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.passcode.check.model.PasscodeCheckState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InAppUpdateCheckEffectTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private var checkCount = 0
    private var session: Any? by mutableStateOf(null)
    private var passcodeState: PasscodeCheckState by mutableStateOf(PasscodeCheckState.Loading)

    private fun setContent(
        initialSession: Any?,
        initialPasscodeState: PasscodeCheckState,
    ) {
        session = initialSession
        passcodeState = initialPasscodeState
        composeTestRule.setContent {
            InAppUpdateCheckEffect(
                session = session,
                passcodeState = passcodeState,
                onCheckForAppUpdates = { checkCount++ },
            )
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `test that check is not called when passcode is locked`() {
        setContent(initialSession = SESSION, initialPasscodeState = PasscodeCheckState.Locked)

        assertThat(checkCount).isEqualTo(0)
    }

    @Test
    fun `test that check is not called when passcode is loading`() {
        setContent(initialSession = SESSION, initialPasscodeState = PasscodeCheckState.Loading)

        assertThat(checkCount).isEqualTo(0)
    }

    @Test
    fun `test that check is called when passcode is unlocked`() {
        setContent(initialSession = SESSION, initialPasscodeState = PasscodeCheckState.UnLocked)

        assertThat(checkCount).isEqualTo(1)
    }

    @Test
    fun `test that check is called when passcode changes from locked to unlocked`() {
        setContent(initialSession = SESSION, initialPasscodeState = PasscodeCheckState.Locked)

        passcodeState = PasscodeCheckState.UnLocked
        composeTestRule.waitForIdle()

        assertThat(checkCount).isEqualTo(1)
    }

    @Test
    fun `test that check is called once when passcode locks and unlocks again in the same session`() {
        setContent(initialSession = SESSION, initialPasscodeState = PasscodeCheckState.UnLocked)

        passcodeState = PasscodeCheckState.Locked
        composeTestRule.waitForIdle()
        passcodeState = PasscodeCheckState.UnLocked
        composeTestRule.waitForIdle()

        assertThat(checkCount).isEqualTo(1)
    }

    @Test
    fun `test that check is not called when there is no session`() {
        setContent(initialSession = null, initialPasscodeState = PasscodeCheckState.UnLocked)

        assertThat(checkCount).isEqualTo(0)
    }

    @Test
    fun `test that check is called again when the session changes`() {
        setContent(initialSession = SESSION, initialPasscodeState = PasscodeCheckState.UnLocked)

        session = "other-session"
        composeTestRule.waitForIdle()

        assertThat(checkCount).isEqualTo(2)
    }

    private companion object {
        const val SESSION = "session"
    }
}
