package mega.privacy.android.feature.chat.navigation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class ChatRoomSheetOpenerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `test that the opener hides the keyboard and opens the sheet when the keyboard is hidden`() {
        val focusManager = mock<FocusManager>()
        val keyboardController = mock<SoftwareKeyboardController>()
        val opened = mutableListOf<NavKey>()
        lateinit var openSheet: (NavKey) -> Unit
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalFocusManager provides focusManager,
                LocalSoftwareKeyboardController provides keyboardController,
            ) {
                openSheet = rememberChatRoomSheetOpener(navigate = { opened.add(it) })
            }
        }

        composeTestRule.runOnIdle { openSheet(KEY) }

        composeTestRule.runOnIdle {
            verify(focusManager).clearFocus(any())
            verify(keyboardController).hide()
            assertThat(opened).containsExactly(KEY)
        }
    }

    @Test
    fun `test that awaitKeyboardHidden waits until the keyboard height is 0`() = runTest {
        val keyboardHeight = mutableIntStateOf(KEYBOARD_HEIGHT)
        var isDone = false
        launch {
            awaitKeyboardHidden(keyboardHeight = { keyboardHeight.intValue })
            isDone = true
        }
        runCurrent()
        assertThat(isDone).isFalse()

        keyboardHeight.intValue = 0
        Snapshot.sendApplyNotifications()
        runCurrent()

        assertThat(isDone).isTrue()
    }

    @Test
    fun `test that awaitKeyboardHidden returns after the timeout when the keyboard stays visible`() =
        runTest {
            var isDone = false
            launch {
                awaitKeyboardHidden(keyboardHeight = { KEYBOARD_HEIGHT }, timeout = 1.seconds)
                isDone = true
            }
            advanceTimeBy(999)
            assertThat(isDone).isFalse()

            advanceTimeBy(2)

            assertThat(isDone).isTrue()
        }

    private data object TestNavKey : NavKey

    private companion object {
        const val KEYBOARD_HEIGHT = 300
        val KEY: NavKey = TestNavKey
    }
}
