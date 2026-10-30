package mega.privacy.android.feature.sync.ui.views

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidThemeForPreviews
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp")
internal class SwipeToClearRowTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val rowText = "Resolved issue"
    private val clearLabel = "Clear"

    @Test
    fun `test that swiping the row to the left past the threshold invokes onSwipeCleared and onClear once`() {
        val calls = mutableListOf<String>()
        val generation = mutableIntStateOf(0)
        composeTestRule.setContent {
            // onClear is a new lambda in each composition, so a stale onClear is recorded as such,
            // and an effect that restarts on a new onClear while the row is dismissed clears again.
            val currentGeneration = generation.intValue
            RowUnderTest(
                onClear = {
                    val stale = currentGeneration != generation.intValue
                    calls += if (stale) "staleOnClear" else "onClear"
                    generation.intValue = currentGeneration + 1
                },
                onSwipeCleared = { calls += "onSwipeCleared" },
            )
        }
        composeTestRule.runOnIdle { generation.intValue++ }

        swipeRowLeft()

        assertThat(calls).containsExactly("onSwipeCleared", "onClear").inOrder()
    }

    @Test
    fun `test that swiping the row to the left less than the threshold does not invoke onClear`() {
        var clearCount = 0
        setRow(onClear = { clearCount++ })

        composeTestRule.onNodeWithTag(TEST_TAG_SWIPE_TO_CLEAR_ROW).performTouchInput {
            swipeLeft(startX = width.toFloat(), endX = width * 0.8f)
        }
        composeTestRule.waitForIdle()

        assertThat(clearCount).isEqualTo(0)
        composeTestRule.onNodeWithText(rowText, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `test that swiping the row to the right does not invoke onClear`() {
        var clearCount = 0
        setRow(onClear = { clearCount++ })

        composeTestRule.onNodeWithTag(TEST_TAG_SWIPE_TO_CLEAR_ROW).performTouchInput {
            swipeRight()
        }
        composeTestRule.waitForIdle()

        assertThat(clearCount).isEqualTo(0)
        composeTestRule.onNodeWithText(rowText, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `test that the clear custom action invokes onClear and not onSwipeCleared`() {
        var clearCount = 0
        var swipeCount = 0
        setRow(onClear = { clearCount++ }, onSwipeCleared = { swipeCount++ })

        val actions = composeTestRule.onNodeWithText(rowText)
            .fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertThat(actions.map { it.label }).containsExactly(clearLabel)
        composeTestRule.runOnUiThread { actions.single().action() }
        composeTestRule.waitForIdle()

        assertThat(clearCount).isEqualTo(1)
        assertThat(swipeCount).isEqualTo(0)
    }

    @Test
    fun `test that the row snaps back when it is still shown after the clear reset delay`() {
        var clearCount = 0
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { RowUnderTest(onClear = { clearCount++ }) }

        swipeRowLeft()
        assertThat(clearCount).isEqualTo(1)
        composeTestRule.onNodeWithText(rowText, useUnmergedTree = true).assertIsNotDisplayed()

        advanceClock(2_000L)

        composeTestRule.onNodeWithText(rowText, useUnmergedTree = true).assertIsDisplayed()

        swipeRowLeft()
        restorationTester.emulateSavedInstanceStateRestore()
        advanceClock(2_000L)

        assertThat(clearCount).isEqualTo(2)
        composeTestRule.onNodeWithText(rowText, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `test that the row does not snap back when it leaves the composition after the clear`() {
        val rows = mutableStateListOf(rowText)
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                Column {
                    rows.forEach { row ->
                        key(row) {
                            SwipeToClearRow(
                                clearActionLabel = clearLabel,
                                onClear = { rows.remove(row) },
                            ) {
                                Text(text = row, modifier = it)
                            }
                        }
                    }
                }
            }
        }

        swipeRowLeft()
        advanceClock(2_000L)

        assertThat(rows).isEmpty()
        composeTestRule.onNodeWithText(rowText, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `test that the reset does not perform a haptic tick`() {
        val hapticFeedback = CountingHapticFeedback()
        composeTestRule.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides hapticFeedback) {
                AndroidThemeForPreviews {
                    SwipeToClearRow(clearActionLabel = clearLabel, onClear = {}) {
                        Text(text = rowText, modifier = it)
                    }
                }
            }
        }

        swipeRowLeft()
        assertThat(hapticFeedback.count).isEqualTo(1)

        advanceClock(2_000L)

        assertThat(hapticFeedback.count).isEqualTo(1)
        composeTestRule.onNodeWithText(rowText, useUnmergedTree = true).assertIsDisplayed()
    }

    private fun setRow(onClear: () -> Unit, onSwipeCleared: () -> Unit = {}) {
        composeTestRule.setContent {
            RowUnderTest(onClear = onClear, onSwipeCleared = onSwipeCleared)
        }
    }

    @Composable
    private fun RowUnderTest(onClear: () -> Unit, onSwipeCleared: () -> Unit = {}) {
        AndroidThemeForPreviews {
            SwipeToClearRow(
                clearActionLabel = clearLabel,
                onClear = onClear,
                onSwipeCleared = onSwipeCleared,
            ) {
                Text(text = rowText, modifier = it)
            }
        }
    }

    private fun swipeRowLeft() {
        composeTestRule.onNodeWithTag(TEST_TAG_SWIPE_TO_CLEAR_ROW).performTouchInput {
            swipeLeft()
        }
        composeTestRule.waitForIdle()
    }

    private fun advanceClock(millis: Long) {
        composeTestRule.mainClock.advanceTimeBy(millis)
        composeTestRule.waitForIdle()
    }

    private class CountingHapticFeedback : HapticFeedback {
        var count = 0

        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            count++
        }
    }
}
