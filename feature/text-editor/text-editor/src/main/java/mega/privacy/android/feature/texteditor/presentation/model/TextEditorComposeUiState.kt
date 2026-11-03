package mega.privacy.android.feature.texteditor.presentation.model

import androidx.annotation.StringRes
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.privacy.android.domain.entity.texteditor.TextEditorMode
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.extension.isCsvFileName
import mega.privacy.android.domain.extension.isMarkdownFileName

/** Same value as [nz.mega.sdk.MegaApiJava.INVALID_HANDLE]; avoids SDK dependency in the feature module. */
internal const val INVALID_NODE_HANDLE = -1L

/**
 * UI state for the Compose text editor screen.
 *
 * @param totalLineCount Total number of logical lines in the full document.
 * @param contentVersion Monotonically increasing counter; the UI re-reads chunk data when it changes.
 * @param isFullyLoaded True when gradual loading has finished and all content is in memory.
 * @param errorEvent One-shot event fired when the content could not be loaded; the UI replaces the document with the error screen. Load failures only -- a failure of an action performed on an already loaded document leaves the document on screen and reports itself through a snackbar instead.
 * @param errorMessageRes Optional localized message for a failure the UI can name; null falls back to the generic error copy. Cleared when the load is retried.
 * @param isNoInternetError True when the current error event was caused by no internet connectivity; UI shows the no-internet message instead of [errorMessageRes].
 * @param isErrorRetryable False when reloading can only reproduce the current error event (expired, disabled or terminated link); the UI drops the retry action.
 * @param showDiscardDialog True when the discard-changes confirmation dialog should be shown (Edit/Create, unsaved changes).
 * @param exitAfterCreateDiscardEvent One-shot event when Create mode user confirms discard; UI should pop without save.
 * @param isRestoringContent True while content is being reverted/updated in background (e.g. discard); show loading overlay.
 * @param nodeEffectEvent One-shot effect for manage link, share, or send to chat; consumed by the app host.
 * @param shareErrorEvent One-shot event fired when the share public-link could not be resolved; the UI shows a snackbar.
 * @param sendToChatErrorEvent One-shot event fired when attaching nodes to chat fails; the UI shows a snackbar.
 */
data class TextEditorComposeUiState(
    val fileName: String = "",
    val isLoading: Boolean = false,
    val errorEvent: StateEvent = consumed,
    @StringRes val errorMessageRes: Int? = null,
    val isNoInternetError: Boolean = false,
    val isErrorRetryable: Boolean = true,
    val mode: TextEditorMode = TextEditorMode.View,
    val showLineNumbers: Boolean = false,
    val showDiscardDialog: Boolean = false,
    val exitAfterCreateDiscardEvent: StateEvent = consumed,
    val isRestoringContent: Boolean = false,
    val bottomBarActions: List<TextEditorBottomBarAction> = emptyList(),
    val nodeEffectEvent: StateEventWithContent<TextEditorNodeEffect> = consumed(),
    val shareErrorEvent: StateEvent = consumed,
    val sendToChatErrorEvent: StateEvent = consumed,
    val transferEvent: StateEventWithContent<TransferTriggerEvent> = consumed(),
    val isFullyLoaded: Boolean = true,
    val totalLineCount: Int = 0,
    val contentVersion: Int = 0,
    val focusedEditChunk: Int = 0,
    val closeEvent: StateEvent = consumed,
    val restoreScrollIndex: Int? = null,
    val restoreScrollOffset: Int = 0,
    /**
     * 0-based line offset within [restoreScrollIndex]'s chunk to scroll to precisely (used when
     * entering Edit from the Markdown preview). Converted to pixels by the UI. Null when unused.
     */
    val restoreScrollWithinChunkLine: Int? = null,
    val restoreFocusChunkIndex: Int? = null,
    /** True when the Markdown-rendering feature flag is enabled for this session. */
    val isMarkdownEnabled: Boolean = false,
    /** True when the WYSIWYG Markdown editing feature flag is enabled for this session. */
    val isWysiwygEnabled: Boolean = false,
    /** True when the CSV table feature flag is enabled for this session. */
    val isCsvEnabled: Boolean = false,
    /**
     * True when the whole document fits in a single edit chunk (<= CHUNK_MAX_CHARS). WYSIWYG
     * editing is limited to single-chunk documents so live styling stays inside the proven
     * text-measurement budget (AND-23707); larger documents edit as raw chunked source.
     * Updated whenever edit chunks are (re)built; defaults to true so Create mode qualifies.
     */
    val isSingleChunkDocument: Boolean = true,
    /** Active Markdown editing mode; only meaningful while [isWysiwygCapable] is true. */
    val markdownEditMode: MarkdownEditMode = MarkdownEditMode.RichText,
    /** Non-null while the insert/edit link dialog is showing. */
    val linkDialog: MarkdownLinkDialogUiState? = null,
    /**
     * One-shot top logical line (0-based) to restore the Markdown preview to, e.g. when returning
     * from Edit or resuming via Continue-Where-Left-Off. Null when nothing to restore.
     */
    val restorePreviewLine: Int? = null,
    /** Handle of the open node, or [INVALID_NODE_HANDLE] until the editor resolves it. */
    val nodeHandle: Long = INVALID_NODE_HANDLE,
) {
    /**
     * True when the current file should be treated as Markdown: the flag is on AND the
     * file name has a Markdown extension. Derived so it tracks rename/chat/link updates.
     * Markdown files open in a rendered preview in View mode; Edit shows the raw source.
     */
    val isMarkdown: Boolean get() = isMarkdownEnabled && isMarkdownFileName(fileName)

    /**
     * True when the current file is shown as a table: [isCsvEnabled] is true AND the file name
     * has a CSV extension. Derived so it tracks rename/chat/link updates, like [isMarkdown].
     */
    val isCsv: Boolean get() = isCsvEnabled && isCsvFileName(fileName)

    /**
     * True when WYSIWYG Markdown editing applies to the current document: the file is Markdown,
     * the WYSIWYG flag is on, and the document fits in a single edit chunk.
     */
    val isWysiwygCapable: Boolean
        get() = isMarkdown && isWysiwygEnabled && isSingleChunkDocument

    /**
     * True when the document is Markdown that WYSIWYG editing cannot take, because it needs more
     * than one edit chunk. Such a document edits as raw Markdown source, which the editor must
     * say, because nothing else explains why the formatting controls are absent.
     */
    val isMarkdownTooLargeToFormat: Boolean
        get() = isMarkdown && isWysiwygEnabled && !isSingleChunkDocument
}
