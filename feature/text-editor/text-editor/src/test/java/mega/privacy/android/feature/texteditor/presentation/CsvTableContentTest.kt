package mega.privacy.android.feature.texteditor.presentation

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.components.LocalSnackBarHostState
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
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import kotlin.coroutines.CoroutineContext

@RunWith(AndroidJUnit4::class)
class CsvTableContentTest {

    @get:Rule
    var composeRule = createComposeRule()

    /** The state outlives the restore, as the ViewModel's does. */
    private var state = stateOf("name,amount", "Alice,10")

    private fun stateOf(vararg lines: String) =
        CsvDocumentState(
            CsvParser().apply { feed(lines.toList()) }.finish(),
            computeDispatcher = Dispatchers.Unconfined,
        )

    private val snackbarHostState = SnackbarHostState()

    private val openedLinks = mutableListOf<String>()

    private fun setContent(editable: Boolean, isSaving: Boolean = false): StateRestorationTester =
        StateRestorationTester(composeRule).apply {
            setContent {
                AndroidThemeForPreviews {
                    CompositionLocalProvider(LocalSnackBarHostState provides snackbarHostState) {
                        CsvTableContent(
                            state = state,
                            editable = editable,
                            lazyListState = rememberLazyListState(),
                            restoreLine = null,
                            onRestoreConsumed = {},
                            onTopLine = {},
                            isSaving = isSaving,
                            onLinkClick = { openedLinks += it },
                        )
                    }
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
    // Native graphics, because the default text measurement maps every touch to the text end.
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `test that a tap on a cell link opens it in View mode`() {
        state = CsvDocumentState(CsvParser().apply { feed(listOf("site", "https://mega.io")) }.finish())
        setContent(editable = false)

        composeRule.onNodeWithText("https://mega.io", useUnmergedTree = true).performClick()

        assertThat(openedLinks).containsExactly("https://mega.io")
    }

    @Test
    fun `test that a tap on a cell link edits the cell in Edit mode`() {
        state = CsvDocumentState(CsvParser().apply { feed(listOf("site", "https://mega.io")) }.finish())
        setContent(editable = true)

        composeRule.onNodeWithText("https://mega.io", useUnmergedTree = true).performClick()

        assertThat(openedLinks).isEmpty()
        assertThat(state.focusedCell).isEqualTo(CellRef(1, 0))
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

    @Test
    fun `test that copy column shows a message when the column is too large to copy`() {
        state = stateOf("name", "x".repeat(CSV_CLIP_MAX_CHARS))
        setContent(editable = false)
        composeRule.onNodeWithText("name").performClick()

        composeRule.onNodeWithTag(CSV_COLUMN_MENU_ITEM_TAG + CsvColumnAction.Copy.name).performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) { snackbarHostState.currentSnackbarData != null }
        assertThat(snackbarHostState.currentSnackbarData?.visuals?.message)
            .isEqualTo("This is too large to copy.")
        assertThat(clipboardText()).isNull()
    }

    @Test
    fun `test that copy row writes the row to the clipboard`() {
        setContent(editable = false)
        composeRule.onNodeWithTag(CSV_GRID_GUTTER_TAG + 1).performClick()

        composeRule.onNodeWithTag(CSV_ROW_MENU_ITEM_TAG + CsvRowAction.Copy.name).performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) { clipboardText() != null }
        assertThat(clipboardText()).isEqualTo("Alice,10")
    }

    @Test
    fun `test that copy in the cell value dialog shows a message when the value is too large to copy`() {
        state = stateOf("name", "x".repeat(CSV_CLIP_MAX_CHARS + 1))
        setContent(editable = false)
        composeRule.onNodeWithText("x".repeat(20), substring = true)
            .performTouchInput { longClick() }

        composeRule.onNodeWithText("Copy").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) { snackbarHostState.currentSnackbarData != null }
        assertThat(clipboardText()).isNull()
    }

    private fun clipboardText(): String? =
        ApplicationProvider.getApplicationContext<Context>()
            .getSystemService(ClipboardManager::class.java)
            .primaryClip?.getItemAt(0)?.text?.toString()

    @Test
    fun `test that the table shows progress and takes no edits while a column insert runs`() {
        val background = GatedDispatcher().apply { paused = true }
        state = CsvDocumentState(
            CsvParser().apply { feed(listOf("name,amount", "Alice,10")) }.finish(),
            computeDispatcher = background,
        )
        setContent(editable = true)

        composeRule.onNodeWithTag(CSV_GRID_ADD_COLUMN_TAG).performClick()

        composeRule.onNodeWithTag(CSV_TABLE_BUSY_INDICATOR_TAG).assertIsDisplayed()
        // The buttons stay, so that the table does not change size, but take no taps.
        composeRule.onNodeWithTag(CSV_GRID_ADD_COLUMN_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(CSV_GRID_ADD_ROW_TAG).performClick()
        assertThat(state.rowCount).isEqualTo(2)

        background.resume()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(CSV_TABLE_BUSY_INDICATOR_TAG).assertDoesNotExist()
        assertThat(state.columnCount).isEqualTo(3)
    }

    @Test
    fun `test that the table takes no edits while the editor saves`() {
        setContent(editable = true, isSaving = true)

        composeRule.onNodeWithText("Alice").performClick()

        composeRule.onNodeWithTag(CSV_GRID_ADD_ROW_TAG).performClick()
        composeRule.onNodeWithTag(CSV_GRID_ADD_COLUMN_TAG).performClick()
        composeRule.waitForIdle()

        assertThat(state.focusedCell).isNull()
        assertThat(state.rowCount).isEqualTo(2)
        assertThat(state.columnCount).isEqualTo(2)
    }

    /** Runs work at once, or, while [paused], only when the test calls [resume]. */
    private class GatedDispatcher : CoroutineDispatcher() {
        var paused = false
        private val queue = ArrayDeque<Runnable>()

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            if (paused) queue.addLast(block) else block.run()
        }

        fun resume() {
            paused = false
            while (queue.isNotEmpty()) queue.removeFirst().run()
        }
    }
}
