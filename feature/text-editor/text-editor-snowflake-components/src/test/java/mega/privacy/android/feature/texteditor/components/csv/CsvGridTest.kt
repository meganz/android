package mega.privacy.android.feature.texteditor.components.csv

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidThemeForPreviews
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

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

    private var addedRows = 0
    private var addedColumns = 0

    private fun setEditableGrid(vararg lines: String): CsvDocumentState {
        val state = CsvDocumentState(
            CsvFixtures.parse(lines.toList()),
            computeDispatcher = Dispatchers.Unconfined,
        )
        composeRule.setContent {
            val scope = rememberCoroutineScope()
            AndroidThemeForPreviews {
                CsvGrid(
                    document = state,
                    lazyListState = rememberLazyListState(),
                    cellEditor = state,
                    columnMenu = { column, onDismiss ->
                        CsvColumnMenuContent(
                            editable = true,
                            canRename = true,
                            canDelete = state.canDeleteColumn,
                            onAction = {
                                onDismiss()
                                if (it == CsvColumnAction.Delete) {
                                    scope.launch { state.deleteColumn(column) }
                                }
                            },
                        )
                    },
                    cornerMenu = { onDismiss ->
                        CsvCornerMenuContent(
                            firstRowIsHeader = state.firstRowIsHeader,
                            enabled = state.canShowHeader,
                            onToggleHeaderRow = {
                                onDismiss()
                                state.headerRowEnabled = !state.headerRowEnabled
                            },
                        )
                    },
                    onAddRow = { addedRows++ },
                    onAddColumn = { addedColumns++ },
                    rowMenu = { row, onDismiss ->
                        CsvRowMenuContent(
                            editable = true,
                            canDelete = state.canDeleteRow,
                            onAction = {
                                onDismiss()
                                if (it == CsvRowAction.InsertBelow) state.insertRow(row + 1)
                            },
                        )
                    },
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

    @Test
    fun `test that a tap on a header cell opens the column menu and does not edit the cell`() {
        val state = setEditableGrid("name,amount", "Alice,10")

        composeRule.onNodeWithText("amount").performClick()

        composeRule.onNodeWithTag(CSV_COLUMN_MENU_ITEM_TAG + CsvColumnAction.Rename.name)
            .assertIsDisplayed()
        assertThat(state.focusedCell).isNull()
    }

    @Test
    fun `test that a column menu row acts on the tapped column and closes the menu`() {
        val state = setEditableGrid("name,amount", "Alice,10")
        composeRule.onNodeWithText("name").performClick()

        composeRule.onNodeWithTag(CSV_COLUMN_MENU_ITEM_TAG + CsvColumnAction.Delete.name)
            .performClick()

        assertThat(state.rowCells(0)).containsExactly("amount")
        composeRule.onNodeWithTag(CSV_COLUMN_MENU_ITEM_TAG + CsvColumnAction.Delete.name)
            .assertDoesNotExist()
    }

    @Test
    fun `test that a table without a header row shows column letters that open the column menu`() {
        val state = setEditableGrid("name,amount", "Alice,10")
        composeRule.runOnIdle { state.headerRowEnabled = false }

        composeRule.onNodeWithText("B").performClick()

        composeRule.onNodeWithTag(CSV_COLUMN_MENU_ITEM_TAG + CsvColumnAction.Copy.name)
            .assertIsDisplayed()
    }

    @Test
    fun `test that a table with a header row shows no column letters`() {
        setEditableGrid("name,amount", "Alice,10")

        composeRule.onNodeWithTag(CSV_GRID_COLUMN_LETTER_TAG + 0).assertDoesNotExist()
    }

    @Test
    fun `test that opening a menu stops editing the focused cell`() {
        val state = setEditableGrid("name,amount", "Alice,10")
        composeRule.onNodeWithText("Alice").performClick()

        composeRule.onNodeWithText("amount").performClick()

        assertThat(state.focusedCell).isNull()
        composeRule.onNodeWithTag(CSV_GRID_CELL_FIELD_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that a tap on a row number opens the row menu for that row`() {
        val state = setEditableGrid("name,amount", "Alice,10")

        composeRule.onNodeWithTag(CSV_GRID_GUTTER_TAG + 1).performClick()
        composeRule.onNodeWithTag(CSV_ROW_MENU_ITEM_TAG + CsvRowAction.InsertBelow.name)
            .performClick()

        assertThat(state.rowCount).isEqualTo(3)
        assertThat(state.rowCells(2)).containsExactly("", "").inOrder()
    }

    @Test
    fun `test that the row menu disables delete when one row is left`() {
        val state = setEditableGrid("name,amount")
        composeRule.runOnIdle { state.headerRowEnabled = false }

        composeRule.onNodeWithTag(CSV_GRID_GUTTER_TAG + 0).performClick()

        composeRule.onNodeWithTag(CSV_ROW_MENU_ITEM_TAG + CsvRowAction.Delete.name)
            .assertIsNotEnabled()
    }

    @Test
    fun `test that the header row has no row menu and its corner shows only the header toggle`() {
        setEditableGrid("name,amount", "Alice,10")

        composeRule.onNodeWithTag(CSV_GRID_GUTTER_TAG + 0).assertDoesNotExist()
        composeRule.onNodeWithTag(CSV_GRID_CORNER_TAG).performClick()

        composeRule.onNodeWithTag(CSV_CORNER_MENU_HEADER_TOGGLE_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(CSV_ROW_MENU_ITEM_TAG + CsvRowAction.Delete.name)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the corner menu turns the header off and on again`() {
        val state = setEditableGrid("name,amount", "Alice,10")

        composeRule.onNodeWithTag(CSV_GRID_CORNER_TAG).performClick()
        composeRule.onNodeWithTag(CSV_CORNER_MENU_HEADER_TOGGLE_TAG).performClick()
        assertThat(state.firstRowIsHeader).isFalse()

        composeRule.onNodeWithTag(CSV_GRID_COLUMN_LETTER_TAG + 0).assertIsDisplayed()
        composeRule.onNodeWithTag(CSV_GRID_CORNER_TAG).performClick()
        composeRule.onNodeWithTag(CSV_CORNER_MENU_HEADER_TOGGLE_TAG).performClick()

        assertThat(state.firstRowIsHeader).isTrue()
    }

    @Test
    fun `test that the first row menu has no header toggle when the header is off`() {
        val state = setEditableGrid("name,amount", "Alice,10")
        composeRule.runOnIdle { state.headerRowEnabled = false }

        composeRule.onNodeWithTag(CSV_GRID_GUTTER_TAG + 0).performClick()

        composeRule.onNodeWithTag(CSV_ROW_MENU_ITEM_TAG + CsvRowAction.Copy.name).assertIsDisplayed()
        composeRule.onNodeWithTag(CSV_CORNER_MENU_HEADER_TOGGLE_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that a one-row table can edit its cell and add a row`() {
        val state = setEditableGrid("name")

        composeRule.onNodeWithTag(CSV_GRID_COLUMN_LETTER_TAG + 0).assertIsDisplayed()
        composeRule.onNodeWithText("name").performClick()
        composeRule.onNodeWithTag(CSV_GRID_CELL_FIELD_TAG).assertIsDisplayed()

        composeRule.onNodeWithTag(CSV_GRID_GUTTER_TAG + 0).performClick()
        composeRule.onNodeWithTag(CSV_ROW_MENU_ITEM_TAG + CsvRowAction.InsertBelow.name)
            .performClick()

        assertThat(state.rowCount).isEqualTo(2)
        assertThat(state.firstRowIsHeader).isTrue()
        composeRule.onNodeWithTag(CSV_GRID_COLUMN_LETTER_TAG + 0).assertDoesNotExist()
    }

    @Test
    fun `test that the corner menu disables the header toggle for a one-row table`() {
        setEditableGrid("name,amount")

        composeRule.onNodeWithTag(CSV_GRID_CORNER_TAG).performClick()

        composeRule.onNodeWithTag(CSV_CORNER_MENU_HEADER_TOGGLE_TAG).assertIsNotEnabled()
    }

    @Test
    fun `test that the add buttons call their handlers`() {
        setEditableGrid("name,amount", "Alice,10")

        composeRule.onNodeWithTag(CSV_GRID_ADD_ROW_TAG).performClick()
        composeRule.onNodeWithTag(CSV_GRID_ADD_COLUMN_TAG).performClick()

        assertThat(addedRows).isEqualTo(1)
        assertThat(addedColumns).isEqualTo(1)
    }

    @Test
    fun `test that the add column button is in the letter bar when the header is off`() {
        val state = setEditableGrid("name,amount", "Alice,10")
        composeRule.runOnIdle { state.headerRowEnabled = false }

        composeRule.onNodeWithTag(CSV_GRID_ADD_COLUMN_TAG).performClick()

        assertThat(addedColumns).isEqualTo(1)
    }

    @Test
    fun `test that the grid keeps the add column button on screen in every frame after a column is added at the end`() {
        val header = List(10) { "h$it" }.joinToString(",")
        val state = CsvDocumentState(
            CsvFixtures.parse(listOf(header, header)),
            computeDispatcher = Dispatchers.Unconfined,
        )
        composeRule.setContent {
            AndroidThemeForPreviews {
                val scope = rememberCoroutineScope()
                CsvGrid(
                    document = state,
                    lazyListState = rememberLazyListState(),
                    cellEditor = state,
                    onAddColumn = { scope.launch { state.insertColumn(state.columnCount) } },
                )
            }
        }
        composeRule.onNodeWithTag(CSV_GRID_ADD_COLUMN_TAG).performScrollTo()
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false

        composeRule.onNodeWithTag(CSV_GRID_ADD_COLUMN_TAG).performClick()

        // Every frame, also the first one that lays out the new column, shows the button.
        repeat(3) {
            composeRule.mainClock.advanceTimeByFrame()
            val rootRight = composeRule.onRoot().getUnclippedBoundsInRoot().right
            val buttonRight = composeRule.onNodeWithTag(CSV_GRID_ADD_COLUMN_TAG)
                .getUnclippedBoundsInRoot().right
            assertThat(buttonRight.value).isAtMost(rootRight.value)
        }
        assertThat(state.columnCount).isEqualTo(11)
    }

    @Test
    fun `test that a grid without add handlers shows no add buttons`() {
        setGrid("name,amount", "Alice,10")

        composeRule.onNodeWithTag(CSV_GRID_ADD_ROW_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(CSV_GRID_ADD_COLUMN_TAG).assertDoesNotExist()
    }

    private fun setSearchGrid(rows: Int, columns: Int, searchMatch: CellRef): LazyListState {
        val lines = List(rows) { row -> List(columns) { column -> "r${row}c$column" }.joinToString(",") }
        val state = CsvDocumentState(CsvFixtures.parse(lines))
        lateinit var listState: LazyListState
        composeRule.setContent {
            AndroidThemeForPreviews {
                listState = rememberLazyListState()
                CsvGrid(document = state, lazyListState = listState, searchMatch = searchMatch)
            }
        }
        composeRule.waitForIdle()
        return listState
    }

    @Test
    fun `test that the grid highlights the search query in the cells with a stronger style in the current match`() {
        val state = CsvDocumentState(CsvFixtures.parse(listOf("Name,City", "anna,Paris", "Bob,Annecy")))
        composeRule.setContent {
            AndroidThemeForPreviews {
                CsvGrid(
                    document = state,
                    lazyListState = rememberLazyListState(),
                    searchMatch = CellRef(1, 0),
                    searchQuery = "AN",
                )
            }
        }

        val current = spansOf("anna")
        val other = spansOf("Annecy")
        assertThat(current.map { it.start until it.end }).containsExactly(0 until 2)
        assertThat(other.map { it.start until it.end }).containsExactly(0 until 2)
        assertThat(current.single().item).isNotEqualTo(other.single().item)
        assertThat(spansOf("Paris")).isEmpty()
    }

    @Test
    fun `test that the grid highlights nothing when the search query is empty`() {
        val state = CsvDocumentState(CsvFixtures.parse(listOf("a,b", "anna,x")))
        composeRule.setContent {
            AndroidThemeForPreviews {
                CsvGrid(document = state, lazyListState = rememberLazyListState())
            }
        }

        assertThat(spansOf("anna")).isEmpty()
    }

    @Test
    fun `test that the grid shows the current match of a cell from the line that holds it`() {
        val state = CsvDocumentState(
            CsvFixtures.parse(listOf("a,b", "\"first line", "second needle\",needle")),
        )
        composeRule.setContent {
            AndroidThemeForPreviews {
                CsvGrid(
                    document = state,
                    lazyListState = rememberLazyListState(),
                    searchMatch = CellRef(1, 0),
                    searchQuery = "needle",
                )
            }
        }

        composeRule.onNodeWithText("\u2026second needle").assertIsDisplayed()
        assertThat(spansOf("\u2026second needle").map { it.start until it.end })
            .containsExactly(8 until 14)
    }

    @Test
    // Native graphics, because the default text measurement maps every touch to the text end.
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `test that a tap on a cell link calls onLinkClick with the address`() {
        val state = CsvDocumentState(CsvFixtures.parse(listOf("site", "www.mega.io")))
        val opened = mutableListOf<String>()
        composeRule.setContent {
            AndroidThemeForPreviews {
                CsvGrid(
                    document = state,
                    lazyListState = rememberLazyListState(),
                    onLinkClick = { opened += it },
                )
            }
        }

        composeRule.onNodeWithText("www.mega.io", useUnmergedTree = true).performClick()

        assertThat(opened).containsExactly("https://www.mega.io")
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `test that a long press on a cell link still opens the cell value`() {
        val state = CsvDocumentState(CsvFixtures.parse(listOf("site", "https://mega.io")))
        val opened = mutableListOf<String>()
        var longPressed: CellRef? = null
        composeRule.setContent {
            AndroidThemeForPreviews {
                CsvGrid(
                    document = state,
                    lazyListState = rememberLazyListState(),
                    onCellLongPress = { row, column -> longPressed = CellRef(row, column) },
                    onLinkClick = { opened += it },
                )
            }
        }

        composeRule.onNodeWithText("https://mega.io", useUnmergedTree = true)
            .performTouchInput { longClick() }

        assertThat(longPressed).isEqualTo(CellRef(1, 0))
        assertThat(opened).isEmpty()
    }

    @Test
    fun `test that cell links are plain text without onLinkClick`() {
        val state = CsvDocumentState(CsvFixtures.parse(listOf("site", "https://mega.io")))
        composeRule.setContent {
            AndroidThemeForPreviews {
                CsvGrid(document = state, lazyListState = rememberLazyListState())
            }
        }

        val text = composeRule.onNodeWithText("https://mega.io").fetchSemanticsNode()
            .config[SemanticsProperties.Text].single()
        assertThat(text.getLinkAnnotations(0, text.length)).isEmpty()
    }

    private fun spansOf(text: String) = composeRule.onNodeWithText(text)
        .fetchSemanticsNode()
        .config[SemanticsProperties.Text]
        .single()
        .spanStyles

    @Test
    fun `test that the grid scrolls the search match into view on both axes`() {
        setSearchGrid(rows = 200, columns = 30, searchMatch = CellRef(150, 29))

        composeRule.onNodeWithText("r150c29").assertIsDisplayed()
    }

    @Test
    fun `test that the grid does not scroll when the search match is already visible`() {
        val listState = setSearchGrid(rows = 200, columns = 2, searchMatch = CellRef(2, 1))

        composeRule.onNodeWithText("r2c1").assertIsDisplayed()
        assertThat(listState.firstVisibleItemIndex).isEqualTo(0)
    }

    @Test
    fun `test that the grid scrolls down to a search match that moves below the screen`() {
        val lines = List(200) { row -> "r${row}c0,r${row}c1" }
        val state = CsvDocumentState(CsvFixtures.parse(lines))
        val searchMatch = mutableStateOf(CellRef(2, 0))
        composeRule.setContent {
            AndroidThemeForPreviews {
                CsvGrid(
                    document = state,
                    lazyListState = rememberLazyListState(),
                    searchMatch = searchMatch.value,
                )
            }
        }
        composeRule.waitForIdle()

        searchMatch.value = CellRef(120, 1)

        composeRule.onNodeWithText("r120c1").assertIsDisplayed()
    }

    @Test
    fun `test that the grid scrolls to a search match far down a large table`() {
        val lines = List(100_000) { row -> "r${row}c0,r${row}c1" }
        val state = CsvDocumentState(CsvFixtures.parse(lines, chunkSize = 1_000))
        val searchMatch = mutableStateOf(CellRef(2, 0))
        composeRule.setContent {
            AndroidThemeForPreviews {
                CsvGrid(
                    document = state,
                    lazyListState = rememberLazyListState(),
                    searchMatch = searchMatch.value,
                )
            }
        }
        composeRule.waitForIdle()

        searchMatch.value = CellRef(90_000, 1)
        composeRule.onNodeWithText("r90000c1").assertIsDisplayed()
        searchMatch.value = CellRef(90_050, 0)
        composeRule.onNodeWithText("r90050c0").assertIsDisplayed()
    }

    @Test
    fun `test that the grid scrolls to the same search match again when it is asked again`() {
        val lines = List(200) { row -> "r${row}c0,r${row}c1" }
        val state = CsvDocumentState(CsvFixtures.parse(lines))
        val request = mutableStateOf(0)
        lateinit var listState: LazyListState
        composeRule.setContent {
            AndroidThemeForPreviews {
                listState = rememberLazyListState()
                CsvGrid(
                    document = state,
                    lazyListState = listState,
                    searchMatch = CellRef(150, 0),
                    searchMatchRequest = request.value,
                )
            }
        }
        composeRule.onNodeWithText("r150c0").assertIsDisplayed()
        composeRule.runOnIdle { runBlocking { listState.scrollToItem(0) } }
        composeRule.onNodeWithText("r150c0").assertDoesNotExist()

        request.value = 1

        composeRule.onNodeWithText("r150c0").assertIsDisplayed()
    }
}
