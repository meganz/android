package mega.privacy.android.feature.texteditor.components

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidThemeForPreviews
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TextEditorEditModeMenuTest {

    @get:Rule
    var composeRule = createComposeRule()

    private val selections = mutableListOf<Boolean>()

    private class FakeHistory(
        override val canUndo: Boolean,
        override val canRedo: Boolean,
    ) : EditHistory {
        val calls = mutableListOf<String>()
        override fun undo() {
            calls += "undo"
        }

        override fun redo() {
            calls += "redo"
        }
    }

    private fun setMenu(isFormattedMode: Boolean = true, history: EditHistory? = null) {
        composeRule.setContent {
            AndroidThemeForPreviews {
                TextEditorEditModeMenu(
                    isFormattedMode = isFormattedMode,
                    onSelectFormattedMode = selections::add,
                    history = history,
                )
            }
        }
    }

    @Test
    fun `test that the menu is closed until the button is tapped`() {
        setMenu()

        composeRule.onNodeWithText("Plain text").assertDoesNotExist()

        composeRule.onNodeWithTag(TEXT_EDITOR_EDIT_MODE_MENU_BUTTON_TAG).performClick()

        composeRule.onNodeWithText("Plain text").assertIsDisplayed()
        composeRule.onNodeWithText("Rich text").assertIsDisplayed()
    }

    @Test
    fun `test that selecting plain text reports rich text off`() {
        setMenu(isFormattedMode = true)

        composeRule.onNodeWithTag(TEXT_EDITOR_EDIT_MODE_MENU_BUTTON_TAG).performClick()
        composeRule.onNodeWithText("Plain text").performClick()

        assertThat(selections).containsExactly(false)
    }

    @Test
    fun `test that selecting rich text reports rich text on`() {
        setMenu(isFormattedMode = false)

        composeRule.onNodeWithTag(TEXT_EDITOR_EDIT_MODE_MENU_BUTTON_TAG).performClick()
        composeRule.onNodeWithText("Rich text").performClick()

        assertThat(selections).containsExactly(true)
    }

    @Test
    fun `test that only the active mode is checked`() {
        setMenu(isFormattedMode = true)

        composeRule.onNodeWithTag(TEXT_EDITOR_EDIT_MODE_MENU_BUTTON_TAG).performClick()

        composeRule.onAllNodesWithContentDescription("Selected").assertCountEquals(1)
        composeRule.onNode(hasText("Rich text") and hasContentDescription("Selected"))
            .assertIsDisplayed()
    }

    @Test
    fun `test that the menu closes after a selection`() {
        setMenu()

        composeRule.onNodeWithTag(TEXT_EDITOR_EDIT_MODE_MENU_BUTTON_TAG).performClick()
        composeRule.onNodeWithText("Plain text").performClick()

        composeRule.onNodeWithText("Plain text").assertDoesNotExist()
    }

    @Test
    fun `test that the history rows show only when a history is given`() {
        setMenu()

        composeRule.onNodeWithTag(TEXT_EDITOR_EDIT_MODE_MENU_BUTTON_TAG).performClick()

        composeRule.onNodeWithTag(TEXT_EDITOR_EDIT_MODE_MENU_UNDO_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(TEXT_EDITOR_EDIT_MODE_MENU_REDO_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that undo calls the history and closes the menu`() {
        val history = FakeHistory(canUndo = true, canRedo = false)
        setMenu(history = history)

        composeRule.onNodeWithTag(TEXT_EDITOR_EDIT_MODE_MENU_BUTTON_TAG).performClick()
        composeRule.onNodeWithTag(TEXT_EDITOR_EDIT_MODE_MENU_UNDO_TAG).performClick()

        assertThat(history.calls).containsExactly("undo")
        composeRule.onNodeWithTag(TEXT_EDITOR_EDIT_MODE_MENU_UNDO_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that a disabled redo row does not call the history`() {
        val history = FakeHistory(canUndo = true, canRedo = false)
        setMenu(history = history)

        composeRule.onNodeWithTag(TEXT_EDITOR_EDIT_MODE_MENU_BUTTON_TAG).performClick()
        composeRule.onNodeWithTag(TEXT_EDITOR_EDIT_MODE_MENU_REDO_TAG)
            .assertIsNotEnabled()
            .performClick()

        assertThat(history.calls).isEmpty()
    }
}
