package mega.privacy.android.feature.texteditor.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.divider.SubtleDivider
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

const val TEXT_EDITOR_EDIT_MODE_MENU_BUTTON_TAG = "text_editor_edit_mode_menu:button"
const val TEXT_EDITOR_EDIT_MODE_MENU_UNDO_TAG = "text_editor_edit_mode_menu:undo"
const val TEXT_EDITOR_EDIT_MODE_MENU_REDO_TAG = "text_editor_edit_mode_menu:redo"

/**
 * An editor's own undo history, for the Undo and Redo rows of [TextEditorEditModeMenu]. The menu
 * reads [canUndo] and [canRedo] only while it is open, so that a change of them, for example on
 * every typed character, does not recompose the screen.
 */
@Stable
interface EditHistory {
    val canUndo: Boolean
    val canRedo: Boolean
    fun undo()
    fun redo()
}

/**
 * Top bar overflow that switches a file between plain text editing and its formatted editor:
 * rich text for Markdown, the table for CSV. The check marks the mode currently in use, which
 * the previous single toggle icon could not express.
 *
 * @param isFormattedMode true when the formatted editor is in use
 * @param formattedModeLabel the formatted option's label; null shows "Rich text"
 * @param history when given, Undo and Redo rows follow the modes under a divider
 */
@Composable
fun TextEditorEditModeMenu(
    isFormattedMode: Boolean,
    onSelectFormattedMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    formattedModeLabel: String? = null,
    history: EditHistory? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.testTag(TEXT_EDITOR_EDIT_MODE_MENU_BUTTON_TAG),
        ) {
            MegaIcon(
                imageVector = IconPack.Medium.Thin.Outline.MoreVertical,
                tint = IconColor.Primary,
                contentDescription = stringResource(sharedR.string.text_editor_edit_mode_menu),
            )
        }
        // Material's menu rather than MegaDropDownMenu: that one pins the container shape,
        // and this menu shares the text style menu's corner radius.
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = DSTokens.shapes.medium,
            containerColor = DSTokens.colors.background.surface1,
        ) {
            TextEditorEditModeMenuContent(
                isFormattedMode = isFormattedMode,
                formattedModeLabel = formattedModeLabel,
                onSelectFormattedMode = {
                    expanded = false
                    onSelectFormattedMode(it)
                },
                history = history,
                onHistoryAction = { expanded = false },
            )
        }
    }
}

/** The menu's rows, separate from the popup so a screenshot test can render them. */
@Composable
internal fun TextEditorEditModeMenuContent(
    isFormattedMode: Boolean,
    onSelectFormattedMode: (Boolean) -> Unit,
    formattedModeLabel: String? = null,
    history: EditHistory? = null,
    onHistoryAction: () -> Unit = {},
) {
    EditModeMenuItem(
        text = stringResource(sharedR.string.text_editor_edit_mode_plain_text),
        selected = !isFormattedMode,
        onClick = { onSelectFormattedMode(false) },
    )
    EditModeMenuItem(
        text = formattedModeLabel ?: stringResource(sharedR.string.text_editor_edit_mode_rich_text),
        selected = isFormattedMode,
        onClick = { onSelectFormattedMode(true) },
    )
    if (history != null) {
        SubtleDivider(modifier = Modifier.padding(vertical = EditModeMenuDividerPadding))
        EditModeMenuItem(
            text = stringResource(sharedR.string.general_undo),
            selected = false,
            onClick = {
                onHistoryAction()
                history.undo()
            },
            enabled = history.canUndo,
            modifier = Modifier.testTag(TEXT_EDITOR_EDIT_MODE_MENU_UNDO_TAG),
        )
        EditModeMenuItem(
            text = RedoLabel,
            selected = false,
            onClick = {
                onHistoryAction()
                history.redo()
            },
            enabled = history.canRedo,
            modifier = Modifier.testTag(TEXT_EDITOR_EDIT_MODE_MENU_REDO_TAG),
        )
    }
}

@Composable
private fun EditModeMenuItem(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) DSTokens.colors.text.primary else DSTokens.colors.text.disabled,
            )
        },
        trailingIcon = {
            if (selected) {
                MegaIcon(
                    imageVector = IconPack.Medium.Thin.Outline.Check,
                    tint = IconColor.Primary,
                    contentDescription = stringResource(sharedR.string.text_editor_menu_option_selected),
                )
            }
        },
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = EditModeMenuItemPadding),
        modifier = modifier.widthIn(min = EditModeMenuMinWidth),
    )
}

private val EditModeMenuMinWidth = 220.dp
private val EditModeMenuDividerPadding = 4.dp
private val EditModeMenuItemPadding = 16.dp

@CombinedThemePreviews
@Composable
private fun TextEditorEditModeMenuPreview() {
    AndroidThemeForPreviews {
        TextEditorEditModeMenu(isFormattedMode = true, onSelectFormattedMode = {})
    }
}

// TODO Move "Redo" to strings_shared.xml and Weblate once the product team confirms the wording.
private const val RedoLabel = "Redo"
