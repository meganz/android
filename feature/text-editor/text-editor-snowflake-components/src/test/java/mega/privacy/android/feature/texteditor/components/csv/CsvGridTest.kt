package mega.privacy.android.feature.texteditor.components.csv

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidThemeForPreviews
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CsvGridTest {

    @get:Rule
    var composeRule = createComposeRule()

    private val longPresses = mutableListOf<Pair<Int, Int>>()

    private fun setGrid(
        vararg lines: String,
        onCellLongPress: ((Int, Int) -> Unit)? = { row, column -> longPresses += row to column },
    ) {
        val state = CsvDocumentState(CsvFixtures.parse(lines.toList()))
        composeRule.setContent {
            AndroidThemeForPreviews {
                CsvGrid(
                    document = state,
                    lazyListState = rememberLazyListState(),
                    onCellLongPress = onCellLongPress,
                )
            }
        }
    }

    @Test
    fun `test that the grid shows the header and the data cells`() {
        setGrid("name,amount", "Alice,10", "Bob,20")

        composeRule.onNodeWithText("name").assertIsDisplayed()
        composeRule.onNodeWithText("amount").assertIsDisplayed()
        composeRule.onNodeWithText("Alice").assertIsDisplayed()
        composeRule.onNodeWithText("20").assertIsDisplayed()
    }

    @Test
    fun `test that the gutter numbers the data rows from one and not the header`() {
        setGrid("name,amount", "Alice,10", "Bob,20")

        composeRule.onNodeWithText("1").assertIsDisplayed()
        composeRule.onNodeWithText("2").assertIsDisplayed()
        composeRule.onNodeWithText("3").assertDoesNotExist()
        composeRule.onNodeWithTag(CSV_GRID_ROW_TAG + 2).assertIsDisplayed()
    }

    @Test
    fun `test that a long press on a cell reports its row and column`() {
        setGrid("name,amount", "Alice,10")

        composeRule.onNodeWithText("10").performTouchInput { longClick() }

        assertThat(longPresses).containsExactly(1 to 1)
    }

    @Test
    fun `test that a short row shows empty cells up to the column count`() {
        setGrid("a,b,c", "1")

        composeRule.onNodeWithTag(CSV_GRID_ROW_TAG + 1).assertIsDisplayed()
        composeRule.onNodeWithText("c").assertIsDisplayed()
    }

    private fun setEditableGrid(vararg lines: String): CsvDocumentState {
        val state = CsvDocumentState(CsvFixtures.parse(lines.toList()))
        composeRule.setContent {
            AndroidThemeForPreviews {
                CsvGrid(
                    document = state,
                    lazyListState = rememberLazyListState(),
                    cellEditor = state,
                )
            }
        }
        return state
    }

    @Test
    fun `test that a read only grid shows no text field after a tap`() {
        setGrid("name,amount", "Alice,10")

        composeRule.onNodeWithText("Alice").performClick()

        composeRule.onNodeWithTag(CSV_GRID_CELL_FIELD_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that a tap on a cell of an editable grid edits that cell`() {
        val state = setEditableGrid("name,amount", "Alice,10")

        composeRule.onNodeWithText("Alice").performClick()

        composeRule.onNodeWithTag(CSV_GRID_CELL_FIELD_TAG).assertIsDisplayed()
        assertThat(state.focusedCell).isEqualTo(CellRef(1, 0))
    }

    @Test
    fun `test that the keyboard Next action commits the cell and edits the next one`() {
        val state = setEditableGrid("name,amount", "Alice,10")
        composeRule.onNodeWithText("Alice").performClick()

        composeRule.onNodeWithTag(CSV_GRID_CELL_FIELD_TAG).performTextReplacement("Alicia")
        composeRule.onNodeWithTag(CSV_GRID_CELL_FIELD_TAG).performImeAction()

        assertThat(state.rowCells(1)).containsExactly("Alicia", "10").inOrder()
        assertThat(state.focusedCell).isEqualTo(CellRef(1, 1))
    }
}
