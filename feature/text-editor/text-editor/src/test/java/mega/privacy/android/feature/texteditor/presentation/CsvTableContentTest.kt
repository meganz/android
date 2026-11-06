package mega.privacy.android.feature.texteditor.presentation

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.texteditor.components.csv.CSV_CELL_VALUE_DIALOG_TAG
import mega.privacy.android.feature.texteditor.components.csv.CSV_COLUMN_MENU_ITEM_TAG
import mega.privacy.android.feature.texteditor.components.csv.CSV_GRID_ADD_COLUMN_TAG
import mega.privacy.android.feature.texteditor.components.csv.CSV_GRID_ADD_ROW_TAG
import mega.privacy.android.feature.texteditor.components.csv.CSV_GRID_CELL_FIELD_TAG
import mega.privacy.android.feature.texteditor.components.csv.CSV_GRID_COLUMN_LETTER_TAG
import mega.privacy.android.feature.texteditor.components.csv.CSV_GRID_GUTTER_TAG
import mega.privacy.android.feature.texteditor.components.csv.CSV_ROW_MENU_ITEM_TAG
import mega.privacy.android.feature.texteditor.components.csv.CellRef
import mega.privacy.android.feature.texteditor.components.csv.CsvColumnAction
import mega.privacy.android.feature.texteditor.components.csv.CsvDocumentState
import mega.privacy.android.feature.texteditor.components.csv.CsvParser
import mega.privacy.android.feature.texteditor.components.csv.CsvRowAction
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CsvTableContentTest {

    @get:Rule
    var composeRule = createComposeRule()

    /** The state outlives the restore, as the ViewModel's does. */
    private var state = stateOf("name,amount", "Alice,10")

    private fun stateOf(vararg lines: String) =
        CsvDocumentState(CsvParser().apply { feed(lines.toList()) }.finish())

    private fun setContent(editable: Boolean): StateRestorationTester =
        StateRestorationTester(composeRule).apply {
            setContent {
                AndroidThemeForPreviews {
                    CsvTableContent(
                        state = state,
                        editable = editable,
                        lazyListState = rememberLazyListState(),
                        restoreLine = null,
                        onRestoreConsumed = {},
                        onTopLine = {},
                    )
                }
            }
        }

    @Test
    fun `test that the cell value dialog stays open after the state is restored`() {
        val restorationTester = setContent(editable = false)
        composeRule.onNodeWithText("Alice").performTouchInput { longClick() }

        restorationTester.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithTag(CSV_CELL_VALUE_DIALOG_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the rename column dialog stays open after the state is restored`() {
        val restorationTester = setContent(editable = true)
        composeRule.onNodeWithText("amount").performClick()
        composeRule.onNodeWithTag(CSV_COLUMN_MENU_ITEM_TAG + CsvColumnAction.Rename.name)
            .performClick()

        restorationTester.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithTag(CSV_RENAME_COLUMN_DIALOG_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that add row adds a row and edits its first cell`() {
        setContent(editable = true)

        composeRule.onNodeWithTag(CSV_GRID_ADD_ROW_TAG).performClick()

        assertThat(state.rowCount).isEqualTo(3)
        assertThat(state.focusedCell).isEqualTo(CellRef(2, 0))
        composeRule.onNodeWithTag(CSV_GRID_CELL_FIELD_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that add column opens rename for the new column when the header is shown`() {
        setContent(editable = true)

        composeRule.onNodeWithTag(CSV_GRID_ADD_COLUMN_TAG).performClick()

        assertThat(state.columnCount).isEqualTo(3)
        composeRule.onNodeWithTag(CSV_RENAME_COLUMN_DIALOG_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that add column edits the new cell of a one-row table`() {
        state = stateOf("")
        setContent(editable = true)

        composeRule.onNodeWithTag(CSV_GRID_ADD_COLUMN_TAG).performClick()

        assertThat(state.columnCount).isEqualTo(2)
        assertThat(state.focusedCell).isEqualTo(CellRef(0, 1))
    }

    @Test
    fun `test that View mode shows no add buttons`() {
        setContent(editable = false)

        composeRule.onNodeWithTag(CSV_GRID_ADD_ROW_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(CSV_GRID_ADD_COLUMN_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that insert column left from the column menu opens the dialog for the new column`() {
        setContent(editable = true)
        composeRule.onNodeWithText("amount").performClick()

        composeRule.onNodeWithTag(CSV_COLUMN_MENU_ITEM_TAG + CsvColumnAction.InsertLeft.name).performClick()

        assertThat(state.rowCells(0)).containsExactly("name", "", "amount").inOrder()
        composeRule.onNodeWithTag(CSV_RENAME_COLUMN_DIALOG_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that a name saved after insert column right goes to the new column`() {
        setContent(editable = true)
        composeRule.onNodeWithText("name").performClick()
        composeRule.onNodeWithTag(CSV_COLUMN_MENU_ITEM_TAG + CsvColumnAction.InsertRight.name).performClick()

        composeRule.onNode(hasSetTextAction()).performTextInput("city")
        composeRule.onNodeWithText("Save").performClick()

        assertThat(state.rowCells(0)).containsExactly("name", "city", "amount").inOrder()
    }

    @Test
    fun `test that insert row above from the row menu edits the first cell of the new row`() {
        setContent(editable = true)

        composeRule.onNodeWithTag(CSV_GRID_GUTTER_TAG + 1).performClick()
        composeRule.onNodeWithTag(CSV_ROW_MENU_ITEM_TAG + CsvRowAction.InsertAbove.name).performClick()

        assertThat(state.rowCount).isEqualTo(3)
        assertThat(state.focusedCell).isEqualTo(CellRef(1, 0))
        composeRule.onNodeWithTag(CSV_GRID_CELL_FIELD_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that insert row above a one-row table edits a new data row above the user's row`() {
        state = stateOf("name,amount")
        setContent(editable = true)

        composeRule.onNodeWithTag(CSV_GRID_GUTTER_TAG + 0).performClick()
        composeRule.onNodeWithTag(CSV_ROW_MENU_ITEM_TAG + CsvRowAction.InsertAbove.name).performClick()

        assertThat(state.firstRowIsHeader).isFalse()
        assertThat(state.focusedCell).isEqualTo(CellRef(0, 0))
        assertThat(state.rowCells(1)).containsExactly("name", "amount").inOrder()
        composeRule.onNodeWithTag(CSV_GRID_COLUMN_LETTER_TAG + 0).assertIsDisplayed()
    }
}
