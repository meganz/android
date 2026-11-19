package mega.privacy.android.shared.nodes.dialog.batchrename

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameTextPosition
import mega.privacy.android.shared.nodes.dialog.batchrename.model.BatchRenameInput
import mega.privacy.android.shared.nodes.dialog.batchrename.model.BatchRenameMode
import mega.privacy.android.shared.nodes.dialog.batchrename.model.BatchRenameTextField
import mega.privacy.android.shared.nodes.dialog.batchrename.model.BatchRenameUiState
import mega.privacy.android.shared.nodes.R as NodesR
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.BatchRenameAddTextModeSelectedEvent
import mega.privacy.mobile.analytics.event.BatchRenameAddTextRenameButtonPressedEvent
import mega.privacy.mobile.analytics.event.BatchRenameDialogCancelledEvent
import mega.privacy.mobile.analytics.event.BatchRenameExtensionChangeConfirmedEvent
import mega.privacy.mobile.analytics.event.BatchRenameExtensionChangeDialogDisplayedEvent
import mega.privacy.mobile.analytics.event.BatchRenameReplaceTextModeSelectedEvent
import mega.privacy.mobile.analytics.event.BatchRenameReplaceTextRenameButtonPressedEvent
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class BatchRenameDialogViewTest {

    private val composeTestRule = createComposeRule()
    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val onModeSelected = mock<(BatchRenameMode) -> Unit>()
    private val onAddTextChanged = mock<(String) -> Unit>()
    private val onAddTextPositionSelected = mock<(BatchRenameTextPosition) -> Unit>()
    private val onFindTextChanged = mock<(String) -> Unit>()
    private val onReplaceWithTextChanged = mock<(String) -> Unit>()
    private val onRename = mock<() -> Unit>()
    private val onCancel = mock<() -> Unit>()

    private val addTextState = BatchRenameUiState(
        itemCount = 2,
        input = BatchRenameInput(addText = "_new"),
        example = "a_new.jpg",
        isRenameEnabled = true,
    )

    private val replaceState = BatchRenameUiState(
        itemCount = 2,
        input = BatchRenameInput(
            mode = BatchRenameMode.ReplaceText,
            findText = "a",
            replaceWithText = "b",
        ),
        example = "b.jpg",
        isRenameEnabled = true,
    )

    private fun setContent(uiState: BatchRenameUiState) {
        composeTestRule.setContent {
            BatchRenameDialogView(
                uiState = uiState,
                onModeSelected = onModeSelected,
                onAddTextChanged = onAddTextChanged,
                onAddTextPositionSelected = onAddTextPositionSelected,
                onFindTextChanged = onFindTextChanged,
                onReplaceWithTextChanged = onReplaceWithTextChanged,
                onRename = onRename,
                onCancel = onCancel,
            )
        }
    }

    private fun string(id: Int) = context.getString(id)

    private fun textField(tag: String) =
        composeTestRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(tag)))

    @Test
    fun `test that the add text fields show and rename is disabled when the text is empty`() {
        setContent(BatchRenameUiState(itemCount = 2))

        composeTestRule.onNodeWithTag(BATCH_RENAME_ADD_TEXT_FIELD_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BATCH_RENAME_POSITION_SELECTOR_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BATCH_RENAME_FIND_FIELD_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(BATCH_RENAME_EXAMPLE_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithText(string(sharedR.string.context_rename)).assertIsNotEnabled()
    }

    @Test
    fun `test that the title shows the item count`() {
        setContent(BatchRenameUiState(itemCount = 3))

        composeTestRule.onNodeWithText(
            context.resources.getQuantityString(sharedR.plurals.batch_rename_dialog_title, 3, 3)
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the replace text fields show in replace mode`() {
        setContent(replaceState)

        composeTestRule.onNodeWithTag(BATCH_RENAME_FIND_FIELD_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BATCH_RENAME_REPLACE_FIELD_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BATCH_RENAME_ADD_TEXT_FIELD_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(BATCH_RENAME_POSITION_SELECTOR_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the example shows the new name of the first item`() {
        setContent(addTextState)

        composeTestRule.onNodeWithText(
            context.getString(sharedR.string.batch_rename_example, "a_new.jpg")
        ).assertExists()
    }

    @Test
    fun `test that the field shows an error when it has invalid characters`() {
        setContent(
            addTextState.copy(fieldsWithInvalidCharacters = setOf(BatchRenameTextField.AddText))
        )

        composeTestRule.onNodeWithText(
            context.getString(
                sharedR.string.general_invalid_characters_defined,
                "\" * / : < > ? \\ |",
            )
        ).assertIsDisplayed()
    }

    @Test
    fun `test that rename calls onRename and tracks the add text event in add text mode`() {
        setContent(addTextState)

        composeTestRule.onNodeWithText(string(sharedR.string.context_rename)).performClick()

        verify(onRename).invoke()
        assertThat(analyticsRule.events).containsExactly(BatchRenameAddTextRenameButtonPressedEvent)
    }

    @Test
    fun `test that rename tracks the replace text event in replace text mode`() {
        setContent(replaceState)

        composeTestRule.onNodeWithText(string(sharedR.string.context_rename)).performClick()

        verify(onRename).invoke()
        assertThat(analyticsRule.events)
            .containsExactly(BatchRenameReplaceTextRenameButtonPressedEvent)
    }

    @Test
    fun `test that cancel calls onCancel and tracks the cancelled event`() {
        setContent(addTextState)

        composeTestRule.onNodeWithText(string(sharedR.string.general_dialog_cancel_button))
            .performClick()

        verify(onCancel).invoke()
        verify(onRename, never()).invoke()
        assertThat(analyticsRule.events).containsExactly(BatchRenameDialogCancelledEvent)
    }

    @Test
    fun `test that selecting a mode calls onModeSelected and tracks the mode event`() {
        setContent(addTextState)

        composeTestRule.onNodeWithTag(BATCH_RENAME_MODE_SELECTOR_TAG).performClick()
        composeTestRule.onNodeWithText(string(sharedR.string.batch_rename_mode_replace_text))
            .performClick()

        verify(onModeSelected).invoke(BatchRenameMode.ReplaceText)
        assertThat(analyticsRule.events).containsExactly(BatchRenameReplaceTextModeSelectedEvent)
    }

    @Test
    fun `test that typing in the add text field calls onAddTextChanged`() {
        setContent(BatchRenameUiState(itemCount = 2))

        textField(BATCH_RENAME_ADD_TEXT_FIELD_TAG).performTextInput("_new")

        verify(onAddTextChanged).invoke("_new")
    }

    @Test
    fun `test that typing in the find field calls onFindTextChanged`() {
        setContent(replaceState.copy(input = BatchRenameInput(mode = BatchRenameMode.ReplaceText)))

        textField(BATCH_RENAME_FIND_FIELD_TAG).performTextInput("a")

        verify(onFindTextChanged).invoke("a")
    }

    @Test
    fun `test that typing in the replace with field calls onReplaceWithTextChanged`() {
        setContent(replaceState.copy(input = BatchRenameInput(mode = BatchRenameMode.ReplaceText)))

        textField(BATCH_RENAME_REPLACE_FIELD_TAG).performTextInput("b")

        verify(onReplaceWithTextChanged).invoke("b")
    }

    @Test
    fun `test that the find field is focused when replace mode shows`() {
        setContent(replaceState)

        textField(BATCH_RENAME_FIND_FIELD_TAG).assertIsFocused()
    }

    @Test
    fun `test that selecting a position calls onAddTextPositionSelected`() {
        setContent(addTextState)

        composeTestRule.onNodeWithTag(BATCH_RENAME_POSITION_SELECTOR_TAG).performClick()
        composeTestRule.onNodeWithText(string(sharedR.string.batch_rename_position_before_name))
            .performClick()

        verify(onAddTextPositionSelected).invoke(BatchRenameTextPosition.BeforeName)
        assertThat(analyticsRule.events).isEmpty()
    }

    @Test
    fun `test that selecting add text mode tracks the add text mode event`() {
        setContent(replaceState)

        composeTestRule.onNodeWithTag(BATCH_RENAME_MODE_SELECTOR_TAG).performClick()
        composeTestRule.onNodeWithText(string(sharedR.string.batch_rename_mode_add_text))
            .performClick()

        verify(onModeSelected).invoke(BatchRenameMode.AddText)
        assertThat(analyticsRule.events).containsExactly(BatchRenameAddTextModeSelectedEvent)
    }

    @Test
    fun `test that rename does not show the extension confirmation when no extension changes`() {
        setContent(addTextState)

        composeTestRule.onNodeWithText(string(sharedR.string.context_rename)).performClick()

        composeTestRule.onNodeWithTag(BATCH_RENAME_EXTENSION_DIALOG_TAG).assertDoesNotExist()
        verify(onRename).invoke()
    }

    @Test
    fun `test that rename shows the extension confirmation when an extension changes`() {
        setContent(replaceState.copy(extensionChangeCount = 2))

        composeTestRule.onNodeWithText(string(sharedR.string.context_rename)).performClick()

        composeTestRule.onNodeWithTag(BATCH_RENAME_EXTENSION_DIALOG_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BATCH_RENAME_DIALOG_TAG).assertDoesNotExist()
        verify(onRename, never()).invoke()
        assertThat(analyticsRule.events).containsExactly(
            BatchRenameReplaceTextRenameButtonPressedEvent,
            BatchRenameExtensionChangeDialogDisplayedEvent,
        ).inOrder()
    }

    @Test
    fun `test that change anyway calls onRename and tracks the confirmed event`() {
        setContent(replaceState.copy(extensionChangeCount = 2))
        composeTestRule.onNodeWithText(string(sharedR.string.context_rename)).performClick()

        composeTestRule.onNodeWithText(string(NodesR.string.action_change_anyway)).performClick()

        verify(onRename).invoke()
        assertThat(analyticsRule.events).contains(BatchRenameExtensionChangeConfirmedEvent)
    }

    @Test
    fun `test that cancel on the extension confirmation goes back to the rename dialog`() {
        setContent(replaceState.copy(extensionChangeCount = 2))
        composeTestRule.onNodeWithText(string(sharedR.string.context_rename)).performClick()

        composeTestRule.onNodeWithText(string(sharedR.string.general_dialog_cancel_button))
            .performClick()

        composeTestRule.onNodeWithTag(BATCH_RENAME_DIALOG_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BATCH_RENAME_EXTENSION_DIALOG_TAG).assertDoesNotExist()
        verify(onRename, never()).invoke()
        verify(onCancel, never()).invoke()
        assertThat(analyticsRule.events).doesNotContain(BatchRenameDialogCancelledEvent)
    }

    @Test
    fun `test that the extension confirmation shows the warning for one file`() {
        setContent(replaceState.copy(extensionChangeCount = 1))
        composeTestRule.onNodeWithText(string(sharedR.string.context_rename)).performClick()

        composeTestRule.onNodeWithText(
            context.resources.getQuantityString(
                sharedR.plurals.batch_rename_file_extension_change_warning,
                1,
            )
        ).assertIsDisplayed()
    }
}
