package mega.privacy.android.feature.texteditor.presentation.format

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.privacy.android.feature.texteditor.components.csv.CsvDocumentState
import mega.privacy.android.feature.texteditor.components.csv.CsvParseResult
import mega.privacy.android.feature.texteditor.components.csv.CsvParser
import mega.privacy.android.feature.texteditor.components.csv.CsvSerializer
import mega.privacy.android.feature.texteditor.presentation.model.CsvEditMode
import mega.privacy.android.feature.texteditor.presentation.model.FormatState

/**
 * The CSV table: parses each streamed chunk off the main thread and publishes the rows so far
 * as the [CsvDocumentState] in [FormatState.Csv], which the table observes in View and Edit
 * mode alike. In Edit mode the table edits its cells, and [flush] writes them back as CSV text.
 *
 * @param editorLines the editor's lines, read again after plain text edits
 * @param replaceEditorLines replaces the editor's whole text with the lines of the table written
 *   as CSV
 * @param scope the ViewModel scope, in which the rows are parsed again after plain text edits
 * @param defaultDispatcher where parsing runs
 * @param editMaxCells the most cells (rows times columns) a table may have to be edited as a table
 */
internal class CsvFormatSession(
    private val state: FormatStateHandle<FormatState.Csv>,
    private val editorLines: () -> List<String>,
    private val replaceEditorLines: (List<String>) -> Unit,
    private val scope: CoroutineScope,
    private val defaultDispatcher: CoroutineDispatcher,
    private val editMaxCells: Long = CSV_TABLE_EDIT_MAX_CELLS,
) : DocumentFormatSession {

    /** Parser fed with each streamed chunk; null outside a load. */
    private var parser: CsvParser? = null

    /**
     * Active re-parse after a plain text edit. The next re-parse cancels it, so results cannot
     * arrive out of order.
     */
    private var rebuildJob: Job? = null

    override suspend fun onChunk(lines: List<String>) {
        val parser = parser ?: CsvParser().also { parser = it }
        publish(withContext(defaultDispatcher) { parser.feed(lines) })
    }

    override suspend fun onLoadComplete() {
        val parser = parser ?: return
        publish(withContext(defaultDispatcher) { parser.finish() })
    }

    private val document: CsvDocumentState?
        get() = state.current?.document

    /** Commits the focused cell and writes the table into the editor's text when it changed. */
    override fun flush() {
        val document = document ?: return
        document.commitActiveCell()
        if (!document.isEdited) return
        replaceEditorLines(CsvSerializer.serialize(document.document).split("\n"))
        document.markSaved()
    }

    /**
     * Writes and splits the table on [defaultDispatcher], because a large table takes seconds.
     * It waits for a column edit in progress, so that the edit is saved, and the table takes no
     * edits while it writes. The document is read once, so an edit that still reaches it stays
     * unsaved instead of being marked as saved.
     */
    override suspend fun flushInBackground() {
        val document = document ?: return
        document.whileBusy {
            document.commitActiveCell()
            if (!document.isEdited) return@whileBusy
            val edited = document.document
            val lines = withContext(defaultDispatcher) {
                CsvSerializer.serialize(edited).split("\n")
            }
            replaceEditorLines(lines)
            document.markSaved(edited)
        }
    }

    override fun hasChanges(): Boolean = document?.isEdited == true

    /** Edits the editor's text did not take are dropped, as discard requires. */
    override fun onEditEnded() {
        document?.revertToSaved()
        state.update { it.copy(editMode = CsvEditMode.Table) }
    }

    /**
     * Switches Edit mode between the table and the plain text. Leaving the table writes its
     * edits into the text first; returning to it parses the text again, which the caller has
     * brought up to date.
     */
    fun setEditMode(mode: CsvEditMode) {
        // A column edit in progress would land in the table after its text was written.
        if (state.current?.editMode == mode || document?.isBusy == true) return
        when (mode) {
            CsvEditMode.PlainText -> {
                flush()
                document?.clearFocus()
            }

            CsvEditMode.Table -> onContentReplaced()
        }
        state.update { it.copy(editMode = mode) }
    }

    override fun onContentReplaced() {
        val snapshot = editorLines().toList()
        rebuildJob?.cancel()
        rebuildJob = scope.launch {
            val result = withContext(defaultDispatcher) {
                CsvParser().apply { feed(snapshot) }.finish()
            }
            publish(result)
        }
    }

    override fun reset() {
        rebuildJob?.cancel()
        parser = null
        state.update { it.copy(document = null) }
    }

    /**
     * The size limit reads the parsed table, not the edited one, so that the table does not
     * change to plain text while the user edits it. The text is parsed again when Edit mode ends.
     */
    private fun publish(result: CsvParseResult) {
        val current = state.current?.document
        val document = current?.apply { replace(result) }
            ?: CsvDocumentState(result, computeDispatcher = defaultDispatcher)
        val isTooLargeToEdit = document.rowCount.toLong() * document.columnCount > editMaxCells
        if (document !== current || state.current?.isTooLargeToEdit != isTooLargeToEdit) {
            state.update { it.copy(document = document, isTooLargeToEdit = isTooLargeToEdit) }
        }
    }
}

/**
 * A column insert or delete rewrites every row on the main thread and keeps a copy of every row
 * for undo, so a larger table is edited as plain text.
 */
internal const val CSV_TABLE_EDIT_MAX_CELLS = 1_000_000L
