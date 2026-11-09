package mega.privacy.android.feature.texteditor.presentation.format

/**
 * What a file format (Markdown, CSV) adds to the plain text editor, driven by the editor's
 * lifecycle. The ViewModel owns one session, for the format of the current file, and calls it
 * at each point below; a format that has nothing to do at a point keeps the default no-op. A
 * session publishes what the screen shows through the editor's
 * [mega.privacy.android.feature.texteditor.presentation.model.FormatState].
 *
 * The plain text document stays the source of truth: a session parses it into its own model,
 * and writes its edits back into the text in [flush] before the editor saves or leaves the
 * format.
 */
internal interface DocumentFormatSession {

    /** A chunk of lines streamed in while the file loads. */
    suspend fun onChunk(lines: List<String>) = Unit

    /** Called after the last chunk of the file has arrived. */
    suspend fun onLoadComplete() = Unit

    /**
     * Writes the format's unsaved edits into the editor's text; called before save and before
     * leaving Edit mode.
     */
    fun flush()

    /**
     * As [flush], for a caller that can wait. A format whose edits take long to write, such as a
     * large table, writes them off the main thread.
     */
    suspend fun flushInBackground() = flush()

    /** True when the format holds edits the editor's text does not have yet. */
    fun hasChanges(): Boolean

    /**
     * Called when the edit session ends (save, discard, leaving Edit mode); the format drops its
     * editing state.
     */
    fun onEditEnded() = Unit

    /**
     * The editor's text was replaced (save, discard, plain text edits); the format reads it
     * again.
     */
    fun onContentReplaced() = Unit

    /** Called before the file loads again from the start; the format clears all its state. */
    fun reset() = Unit
}

/** Plain text: nothing beyond the chunked editor. */
internal object PlainFormatSession : DocumentFormatSession {
    override fun flush() = Unit
    override fun hasChanges(): Boolean = false
}
