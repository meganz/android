package mega.privacy.android.feature.texteditor.presentation.format

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.privacy.android.feature.texteditor.components.rtf.RtfParseResult
import mega.privacy.android.feature.texteditor.components.rtf.RtfParser
import mega.privacy.android.feature.texteditor.presentation.model.FormatState

/**
 * The session of the RTF document view. Parses each streamed chunk off the main thread and
 * publishes the document into [FormatState.Rtf] once, when the load ends. During the load it
 * publishes only [FormatState.Rtf.isNotRtf], because the parser knows it from the first chunk.
 *
 * The view is read-only, so the session has no edits to write back. A file that is not RTF is
 * edited as plain text, and the session reads the text again after such an edit.
 *
 * @param editorLines the editor's lines, read again after plain text edits
 * @param scope the ViewModel scope, in which the text is parsed again
 * @param defaultDispatcher where parsing runs
 */
internal class RtfFormatSession(
    private val state: FormatStateHandle<FormatState.Rtf>,
    private val editorLines: () -> List<String>,
    private val scope: CoroutineScope,
    private val defaultDispatcher: CoroutineDispatcher,
) : DocumentFormatSession {

    /** Parser fed with each streamed chunk; null outside a load. */
    private var parser: RtfParser? = null

    /** Active re-parse. The next re-parse cancels it, so results cannot arrive out of order. */
    private var rebuildJob: Job? = null

    override suspend fun onChunk(lines: List<String>) {
        val parser = parser ?: RtfParser().also { parser = it }
        val isNotRtf = withContext(defaultDispatcher) {
            parser.feed(lines)
            parser.isNotRtf
        }
        if (isNotRtf) state.update { it.copy(isNotRtf = true) }
    }

    override suspend fun onLoadComplete() {
        // An empty file streams no chunk. It is parsed here, so that it shows as not RTF.
        val parser = parser ?: RtfParser()
        this.parser = null
        publish(withContext(defaultDispatcher) { parser.finish() })
    }

    override fun flush() = Unit

    override fun hasChanges(): Boolean = false

    override fun onContentReplaced() {
        val snapshot = editorLines().toList()
        rebuildJob?.cancel()
        rebuildJob = scope.launch {
            val result = withContext(defaultDispatcher) {
                RtfParser().apply { feed(snapshot) }.finish()
            }
            publish(result)
        }
    }

    override fun reset() {
        rebuildJob?.cancel()
        parser = null
        state.update { FormatState.Rtf() }
    }

    private fun publish(result: RtfParseResult) {
        state.update {
            it.copy(document = result.document.takeIf { result.isRtf }, isNotRtf = !result.isRtf)
        }
    }
}
