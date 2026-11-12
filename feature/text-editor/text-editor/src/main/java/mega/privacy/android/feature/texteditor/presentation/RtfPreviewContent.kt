package mega.privacy.android.feature.texteditor.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import mega.privacy.android.feature.texteditor.components.rtf.RtfDocument
import mega.privacy.android.feature.texteditor.components.rtf.RtfPreview

/**
 * The RTF document view of the text editor: the formatted document, under a banner when the
 * preview leaves some of the file's content out.
 */
@Composable
internal fun RtfPreviewContent(
    document: RtfDocument,
    lazyListState: LazyListState,
    restoreLine: Int?,
    onRestoreConsumed: () -> Unit,
    onTopLine: (Int) -> Unit,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var warningDismissed by rememberSaveable { mutableStateOf(false) }
    Column(modifier = modifier) {
        if (document.diagnostics.isNotEmpty() && !warningDismissed) {
            RtfDiagnosticsBanner(onDismiss = { warningDismissed = true })
        }
        RtfPreview(
            document = document,
            lazyListState = lazyListState,
            onLinkClick = onLinkClick,
            imagePlaceholder = RtfImageNotSupported,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            restoreLine = restoreLine,
            onRestoreConsumed = onRestoreConsumed,
            onTopLine = onTopLine,
        )
    }
}
