package mega.privacy.android.app.presentation.sessiontransfer

import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import mega.privacy.android.app.R
import mega.privacy.android.app.presentation.sessiontransfer.model.SessionTransferLinkState
import mega.privacy.android.shared.original.core.ui.controls.buttons.OutlinedMegaButton
import mega.privacy.android.shared.original.core.ui.controls.buttons.RaisedDefaultMegaButton
import mega.privacy.android.shared.original.core.ui.controls.textfields.GenericTextField
import mega.privacy.android.shared.original.core.ui.preview.CombinedThemePreviews
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme

/**
 * Body of the session transfer test screen
 *
 * @param state State of the session transfer link
 * @param onCreateLink Called with the target text when the user asks for a new link
 * @param onCopyLink Called with the edited link when the user copies it
 * @param onOpenLink Called with the edited link when the user opens it
 */
@Composable
internal fun SessionTransferTestBody(
    state: SessionTransferLinkState,
    onCreateLink: (String) -> Unit,
    onCopyLink: (String) -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    var target by rememberSaveable { mutableStateOf("") }
    val canCreateLink = state != SessionTransferLinkState.Loading
    val createLink = {
        if (canCreateLink) {
            focusManager.clearFocus()
            onCreateLink(target)
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_qa_session_transfer_description),
            style = MaterialTheme.typography.body2,
        )
        FieldLabel(R.string.settings_qa_session_transfer_target)
        GenericTextField(
            text = target,
            onTextChange = { target = it },
            placeholder = TARGET_PLACEHOLDER,
            imeAction = ImeAction.Go,
            keyboardType = KeyboardType.Uri,
            keyboardActions = KeyboardActions(onGo = { createLink() }),
            modifier = Modifier.testTag(TEST_TAG_TARGET),
        )
        RaisedDefaultMegaButton(
            textId = R.string.settings_qa_session_transfer_create,
            onClick = createLink,
            enabled = canCreateLink,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TEST_TAG_CREATE),
        )
        when (state) {
            SessionTransferLinkState.Idle -> Unit
            SessionTransferLinkState.Loading -> CircularProgressIndicator()
            SessionTransferLinkState.Failed -> Text(
                text = stringResource(R.string.settings_qa_session_transfer_failed),
                color = MaterialTheme.colors.error,
            )

            is SessionTransferLinkState.Ready -> EditableLink(
                link = state.link,
                onCopyLink = onCopyLink,
                onOpenLink = onOpenLink,
            )
        }
    }
}

@Composable
private fun EditableLink(
    link: String,
    onCopyLink: (String) -> Unit,
    onOpenLink: (String) -> Unit,
) {
    // `remember`, not `rememberSaveable`, because the link must not be written to the saved state.
    var editedLink by remember(link) { mutableStateOf(link) }

    FieldLabel(R.string.settings_qa_session_transfer_link)
    GenericTextField(
        text = editedLink,
        onTextChange = { editedLink = it },
        keyboardType = KeyboardType.Uri,
        singleLine = false,
        modifier = Modifier.testTag(TEST_TAG_LINK),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedMegaButton(
            textId = R.string.settings_qa_session_transfer_copy,
            onClick = { onCopyLink(editedLink) },
            rounded = false,
            modifier = Modifier
                .weight(1f)
                .testTag(TEST_TAG_COPY),
        )
        RaisedDefaultMegaButton(
            textId = R.string.settings_qa_session_transfer_open,
            onClick = { onOpenLink(editedLink) },
            modifier = Modifier
                .weight(1f)
                .testTag(TEST_TAG_OPEN),
        )
    }
}

@Composable
private fun FieldLabel(@StringRes textId: Int) {
    Text(
        text = stringResource(textId),
        style = MaterialTheme.typography.subtitle2,
    )
}

@CombinedThemePreviews
@Composable
private fun SessionTransferTestBodyPreview(
    @PreviewParameter(SessionTransferLinkStateProvider::class) state: SessionTransferLinkState,
) {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        SessionTransferTestBody(
            state = state,
            onCreateLink = {},
            onCopyLink = {},
            onOpenLink = {},
        )
    }
}

private class SessionTransferLinkStateProvider : PreviewParameterProvider<SessionTransferLinkState> {
    override val values = sequenceOf(
        SessionTransferLinkState.Idle,
        SessionTransferLinkState.Loading,
        SessionTransferLinkState.Failed,
        SessionTransferLinkState.Ready("https://test.developers.mega.co.nz/#sitetransfer!fake"),
    )
}

private const val TARGET_PLACEHOLDER = "https://test.developers.mega.co.nz/d"
internal const val TEST_TAG_TARGET = "session_transfer_test:target"
internal const val TEST_TAG_CREATE = "session_transfer_test:create"
internal const val TEST_TAG_LINK = "session_transfer_test:link"
internal const val TEST_TAG_COPY = "session_transfer_test:copy"
internal const val TEST_TAG_OPEN = "session_transfer_test:open"
