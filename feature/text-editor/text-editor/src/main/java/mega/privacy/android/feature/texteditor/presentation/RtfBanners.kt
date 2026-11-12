package mega.privacy.android.feature.texteditor.presentation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import mega.android.core.ui.components.banner.TopWarningBanner

/** Tells the user that the RTF document has content that the preview leaves out. */
@Composable
internal fun RtfDiagnosticsBanner(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TopWarningBanner(
        body = RtfContentNotShownWarning,
        showCancelButton = true,
        onCancelButtonClick = onDismiss,
        modifier = modifier
            .fillMaxWidth()
            .testTag(TEXT_EDITOR_RTF_DIAGNOSTICS_BANNER_TAG),
    )
}

/** Tells the user that the file opens as plain text because its content is not RTF. */
@Composable
internal fun RtfNotValidBanner(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TopWarningBanner(
        body = RtfNotValidWarning,
        showCancelButton = true,
        onCancelButtonClick = onDismiss,
        modifier = modifier
            .fillMaxWidth()
            .testTag(TEXT_EDITOR_RTF_NOT_VALID_BANNER_TAG),
    )
}

internal const val TEXT_EDITOR_RTF_DIAGNOSTICS_BANNER_TAG = "text_editor:rtf_diagnostics_banner"
internal const val TEXT_EDITOR_RTF_NOT_VALID_BANNER_TAG = "text_editor:rtf_not_valid_banner"

// TODO Move the RTF strings to strings_shared.xml and Weblate once the product team confirms the wording.
private const val RtfContentNotShownWarning = "Some content in this file cannot be shown."
private const val RtfNotValidWarning = "This file is not a valid RTF document. It opens as plain text."
internal const val RtfImageNotSupported = "Image not supported"
