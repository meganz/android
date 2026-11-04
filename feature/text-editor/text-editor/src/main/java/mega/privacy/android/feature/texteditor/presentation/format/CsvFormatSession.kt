package mega.privacy.android.feature.texteditor.presentation.format

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.privacy.android.feature.texteditor.components.csv.CsvDocumentState
import mega.privacy.android.feature.texteditor.components.csv.CsvParseResult
import mega.privacy.android.feature.texteditor.components.csv.CsvParser
import mega.privacy.android.feature.texteditor.presentation.model.FormatState

/**
 * The CSV table: parses each streamed chunk off the main thread and publishes the rows so far
 * as the [CsvDocumentState] in [FormatState.Csv], which the table observes in View and Edit
 * mode alike.
 *
 * @param editorLines the editor's lines, read again after plain text edits
 * @param scope the ViewModel scope, in which the rows are parsed again after plain text edits
 * @param defaultDispatcher where parsing runs
 */
internal class CsvFormatSession(
    private val state: FormatStateHandle<FormatState.Csv>,
    private val editorLines: () -> List<String>,
    private val scope: CoroutineScope,
    private val defaultDispatcher: CoroutineDispatcher,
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

    /** The table is read-only, so the text editor holds every edit. */
    override fun flush() = Unit

    override fun hasChanges(): Boolean = false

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

    private fun publish(result: CsvParseResult) {
        val current = state.current?.document
        if (current == null) {
            state.update { it.copy(document = CsvDocumentState(result)) }
        } else {
            current.replace(result)
        }
    }
}
