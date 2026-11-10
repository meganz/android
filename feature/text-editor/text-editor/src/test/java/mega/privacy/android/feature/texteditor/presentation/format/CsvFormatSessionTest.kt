package mega.privacy.android.feature.texteditor.presentation.format

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.feature.texteditor.components.csv.CellRef
import mega.privacy.android.feature.texteditor.components.csv.CsvDocumentState
import mega.privacy.android.feature.texteditor.presentation.model.CsvEditMode
import mega.privacy.android.feature.texteditor.presentation.model.CsvSearchUiState
import mega.privacy.android.feature.texteditor.presentation.model.FormatState
import mega.privacy.android.feature.texteditor.presentation.model.TextEditorComposeUiState
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import kotlin.coroutines.CoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CsvFormatSessionTest {

    private var uiState = MutableStateFlow(TextEditorComposeUiState())
    private val written = mutableListOf<String>()

    private fun newUiState(): MutableStateFlow<TextEditorComposeUiState> =
        MutableStateFlow(TextEditorComposeUiState(formatState = FormatState.Csv()))
            .also { uiState = it }

    private fun TestScope.session(
        editMaxCells: Long = CSV_TABLE_EDIT_MAX_CELLS,
        lines: () -> List<String> = { emptyList() },
    ): CsvFormatSession {
        written.clear()
        return CsvFormatSession(
            state = newUiState().formatStateHandle(),
            editorLines = lines,
            replaceEditorLines = { written += it.joinToString("\n") },
            scope = this,
            defaultDispatcher = UnconfinedTestDispatcher(testScheduler),
            editMaxCells = editMaxCells,
        )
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

    private val isTooLargeToEdit: Boolean
        get() = (uiState.value.formatState as FormatState.Csv).isTooLargeToEdit

    private val CsvFormatSession.document: CsvDocumentState?
        get() = (uiState.value.formatState as FormatState.Csv).document

    private val editMode: CsvEditMode
        get() = (uiState.value.formatState as FormatState.Csv).editMode

    private suspend fun CsvFormatSession.load(vararg lines: String): CsvDocumentState {
        onChunk(lines.toList())
        onLoadComplete()
        return checkNotNull(document)
    }

    private fun CsvDocumentState.type(cell: CellRef, text: String) {
        focusCell(cell)
        activeField.setTextAndPlaceCursorAtEnd(text)
    }

    @Test
    fun `test that isTooLargeToEdit turns on when the streamed rows pass the cell limit`() = runTest {
        val underTest = session(editMaxCells = 4)

        underTest.onChunk(listOf("a,b", "1,2"))
        assertThat(isTooLargeToEdit).isFalse()

        underTest.onChunk(listOf("3,4"))
        assertThat(isTooLargeToEdit).isTrue()
    }

    @Test
    fun `test that isTooLargeToEdit follows the parsed text and not the table edits`() = runTest {
        var lines = listOf("a,b", "1,2")
        val underTest = session(lines = { lines }, editMaxCells = 4)
        val document = underTest.load(*lines.toTypedArray())

        document.insertRow(2)
        assertThat(isTooLargeToEdit).isFalse()

        lines = listOf("a,b", "1,2", "3,4")
        underTest.onContentReplaced()
        advanceUntilIdle()
        assertThat(isTooLargeToEdit).isTrue()
    }

    @Test
    fun `test that onChunk and onLoadComplete publish every streamed row into one state`() = runTest {
        val underTest = session()

        underTest.onChunk(listOf("a,b", "1,2"))
        val first = underTest.document
        underTest.onChunk(listOf("3,4"))
        underTest.onLoadComplete()

        assertThat(first).isNotNull()
        assertThat(underTest.document).isSameInstanceAs(first)
        assertThat(underTest.document?.rowCount).isEqualTo(3)
        assertThat(underTest.document?.rowCells(2)).containsExactly("3", "4").inOrder()
    }

    @Test
    fun `test that onLoadComplete without chunks publishes nothing`() = runTest {
        val underTest = session()

        underTest.onLoadComplete()

        assertThat(underTest.document).isNull()
    }

    @Test
    fun `test that onContentReplaced parses the editor lines into the existing state`() = runTest {
        var lines = listOf("a,b", "1,2")
        val underTest = session { lines }
        underTest.onChunk(lines)
        underTest.onLoadComplete()
        val state = underTest.document

        lines = listOf("a,b", "1,2", "3,4", "5,6")
        underTest.onContentReplaced()
        advanceUntilIdle()

        assertThat(underTest.document).isSameInstanceAs(state)
        assertThat(state?.rowCount).isEqualTo(4)
        assertThat(state?.contentGeneration).isEqualTo(1)
    }

    @Test
    fun `test that reset drops the state and the next chunk starts a new one`() = runTest {
        val underTest = session()
        underTest.onChunk(listOf("a,b"))
        val first = underTest.document

        underTest.reset()
        assertThat(underTest.document).isNull()

        underTest.onChunk(listOf("x"))
        assertThat(underTest.document).isNotSameInstanceAs(first)
        assertThat(underTest.document?.rowCells(0)).containsExactly("x")
    }

    @Test
    fun `test that hasChanges is false and flush writes nothing when no cell changed`() = runTest {
        val underTest = session()
        underTest.load("a,b", "1,2").focusCell(CellRef(1, 0))

        underTest.flush()

        assertThat(underTest.hasChanges()).isFalse()
        assertThat(written).isEmpty()
    }

    @Test
    fun `test that hasChanges is true while a cell has text that is not committed`() = runTest {
        val underTest = session()
        underTest.load("a,b", "1,2").type(CellRef(1, 1), "9")

        assertThat(underTest.hasChanges()).isTrue()
    }

    @Test
    fun `test that flush writes the table with only the edited row rewritten`() = runTest {
        val underTest = session()
        underTest.load("name;note", "x;\"quoted\"", "y;z").type(CellRef(2, 1), "a;b")

        underTest.flush()

        assertThat(written).containsExactly("name;note\nx;\"quoted\"\ny;\"a;b\"")
        assertThat(underTest.hasChanges()).isFalse()
    }

    @Test
    fun `test that flushInBackground writes the table and marks it saved`() = runTest {
        val underTest = session()
        underTest.load("a,b", "1,2").type(CellRef(1, 1), "9")

        underTest.flushInBackground()

        assertThat(written).containsExactly("a,b\n1,9")
        assertThat(underTest.hasChanges()).isFalse()
    }

    @Test
    fun `test that flushInBackground keeps an edit that reaches the table while it writes as unsaved`() = runTest {
        val background = GatedDispatcher()
        val underTest = gatedSession(background)
        val document = underTest.load("a,b", "1,2")
        document.type(CellRef(1, 1), "9")
        background.paused = true

        val flush = launch { underTest.flushInBackground() }
        runCurrent()
        document.insertRow(2)
        background.resume()
        flush.join()

        assertThat(written).containsExactly("a,b\n1,9")
        assertThat(underTest.hasChanges()).isTrue()
    }

    private fun TestScope.gatedSession(background: GatedDispatcher) = CsvFormatSession(
        state = newUiState().formatStateHandle(),
        editorLines = { emptyList() },
        replaceEditorLines = { written += it.joinToString("\n") },
        scope = this,
        defaultDispatcher = background,
    )

    @Test
    fun `test that flushInBackground waits for a column edit in progress and saves it`() = runTest {
        val background = GatedDispatcher()
        val underTest = gatedSession(background)
        val document = underTest.load("a,b", "1,2")
        background.paused = true

        launch { document.insertColumn(2) }
        runCurrent()
        val flush = launch { underTest.flushInBackground() }
        runCurrent()
        background.resume()
        flush.join()

        assertThat(written).containsExactly("a,b,\n1,2,")
        assertThat(underTest.hasChanges()).isFalse()
    }

    @Test
    fun `test that setEditMode is ignored while a column edit is in progress`() = runTest {
        val background = GatedDispatcher()
        val underTest = gatedSession(background)
        val document = underTest.load("a,b", "1,2")
        background.paused = true
        launch { document.insertColumn(2) }
        runCurrent()

        underTest.setEditMode(CsvEditMode.PlainText)

        assertThat(editMode).isEqualTo(CsvEditMode.Table)
        background.resume()
    }

    @Test
    fun `test that onEditEnded drops the edits the editor text does not have`() = runTest {
        val underTest = session()
        val document = underTest.load("a,b", "1,2")
        document.type(CellRef(1, 0), "9")
        document.clearFocus()

        underTest.onEditEnded()

        assertThat(document.rowCells(1)).containsExactly("1", "2").inOrder()
        assertThat(underTest.hasChanges()).isFalse()
    }

    @Test
    fun `test that setEditMode to plain text writes the edits and stops editing`() = runTest {
        val underTest = session()
        val document = underTest.load("a,b", "1,2")
        document.type(CellRef(1, 0), "9")

        underTest.setEditMode(CsvEditMode.PlainText)

        assertThat(editMode).isEqualTo(CsvEditMode.PlainText)
        assertThat(written).containsExactly("a,b\n9,2")
        assertThat(document.focusedCell).isNull()
    }

    @Test
    fun `test that setEditMode to table parses the editor text again`() = runTest {
        var lines = listOf("a,b")
        val underTest = session { lines }
        val document = underTest.load(*lines.toTypedArray())
        underTest.setEditMode(CsvEditMode.PlainText)

        lines = listOf("a,b", "3,4")
        underTest.setEditMode(CsvEditMode.Table)
        advanceUntilIdle()

        assertThat(editMode).isEqualTo(CsvEditMode.Table)
        assertThat(document.rowCount).isEqualTo(2)
    }

    /** The search pipeline never completes, so it runs in the background scope. */
    private fun TestScope.searchSession(): CsvFormatSession = CsvFormatSession(
        state = newUiState().formatStateHandle(),
        editorLines = { emptyList() },
        replaceEditorLines = { written += it.joinToString("\n") },
        scope = backgroundScope,
        defaultDispatcher = UnconfinedTestDispatcher(testScheduler),
    )

    private val search: CsvSearchUiState
        get() = (uiState.value.formatState as FormatState.Csv).search

    /** advanceUntilIdle does not advance time for background tasks, so the debounce is passed here. */
    private fun TestScope.passDebounce() {
        advanceTimeBy(CSV_SEARCH_DEBOUNCE_MS + 1)
        runCurrent()
    }

    private fun TestScope.searchFor(session: CsvFormatSession, query: String) {
        session.onSearchQueryChanged(query)
        passDebounce()
    }

    @Test
    fun `test that activateSearch shows the search and leaves the focused cell`() = runTest {
        val underTest = searchSession()
        val document = underTest.load("a,b", "1,2")
        document.type(CellRef(1, 0), "9")

        underTest.activateSearch()

        assertThat(search.isSearchActive).isTrue()
        assertThat(document.focusedCell).isNull()
        assertThat(document.rowCells(1)).containsExactly("9", "2").inOrder()
    }

    @Test
    fun `test that onSearchQueryChanged shows the matches after the debounce`() = runTest {
        val underTest = searchSession()
        underTest.load("name,city", "anna,Paris", "bob,Annecy")
        underTest.activateSearch()
        passDebounce()

        underTest.onSearchQueryChanged("an")
        advanceTimeBy(CSV_SEARCH_DEBOUNCE_MS - 1)
        assertThat(search.matches).isEmpty()
        passDebounce()

        assertThat(search.query).isEqualTo("an")
        assertThat(search.matches).containsExactly(CellRef(1, 0), CellRef(2, 1)).inOrder()
        assertThat(search.currentMatch).isEqualTo(CellRef(1, 0))
    }

    @Test
    fun `test that onSearchQueryChanged searches only the last query typed within the debounce`() = runTest {
        val underTest = searchSession()
        underTest.load("apple,berry", "apricot,banana")
        underTest.activateSearch()
        passDebounce()

        underTest.onSearchQueryChanged("ap")
        advanceTimeBy(CSV_SEARCH_DEBOUNCE_MS / 2)
        searchFor(underTest, "ba")

        assertThat(search.matches).containsExactly(CellRef(1, 1))
    }

    @Test
    fun `test that navigateToNextMatch and navigateToPreviousMatch wrap around`() = runTest {
        val underTest = searchSession()
        underTest.load("xx,a", "b,xx", "xx,c")
        underTest.activateSearch()
        searchFor(underTest, "xx")

        underTest.navigateToPreviousMatch()
        assertThat(search.currentMatch).isEqualTo(CellRef(2, 0))
        underTest.navigateToNextMatch()
        assertThat(search.currentMatch).isEqualTo(CellRef(0, 0))
        underTest.navigateToNextMatch()
        assertThat(search.label).isEqualTo("2/3")
    }

    @Test
    fun `test that a new query starts at its first match`() = runTest {
        val underTest = searchSession()
        underTest.load("xx,yy", "xx,yy")
        underTest.activateSearch()
        searchFor(underTest, "xx")
        underTest.navigateToNextMatch()

        searchFor(underTest, "yy")

        assertThat(search.currentMatch).isEqualTo(CellRef(0, 1))
    }

    @Test
    fun `test that the results refresh after an edit and keep the current match`() = runTest {
        val underTest = searchSession()
        val document = underTest.load("xx,a", "xx,b", "xx,c")
        underTest.activateSearch()
        searchFor(underTest, "xx")
        underTest.navigateToNextMatch()

        document.setCell(CellRef(0, 0), "gone")
        Snapshot.sendApplyNotifications()
        passDebounce()

        assertThat(search.matches).containsExactly(CellRef(1, 0), CellRef(2, 0)).inOrder()
        assertThat(search.currentMatch).isEqualTo(CellRef(1, 0))
    }

    @Test
    fun `test that the results show the next match when the current match no longer matches`() = runTest {
        val underTest = searchSession()
        val document = underTest.load("xx,a", "xx,b", "xx,c")
        underTest.activateSearch()
        searchFor(underTest, "xx")
        underTest.navigateToNextMatch()

        document.setCell(CellRef(1, 0), "gone")
        Snapshot.sendApplyNotifications()
        passDebounce()

        assertThat(search.currentMatch).isEqualTo(CellRef(2, 0))
    }

    @Test
    fun `test that deactivateSearch drops the search and stops searching`() = runTest {
        val underTest = searchSession()
        underTest.load("xx,a")
        underTest.activateSearch()
        searchFor(underTest, "xx")

        underTest.deactivateSearch()
        underTest.onSearchQueryChanged("aa")
        passDebounce()

        assertThat(search.isSearchActive).isFalse()
        assertThat(search.matches).isEmpty()
    }

    @Test
    fun `test that setEditMode to plain text ends the search`() = runTest {
        val underTest = searchSession()
        underTest.load("xx,a")
        underTest.activateSearch()
        searchFor(underTest, "xx")

        underTest.setEditMode(CsvEditMode.PlainText)

        assertThat(search).isEqualTo(CsvSearchUiState())
    }

    @Test
    fun `test that a table change is searched without the query debounce`() = runTest {
        val underTest = searchSession()
        val document = underTest.load("xx,a", "b,c")
        underTest.activateSearch()
        searchFor(underTest, "xx")

        document.setCell(CellRef(1, 0), "xx")
        Snapshot.sendApplyNotifications()
        runCurrent()

        assertThat(search.matches).containsExactly(CellRef(0, 0), CellRef(1, 0)).inOrder()
    }

    @Test
    fun `test that the results follow the rows while the file streams in`() = runTest {
        val underTest = searchSession()
        underTest.onChunk(listOf("xx,a"))
        underTest.activateSearch()
        searchFor(underTest, "xx")

        underTest.onChunk(listOf("xx,b"))
        Snapshot.sendApplyNotifications()
        runCurrent()
        underTest.onChunk(listOf("c,xx"))
        Snapshot.sendApplyNotifications()
        runCurrent()

        assertThat(search.matches)
            .containsExactly(CellRef(0, 0), CellRef(1, 0), CellRef(2, 1))
            .inOrder()
    }

    @Test
    fun `test that navigateToNextMatch asks the table to show the only match again`() = runTest {
        val underTest = searchSession()
        underTest.load("xx,a")
        underTest.activateSearch()
        searchFor(underTest, "xx")
        val request = search.matchRequest

        underTest.navigateToNextMatch()

        assertThat(search.currentMatch).isEqualTo(CellRef(0, 0))
        assertThat(search.matchRequest).isNotEqualTo(request)
    }
}
