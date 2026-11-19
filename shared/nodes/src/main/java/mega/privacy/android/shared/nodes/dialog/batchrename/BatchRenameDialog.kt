package mega.privacy.android.shared.nodes.dialog.batchrename

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.components.dialogs.BasicDialogButton
import mega.android.core.ui.components.dropdown.DropDownItem
import mega.android.core.ui.components.dropdown.MegaDropDownMenu
import mega.android.core.ui.components.dropdown.MegaDropDownSelector
import mega.android.core.ui.components.inputfields.TextInputField
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.spacing.LocalSpacing
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameTextPosition
import mega.privacy.android.shared.nodes.R as NodesR
import mega.privacy.android.shared.nodes.dialog.batchrename.model.BatchRenameMode
import mega.privacy.android.shared.nodes.dialog.batchrename.model.BatchRenameTextField
import mega.privacy.android.shared.nodes.dialog.batchrename.model.BatchRenameUiState
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.BatchRenameAddTextModeSelectedEvent
import mega.privacy.mobile.analytics.event.BatchRenameAddTextRenameButtonPressedEvent
import mega.privacy.mobile.analytics.event.BatchRenameDialogCancelledEvent
import mega.privacy.mobile.analytics.event.BatchRenameDialogDisplayedEvent
import mega.privacy.mobile.analytics.event.BatchRenameExtensionChangeConfirmedEvent
import mega.privacy.mobile.analytics.event.BatchRenameExtensionChangeDialogDisplayedEvent
import mega.privacy.mobile.analytics.event.BatchRenameReplaceTextModeSelectedEvent
import mega.privacy.mobile.analytics.event.BatchRenameReplaceTextRenameButtonPressedEvent

/**
 * Dialog that renames more than one node with one rule: add text or replace text.
 *
 * The dialog closes when the rename starts. The rename continues in the background, and a
 * snackbar shows the result. The dialog also closes when there is no node to rename, for example
 * after process death, because [BatchRenameLaunchSourceHolder] is then empty.
 *
 * @param launchId Id under which the caller stored the node handles in
 * [BatchRenameLaunchSourceHolder]
 * @param onDismiss Called when the dialog closes
 */
@Composable
internal fun BatchRenameDialog(
    launchId: String,
    onDismiss: () -> Unit,
    viewModel: BatchRenameViewModel =
        hiltViewModel<BatchRenameViewModel, BatchRenameViewModel.Factory>(
            creationCallback = { it.create(launchId) }
        ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    if (uiState.itemCount == 0) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    // The flag survives a configuration change, so that a rotation does not send the event again.
    var isDisplayedEventSent by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!isDisplayedEventSent) {
            Analytics.tracker.trackEvent(BatchRenameDialogDisplayedEvent)
            isDisplayedEventSent = true
        }
    }

    EventEffect(
        event = uiState.renameStartedEvent,
        onConsumed = viewModel::onRenameStartedEventConsumed,
        action = onDismiss,
    )

    BatchRenameDialogView(
        uiState = uiState,
        onModeSelected = viewModel::onModeSelected,
        onAddTextChanged = viewModel::onAddTextChanged,
        onAddTextPositionSelected = viewModel::onAddTextPositionSelected,
        onFindTextChanged = viewModel::onFindTextChanged,
        onReplaceWithTextChanged = viewModel::onReplaceWithTextChanged,
        onRename = viewModel::onRenameConfirmed,
        onCancel = onDismiss,
    )
}

/**
 * Shows the rename dialog, or the extension change confirmation after Rename when the rename
 * changes the extension of a file. Cancel on the confirmation goes back to the rename dialog, so
 * that the user keeps the input.
 *
 * @param onCancel Called when the user closes the rename dialog with Cancel, back or a tap
 * outside it
 */
