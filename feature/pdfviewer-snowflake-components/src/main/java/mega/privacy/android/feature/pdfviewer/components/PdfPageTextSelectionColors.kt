package mega.privacy.android.feature.pdfviewer.components

import androidx.compose.foundation.text.selection.TextSelectionColors
import mega.android.core.ui.tokens.theme.tokens.AndroidNewSemanticTokensLight

/**
 * The text selection colours on a PDF page: the secondary colour for the handles, and the same
 * colour at 30% opacity for the highlight. A PDF page stays white in the dark theme too, so both
 * themes use the light theme's value, because the dark theme's value is not visible on white.
 */
val PdfPageTextSelectionColors = TextSelectionColors(
    handleColor = AndroidNewSemanticTokensLight.icon.secondary,
    backgroundColor = AndroidNewSemanticTokensLight.icon.secondary.copy(alpha = 0.3f),
)
