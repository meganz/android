package mega.privacy.android.feature.texteditor.presentation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.banner.TopWarningBanner
import mega.privacy.android.shared.resources.R as sharedR

/** Tells the user that the file opens as plain text because its content is not RTF. */
@Composable
internal fun RtfNotValidBanner(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TopWarningBanner(
        body = stringResource(sharedR.string.text_editor_rtf_not_valid_warning),
        showCancelButton = true,
        onCancelButtonClick = onDismiss,
        modifier = modifier
            .fillMaxWidth()
            .testTag(TEXT_EDITOR_RTF_NOT_VALID_BANNER_TAG),
    )
}

internal const val TEXT_EDITOR_RTF_NOT_VALID_BANNER_TAG = "text_editor:rtf_not_valid_banner"