@Composable
internal fun BatchRenameDialogView(
    uiState: BatchRenameUiState,
    onModeSelected: (BatchRenameMode) -> Unit,
    onAddTextChanged: (String) -> Unit,
    onAddTextPositionSelected: (BatchRenameTextPosition) -> Unit,
    onFindTextChanged: (String) -> Unit,
    onReplaceWithTextChanged: (String) -> Unit,
    onRename: () -> Unit,
    onCancel: () -> Unit,
    initialShowExtensionConfirmation: Boolean = false,
) {
    var showExtensionConfirmation by rememberSaveable {
        mutableStateOf(initialShowExtensionConfirmation)
    }
    if (showExtensionConfirmation) {
        ExtensionChangeConfirmationDialog(
            fileCount = uiState.extensionChangeCount,
            onConfirm = {
                Analytics.tracker.trackEvent(BatchRenameExtensionChangeConfirmedEvent)
                onRename()
            },
            onCancel = { showExtensionConfirmation = false },
        )
    } else {
        RenameInputDialog(
            uiState = uiState,
            onModeSelected = onModeSelected,
            onAddTextChanged = onAddTextChanged,
            onAddTextPositionSelected = onAddTextPositionSelected,
            onFindTextChanged = onFindTextChanged,
            onReplaceWithTextChanged = onReplaceWithTextChanged,
            onRename = {
                if (uiState.extensionChangeCount > 0) {
                    // Tracked here and not when the confirmation composes, so that a rotation
                    // does not send the event again.
                    Analytics.tracker.trackEvent(BatchRenameExtensionChangeDialogDisplayedEvent)
                    showExtensionConfirmation = true
                } else {
                    onRename()
                }
            },
            onCancel = onCancel,
        )
    }
}

/**
 * The dialog body scrolls inside [BasicDialog] and the title and buttons stay visible, so that
 * every field can be reached in landscape when the keyboard is open.
 */
@Composable
private fun RenameInputDialog(
    uiState: BatchRenameUiState,
    onModeSelected: (BatchRenameMode) -> Unit,
    onAddTextChanged: (String) -> Unit,
    onAddTextPositionSelected: (BatchRenameTextPosition) -> Unit,
    onFindTextChanged: (String) -> Unit,
    onReplaceWithTextChanged: (String) -> Unit,
    onRename: () -> Unit,
    onCancel: () -> Unit,
) {
    val cancel = {
        Analytics.tracker.trackEvent(BatchRenameDialogCancelledEvent)
        onCancel()
    }
    BasicDialog(
        modifier = Modifier.testTag(BATCH_RENAME_DIALOG_TAG),
        title = pluralStringResource(
            sharedR.plurals.batch_rename_dialog_title,
            uiState.itemCount,
            uiState.itemCount,
        ),
        buttons = persistentListOf(
            BasicDialogButton(
                text = stringResource(sharedR.string.general_dialog_cancel_button),
                onClick = cancel,
            ),
            BasicDialogButton(
                text = stringResource(sharedR.string.context_rename),
                onClick = {
                    Analytics.tracker.trackEvent(uiState.input.mode.renamePressedEvent())
                    onRename()
                },
                enabled = uiState.isRenameEnabled,
            ),
        ),
        onDismissRequest = cancel,
    ) {
        BatchRenameFields(
            uiState = uiState,
            onModeSelected = {
                Analytics.tracker.trackEvent(it.modeSelectedEvent())
                onModeSelected(it)
            },
            onAddTextChanged = onAddTextChanged,
            onAddTextPositionSelected = onAddTextPositionSelected,
            onFindTextChanged = onFindTextChanged,
            onReplaceWithTextChanged = onReplaceWithTextChanged,
        )
    }
}

