package mega.privacy.android.feature.texteditor.presentation.format

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import mega.privacy.android.feature.texteditor.presentation.model.FormatState
import mega.privacy.android.feature.texteditor.presentation.model.TextEditorComposeUiState

/**
 * A session's window onto its own [FormatState] subtype inside the editor's UI state: it can
 * read and replace that subtype and nothing else. [update] is a no-op once the editor shows
 * another format, so a late result from a replaced session cannot overwrite the new one.
 *
 * @param select picks the session's subtype out of the current [FormatState], or null
 */
internal class FormatStateHandle<T : FormatState>(
    private val uiState: MutableStateFlow<TextEditorComposeUiState>,
    private val select: (FormatState) -> T?,
) {

    val current: T?
        get() = select(uiState.value.formatState)

    /** [current] as it changes; it emits again for every change of the editor's UI state. */
    val flow: Flow<T?> = uiState.map { select(it.formatState) }

    fun update(transform: (T) -> T) {
        uiState.update { ui ->
            select(ui.formatState)?.let { ui.copy(formatState = transform(it)) } ?: ui
        }
    }
}

/**
 * Returns a handle onto the [T] subtype of the [FormatState] in this flow; `as? T` uses no
 * reflection.
 */
internal inline fun <reified T : FormatState> MutableStateFlow<TextEditorComposeUiState>
        .formatStateHandle(): FormatStateHandle<T> = FormatStateHandle(this) { it as? T }
