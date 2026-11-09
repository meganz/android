package mega.privacy.android.feature.texteditor.presentation.format

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.feature.texteditor.components.csv.CellRef
import mega.privacy.android.feature.texteditor.components.csv.CsvDocumentState
import mega.privacy.android.feature.texteditor.presentation.model.CsvEditMode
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
}