@Composable
private fun BatchRenameFields(
    uiState: BatchRenameUiState,
    onModeSelected: (BatchRenameMode) -> Unit,
    onAddTextChanged: (String) -> Unit,
    onAddTextPositionSelected: (BatchRenameTextPosition) -> Unit,
    onFindTextChanged: (String) -> Unit,
    onReplaceWithTextChanged: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.x16),
    ) {
        SelectorField(
            value = uiState.input.mode,
            options = BatchRenameMode.entries,
            label = { stringResource(it.labelRes()) },
            onSelected = onModeSelected,
            testTag = BATCH_RENAME_MODE_SELECTOR_TAG,
        )
        when (uiState.input.mode) {
            BatchRenameMode.AddText -> AddTextFields(
                uiState = uiState,
                onAddTextChanged = onAddTextChanged,
                onAddTextPositionSelected = onAddTextPositionSelected,
            )

            BatchRenameMode.ReplaceText -> ReplaceTextFields(
                uiState = uiState,
                onFindTextChanged = onFindTextChanged,
                onReplaceWithTextChanged = onReplaceWithTextChanged,
            )
        }
        uiState.example?.let {
            MegaText(
                modifier = Modifier.testTag(BATCH_RENAME_EXAMPLE_TAG),
                text = stringResource(sharedR.string.batch_rename_example, it),
                textColor = TextColor.Secondary,
                style = AppTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun AddTextFields(
    uiState: BatchRenameUiState,
    onAddTextChanged: (String) -> Unit,
    onAddTextPositionSelected: (BatchRenameTextPosition) -> Unit,
) {
    NameTextField(
        label = stringResource(sharedR.string.batch_rename_add_text_label),
        placeholder = stringResource(sharedR.string.batch_rename_add_text_placeholder),
        text = uiState.input.addText,
        hasInvalidCharacters = BatchRenameTextField.AddText in uiState.fieldsWithInvalidCharacters,
        onValueChanged = onAddTextChanged,
        testTag = BATCH_RENAME_ADD_TEXT_FIELD_TAG,
    )
    SelectorField(
        value = uiState.input.addTextPosition,
        options = listOf(BatchRenameTextPosition.AfterName, BatchRenameTextPosition.BeforeName),
        label = { stringResource(it.labelRes()) },
        onSelected = onAddTextPositionSelected,
        fieldLabel = stringResource(sharedR.string.batch_rename_position_label),
        testTag = BATCH_RENAME_POSITION_SELECTOR_TAG,
    )
}

/**
 * Focuses "Find" when the fields show, because the user selected "Replace text" to type in it.
 */
@Composable
private fun ReplaceTextFields(
    uiState: BatchRenameUiState,
    onFindTextChanged: (String) -> Unit,
    onReplaceWithTextChanged: (String) -> Unit,
) {
    val findFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { findFocusRequester.requestFocus() }

    NameTextField(
        modifier = Modifier.focusRequester(findFocusRequester),
        label = stringResource(sharedR.string.batch_rename_find_label),
        text = uiState.input.findText,
        hasInvalidCharacters = BatchRenameTextField.Find in uiState.fieldsWithInvalidCharacters,
        onValueChanged = onFindTextChanged,
        testTag = BATCH_RENAME_FIND_FIELD_TAG,
    )
    NameTextField(
        label = stringResource(sharedR.string.batch_rename_replace_with_label),
        placeholder = stringResource(sharedR.string.batch_rename_replace_with_placeholder),
        text = uiState.input.replaceWithText,
        hasInvalidCharacters =
            BatchRenameTextField.ReplaceWith in uiState.fieldsWithInvalidCharacters,
        onValueChanged = onReplaceWithTextChanged,
        testTag = BATCH_RENAME_REPLACE_FIELD_TAG,
    )
}

/**
 * Keeps the text in local state, because [TextInputField] resets its value to a [text] that
 * arrives one frame late from the ViewModel, and fast typing then loses characters.
 */
@Composable
private fun NameTextField(
    label: String,
    text: String,
    hasInvalidCharacters: Boolean,
    onValueChanged: (String) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
) {
    var value by remember { mutableStateOf(text) }
    TextInputField(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        keyboardType = KeyboardType.Text,
        capitalization = KeyboardCapitalization.None,
        label = label,
        placeholder = placeholder,
        text = value,
        showTrailingIcon = false,
        errorText = if (hasInvalidCharacters) {
            stringResource(sharedR.string.general_invalid_characters_defined, INVALID_CHARACTERS)
        } else {
            null
        },
        onValueChanged = {
            value = it
            onValueChanged(it)
        },
    )
}

/**
 * Closes the keyboard when the menu opens, so that the menu is not hidden behind it.
 * The menu has the width of the field.
 */
@Composable
private fun <T> SelectorField(
    value: T,
    options: List<T>,
    label: @Composable (T) -> String,
    onSelected: (T) -> Unit,
    testTag: String,
    fieldLabel: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    var fieldWidthPx by remember { mutableIntStateOf(0) }
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val items = options.mapIndexed { index, option -> DropDownItem(id = index, text = label(option)) }
    Box(modifier = Modifier.fillMaxWidth()) {
        MegaDropDownSelector(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { fieldWidthPx = it.width }
                .testTag(testTag),
            value = label(value),
            label = fieldLabel,
            expanded = expanded,
            onClick = {
                focusManager.clearFocus()
                expanded = true
            },
        )
        MegaDropDownMenu(
            modifier = Modifier.width(with(density) { fieldWidthPx.toDp() }),
            expanded = expanded,
            onDismissRequest = { expanded = false },
            dropdownItems = items,
            onItemClick = { onSelected(options[it.id]) },
        )
    }
}

@Composable
private fun ExtensionChangeConfirmationDialog(
    fileCount: Int,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    BasicDialog(
        modifier = Modifier.testTag(BATCH_RENAME_EXTENSION_DIALOG_TAG),
        title = stringResource(NodesR.string.file_extension_change_title),
        description = pluralStringResource(
            sharedR.plurals.batch_rename_file_extension_change_warning,
            fileCount,
        ),
        positiveButtonText = stringResource(NodesR.string.action_change_anyway),
        negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
        onPositiveButtonClicked = onConfirm,
        onNegativeButtonClicked = onCancel,
        onDismiss = onCancel,
    )
}

private fun BatchRenameMode.labelRes() = when (this) {
    BatchRenameMode.AddText -> sharedR.string.batch_rename_mode_add_text
    BatchRenameMode.ReplaceText -> sharedR.string.batch_rename_mode_replace_text
}

private fun BatchRenameMode.modeSelectedEvent() = when (this) {
    BatchRenameMode.AddText -> BatchRenameAddTextModeSelectedEvent
    BatchRenameMode.ReplaceText -> BatchRenameReplaceTextModeSelectedEvent
}

private fun BatchRenameMode.renamePressedEvent() = when (this) {
    BatchRenameMode.AddText -> BatchRenameAddTextRenameButtonPressedEvent
    BatchRenameMode.ReplaceText -> BatchRenameReplaceTextRenameButtonPressedEvent
}

private fun BatchRenameTextPosition.labelRes() = when (this) {
    BatchRenameTextPosition.BeforeName -> sharedR.string.batch_rename_position_before_name
    BatchRenameTextPosition.AfterName -> sharedR.string.batch_rename_position_after_name
}

internal const val BATCH_RENAME_DIALOG_TAG = "batch_rename_dialog"
internal const val BATCH_RENAME_EXTENSION_DIALOG_TAG = "batch_rename_dialog:extension_dialog"
internal const val BATCH_RENAME_MODE_SELECTOR_TAG = "batch_rename_dialog:mode_selector"
internal const val BATCH_RENAME_POSITION_SELECTOR_TAG = "batch_rename_dialog:position_selector"
internal const val BATCH_RENAME_ADD_TEXT_FIELD_TAG = "batch_rename_dialog:add_text_field"
internal const val BATCH_RENAME_FIND_FIELD_TAG = "batch_rename_dialog:find_field"
internal const val BATCH_RENAME_REPLACE_FIELD_TAG = "batch_rename_dialog:replace_field"
internal const val BATCH_RENAME_EXAMPLE_TAG = "batch_rename_dialog:example"
private const val INVALID_CHARACTERS = "\" * / : < > ? \\ |"
